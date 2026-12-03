package com.mealfit.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.ai.AuxModelManager
import com.mealfit.data.ai.EmbeddingMatcher
import com.mealfit.data.ai.AiIntentParser
import com.mealfit.data.network.DataError
import com.mealfit.data.network.Outcome
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.nutrition.NutritionCalculator
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.pricing.PriceCalculator
import com.mealfit.domain.pricing.PriceTable
import com.mealfit.domain.search.Allergen
import com.mealfit.domain.search.Diet
import com.mealfit.domain.search.IntentRouter
import com.mealfit.domain.search.MealFilters
import com.mealfit.domain.search.RecipeTimeEstimator
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class AiParseUiState(
    val ready: Boolean = false,
    val parsing: Boolean = false,
    val used: Boolean = false,
)

data class DiscoverUiState(
    val query: String = "",
    val budgetText: String = "",
    val maxMinutesText: String = "",
    val maxKcalText: String = "",
    val minProteinText: String = "",
    val items: List<RankedRecipe> = emptyList(),
    val pantrySize: Int = 0,
    val onlyPantry: Boolean = false,
    val budgetPerServing: Double? = null,
    val filters: MealFilters = MealFilters(),
    val currency: String = "USD",
    val isRefreshing: Boolean = false,
    val error: DataError? = null,
    val kcalByRecipe: Map<String, Int> = emptyMap(),
)

private data class RankedData(
    val items: List<RankedRecipe>,
    val pantrySize: Int,
    val onlyPantry: Boolean,
    val budgetText: String,
    val maxMinutesText: String,
    val maxKcalText: String,
    val minProteinText: String,
    val budgetPerServing: Double?,
    val filters: MealFilters,
    val kcalByRecipe: Map<String, Int>,
)

private data class Constraints(
    val onlyPantry: Boolean,
    val filters: MealFilters,
    val diet: Diet,
    val allergies: Set<Allergen>,
    val semanticAliases: Set<String>,
)

private data class PricingContext(
    val nutrition: NutritionTable,
    val prices: PriceTable,
)

