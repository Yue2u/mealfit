package com.mealfit.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.network.DataError
import com.mealfit.data.network.Outcome
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.pricing.PriceCalculator
import com.mealfit.domain.pricing.PriceTable
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val query: String = "",
    val budgetText: String = "",
    val items: List<RankedRecipe> = emptyList(),
    val pantrySize: Int = 0,
    val onlyPantry: Boolean = false,
    val budgetPerServing: Double? = null,
    val currency: String = "USD",
    val isRefreshing: Boolean = false,
    val error: DataError? = null,
)

private data class RankedData(
    val items: List<RankedRecipe>,
    val pantrySize: Int,
    val onlyPantry: Boolean,
    val budgetText: String,
    val budgetPerServing: Double?,
)

private data class PricingContext(
    val nutrition: NutritionTable,
    val prices: PriceTable,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiscoverViewModel(
    private val repository: RecipeRepository,
    pantryRepository: PantryRepository,
    nutritionRepository: NutritionRepository,
    priceRepository: PriceRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val engine = MealEngine()
    private val calculator = PriceCalculator()

    private val query = MutableStateFlow("")
    private val budgetText = MutableStateFlow("")
    private val onlyPantry = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val error = MutableStateFlow<DataError?>(null)
    private val pricing = MutableStateFlow<PricingContext?>(null)

    private val localizedPricing = combine(
        pricing,
        settingsRepository.settings,
    ) { context, settings ->
        context?.let { PricingContext(it.nutrition, it.prices.localized(settings.region)) }
    }

    private val ranked = combine(
        query
            .debounce(QUERY_DEBOUNCE_MS)
            .distinctUntilChanged()
            .flatMapLatest { repository.observeRecipes(it) },
        pantryRepository.observeItems(),
        onlyPantry,
        budgetText,
        localizedPricing,
    ) { recipes, pantry, only, budget, context ->
        val budgetPerServing = budget.toBudgetOrNull()
        val costs = if (context == null) {
            emptyMap()
        } else {
            recipes.associate { recipe ->
                recipe.id to calculator
                    .perServing(recipe, context.prices, context.nutrition)
                    ?.takeIf { it.isRepresentative }
                    ?.perServing
            }
        }
        RankedData(
            items = engine.rank(
                recipes = recipes,
                pantry = pantry,
                onlyWithMatches = only,
                budgetPerServing = budgetPerServing,
                costFor = { recipe -> costs[recipe.id] },
            ),
            pantrySize = pantry.size,
            onlyPantry = only,
            budgetText = budget,
            budgetPerServing = budgetPerServing,
        )
    }

    val uiState: StateFlow<DiscoverUiState> = combine(
        ranked,
        query,
        isRefreshing,
        error,
        settingsRepository.settings,
    ) { data, query, refreshing, error, settings ->
        DiscoverUiState(
            query = query,
            budgetText = data.budgetText,
            items = data.items,
            pantrySize = data.pantrySize,
            onlyPantry = data.onlyPantry,
            budgetPerServing = data.budgetPerServing,
            currency = settings.region.currency,
            isRefreshing = refreshing,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DiscoverUiState(),
    )

    init {
        viewModelScope.launch {
            pricing.value = PricingContext(
                nutrition = nutritionRepository.table(),
                prices = priceRepository.table(),
            )
        }
        viewModelScope.launch {
            if (repository.recipeCount() == 0) {
                refreshCatalogue(query.value)
            }
        }
        viewModelScope.launch {
            query
                .drop(1)
                .debounce(NETWORK_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect(::refreshCatalogue)
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onBudgetChange(value: String) {
        budgetText.value = value
    }

    fun clearBudget() {
        budgetText.value = ""
    }

    fun togglePantryOnly() {
        onlyPantry.value = !onlyPantry.value
    }

    fun retry() {
        refreshCatalogue(query.value)
    }

    private fun refreshCatalogue(query: String) {
        viewModelScope.launch {
            isRefreshing.value = true
            error.value = null
            when (val result = repository.refresh(query)) {
                is Outcome.Err -> error.value = result.error
                is Outcome.Ok -> Unit
            }
            isRefreshing.value = false
        }
    }

    private fun String.toBudgetOrNull(): Double? =
        trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    companion object {
        private const val QUERY_DEBOUNCE_MS = 300L
        private const val NETWORK_DEBOUNCE_MS = 600L
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = appViewModelFactory { container ->
            DiscoverViewModel(
                repository = container.recipeRepository,
                pantryRepository = container.pantryRepository,
                nutritionRepository = container.nutritionRepository,
                priceRepository = container.priceRepository,
                settingsRepository = container.settingsRepository,
            )
        }
    }
}
