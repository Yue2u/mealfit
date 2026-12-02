package com.mealfit.ui.screens.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.repository.ShoppingRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.model.PantryItem
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.NutritionCalculator
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.PriceCalculator
import com.mealfit.domain.pricing.PriceTable
import com.mealfit.domain.pricing.RecipeCost
import com.mealfit.domain.search.UnitSystem
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecipeUiState(
    val recipe: Recipe? = null,
    val ranked: RankedRecipe? = null,
    val nutrition: RecipeNutrition? = null,
    val cost: RecipeCost? = null,
    val addedToShopping: Boolean = false,
    val isLoading: Boolean = true,
    val units: UnitSystem = UnitSystem.Metric,
)

private data class PriceContext(
    val nutrition: NutritionTable,
    val prices: PriceTable,
    val units: UnitSystem,
)

class RecipeViewModel(
    repository: RecipeRepository,
    pantryRepository: PantryRepository,
    nutritionRepository: NutritionRepository,
    priceRepository: PriceRepository,
    settingsRepository: SettingsRepository,
    private val shoppingRepository: ShoppingRepository,
    recipeId: String,
) : ViewModel() {

    private val engine = MealEngine()
    private val nutritionCalculator = NutritionCalculator()
    private val priceCalculator = PriceCalculator()
    private val isLoading = MutableStateFlow(true)
    private val pricing = MutableStateFlow<PriceContext?>(null)
    private val addedToShopping = MutableStateFlow(false)

    private val localizedPricing = combine(
        pricing,
        settingsRepository.settings,
        priceRepository.rates,
    ) { context, settings, rates ->
        context?.let {
            PriceContext(
                nutrition = it.nutrition,
                prices = it.prices.localized(
                    region = settings.region,
                    rateOverride = rates?.rateFor(settings.region.currency),
                ),
                units = settings.units,
            )
        }
    }

    init {
        viewModelScope.launch {
            pricing.value = PriceContext(
                nutrition = nutritionRepository.table(),
                prices = priceRepository.table(),
                units = UnitSystem.Metric,
            )
        }
    }

    val uiState: StateFlow<RecipeUiState> = combine(
        repository.observeRecipe(recipeId).onEach { isLoading.value = false },
        pantryRepository.observeItems(),
        isLoading,
        localizedPricing,
        addedToShopping,
    ) { recipe, pantry, loading, context, added ->
        RecipeUiState(
            recipe = recipe,
            ranked = recipe?.let { engine.rankOne(it, pantry.map(PantryItem::name)) },
            nutrition = if (recipe != null && context != null) {
                nutritionCalculator.perServing(recipe, context.nutrition)
            } else {
                null
            },
            cost = if (recipe != null && context != null) {
                priceCalculator
                    .perServing(recipe, context.prices, context.nutrition)
                    ?.takeIf { it.isRepresentative }
            } else {
                null
            },
            addedToShopping = added,
            isLoading = loading,
            units = context?.units ?: UnitSystem.Metric,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecipeUiState(),
    )

    fun addMissingToShoppingList() {
        val missing = uiState.value.ranked?.missing.orEmpty()
        if (missing.isEmpty()) return
        viewModelScope.launch {
            shoppingRepository.addIngredients(missing)
            addedToShopping.value = true
        }
    }

    companion object {
        fun factory(recipeId: String) = appViewModelFactory { container ->
            RecipeViewModel(
                repository = container.recipeRepository,
                pantryRepository = container.pantryRepository,
                nutritionRepository = container.nutritionRepository,
                priceRepository = container.priceRepository,
                settingsRepository = container.settingsRepository,
                shoppingRepository = container.shoppingRepository,
                recipeId = recipeId,
            )
        }
    }
}