private data class ManualFilters(
    val budget: String = "",
    val maxMinutes: String = "",
    val maxKcal: String = "",
    val minProtein: String = "",
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiscoverViewModel(
    private val repository: RecipeRepository,
    pantryRepository: PantryRepository,
    nutritionRepository: NutritionRepository,
    priceRepository: PriceRepository,
    settingsRepository: SettingsRepository,
    private val routerModelManager: AuxModelManager,
    private val aiParser: AiIntentParser,
    private val embeddingMatcher: EmbeddingMatcher,
) : ViewModel() {

    private val engine = MealEngine()
    private val calculator = PriceCalculator()
    private val nutritionCalculator = NutritionCalculator()
    private val router = IntentRouter()
    private val factsCache = mutableMapOf<String, NutritionFacts?>()

    private val query = MutableStateFlow("")
    private val manualFilters = MutableStateFlow(ManualFilters())
    private val onlyPantry = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val error = MutableStateFlow<DataError?>(null)
    private val aiFilters = MutableStateFlow<MealFilters?>(null)
    private val aiParsing = MutableStateFlow(false)
    private val pricing = MutableStateFlow<PricingContext?>(null)
    private val semanticAliases = MutableStateFlow<Set<String>>(emptySet())

    private val heuristicRouted = query
        .debounce(QUERY_DEBOUNCE_MS)
        .map(router::route)
        .distinctUntilChanged()

    private val routed = combine(heuristicRouted, aiFilters) { heuristic, ai ->
        ai ?: heuristic
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MealFilters(),
    )

    val aiState: StateFlow<AiParseUiState> = combine(
        routerModelManager.status,
        aiParsing,
        aiFilters,
    ) { status, parsing, filters ->
        AiParseUiState(
            ready = status is com.mealfit.domain.ai.ModelStatus.Ready,
            parsing = parsing,
            used = filters != null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AiParseUiState(),
    )

    private val constraints = combine(
        onlyPantry,
        routed,
        settingsRepository.settings,
        semanticAliases,
    ) { only, filters, settings, aliases ->
        Constraints(
            onlyPantry = only,
            filters = filters,
            diet = settings.diet,
            allergies = settings.allergies,
            semanticAliases = aliases,
        )
    }

    private val localizedPricing = combine(
        pricing,
        settingsRepository.settings,
        priceRepository.rates,
    ) { context, settings, rates ->
        context?.let {
            PricingContext(
                nutrition = it.nutrition,
                prices = it.prices.localized(
                    region = settings.region,
                    rateOverride = rates?.rateFor(settings.region.currency),
                ),
            )
        }
    }

    private val ranked = combine(
        routed.flatMapLatest { repository.observeRecipes(it.query) },
        pantryRepository.observeItems(),
        constraints,
        manualFilters,
        localizedPricing,
    ) { recipes, pantry, constraints, manual, context ->
        val filters = constraints.filters
        val effectiveDiet = if (filters.diet != Diet.Any) filters.diet else constraints.diet
        val maxMinutes = manual.maxMinutes.toIntOrNull() ?: filters.maxMinutes
        val maxKcal = manual.maxKcal.toIntOrNull() ?: filters.maxKcalPerServing
        val minProtein = manual.minProtein.replace(',', '.').toDoubleOrNull()
            ?: filters.minProteinPerServing
        val facts = if (context == null) {
            emptyMap()
        } else {
            recipes.associate { recipe ->
                recipe.id to factsCache.getOrPut(recipe.id) {
                    nutritionCalculator.perServing(recipe, context.nutrition)?.perServing
                }
            }
        }
        val visible = recipes.filter { recipe ->
            val cuisineMatches = filters.cuisine == null ||
                recipe.area?.equals(filters.cuisine, ignoreCase = true) == true
            val factsForRecipe = facts[recipe.id]
            cuisineMatches &&
                effectiveDiet.allows(recipe) &&
                constraints.allergies.none { it.matches(recipe) } &&
                (maxMinutes == null || RecipeTimeEstimator.minutes(recipe) <= maxMinutes) &&
                (maxKcal == null || (factsForRecipe?.kcal?.let { it <= maxKcal } == true)) &&
                (minProtein == null || (factsForRecipe?.protein?.let { it >= minProtein } == true))
        }
        val semanticAliases = constraints.semanticAliases
        val budgetPerServing = manual.budget.toBudgetOrNull() ?: filters.maxCostPerServing
        val costs = if (context == null) {
            emptyMap()
        } else {
            visible.associate { recipe ->
                recipe.id to calculator
                    .perServing(recipe, context.prices, context.nutrition)
                    ?.takeIf { it.isRepresentative }
                    ?.perServing
            }
        }
        RankedData(
            items = engine.rank(
                recipes = visible,
                pantry = pantry,
                onlyWithMatches = constraints.onlyPantry,
                budgetPerServing = budgetPerServing,
                costFor = { recipe -> costs[recipe.id] },
                extraNames = semanticAliases,
            ),
            pantrySize = pantry.size,
            onlyPantry = constraints.onlyPantry,
            budgetText = manual.budget,
            maxMinutesText = manual.maxMinutes,
            maxKcalText = manual.maxKcal,
            minProteinText = manual.minProtein,
            budgetPerServing = budgetPerServing,
            filters = filters,
            kcalByRecipe = visible.mapNotNull { recipe ->
                facts[recipe.id]?.kcal?.roundToInt()?.let { recipe.id to it }
            }.toMap(),
        )
    }.flowOn(Dispatchers.Default)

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
            maxMinutesText = data.maxMinutesText,
            maxKcalText = data.maxKcalText,
            minProteinText = data.minProteinText,
            items = data.items,
            pantrySize = data.pantrySize,
            onlyPantry = data.onlyPantry,
            budgetPerServing = data.budgetPerServing,
            filters = data.filters,
            currency = settings.region.currency,
            isRefreshing = refreshing,
            error = error,
            kcalByRecipe = data.kcalByRecipe,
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
            if (repository.recipeCount() < RecipeRepository.FULL_CATALOGUE_MIN_RECIPES) {
                refreshCatalogue("")
            }
        }
        viewModelScope.launch {
            routed
                .drop(1)
                .debounce(NETWORK_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect { filters -> refreshCatalogue(filters.query) }
        }
        viewModelScope.launch(Dispatchers.Default) {
            combine(pantryRepository.observeItems(), pricing) { pantry, context ->
                pantry.map { it.name } to context?.nutrition
            }.collect { (names, nutrition) ->
                semanticAliases.value = if (
                    names.isEmpty() || nutrition == null || !embeddingMatcher.isAvailable()
                ) {
                    emptySet()
                } else {
                    embeddingMatcher.aliases(
                        pantryNames = names,
                        canonicalNames = nutrition.entries.map { it.name },
                    )
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
        aiFilters.value = null
    }

    fun onBudgetChange(value: String) {
        manualFilters.value = manualFilters.value.copy(budget = value)
    }

    fun clearBudget() {
        manualFilters.value = manualFilters.value.copy(budget = "")
    }

    fun onMaxMinutesChange(value: String) {
        manualFilters.value = manualFilters.value.copy(maxMinutes = value.filter(Char::isDigit).take(3))
    }

    fun onMaxKcalChange(value: String) {
        manualFilters.value = manualFilters.value.copy(maxKcal = value.filter(Char::isDigit).take(4))
    }

    fun onMinProteinChange(value: String) {
        manualFilters.value = manualFilters.value.copy(
            minProtein = value.filter { it.isDigit() || it == '.' || it == ',' }.take(6),
        )
    }

    fun clearNutritionFilters() {
        manualFilters.value = manualFilters.value.copy(
            maxMinutes = "",
            maxKcal = "",
            minProtein = "",
        )
    }

    fun togglePantryOnly() {
        onlyPantry.value = !onlyPantry.value
    }

    fun clearFilters() {
        query.value = routed.value.query
        manualFilters.value = ManualFilters()
        aiFilters.value = null
    }

    fun runAiParse() {
        val text = query.value.trim()
        if (text.isEmpty() || aiParsing.value) return
        viewModelScope.launch {
            aiParsing.value = true
            val fallback = router.route(text)
            val parsed = aiParser.parse(text, fallback)
            if (parsed != null) {
                aiFilters.value = parsed
                query.value = parsed.query
            }
            aiParsing.value = false
        }
    }

    fun retry() {
        refreshCatalogue(routed.value.query)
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
                routerModelManager = container.routerModelManager,
                aiParser = container.aiIntentParser,
                embeddingMatcher = container.embeddingMatcher,
            )
        }
    }
}
