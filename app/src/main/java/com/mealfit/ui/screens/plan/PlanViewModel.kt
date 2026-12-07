package com.mealfit.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.nutrition.NutritionCalculator
import com.mealfit.domain.planning.MealCandidate
import com.mealfit.domain.planning.MealPlanner
import com.mealfit.domain.planning.WeeklyPlan
import com.mealfit.domain.pricing.PriceCalculator
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.pricing.PriceTable
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.search.Allergen
import com.mealfit.domain.search.Diet
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class PlanUiState(
    val plan: WeeklyPlan? = null,
    val budgetText: String = "",
    val currency: String = "USD",
    val eaters: Int = 1,
    val targetKcal: Int = 2000,
    val targetProtein: Double = 100.0,
    val targetFat: Double = 70.0,
    val targetCarbs: Double = 250.0,
    val isReady: Boolean = false,
)

private data class PlanContext(
    val nutrition: NutritionTable,
    val prices: PriceTable,
    val currency: String,
    val defaultBudget: Double,
    val eaters: Int,
    val diet: Diet,
    val allergies: Set<Allergen>,
    val targetKcal: Int,
    val targetProtein: Double,
    val targetFat: Double,
    val targetCarbs: Double,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class PlanViewModel(
    repository: RecipeRepository,
    pantryRepository: PantryRepository,
    nutritionRepository: NutritionRepository,
    priceRepository: PriceRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val planner = MealPlanner()
    private val engine = MealEngine()
    private val priceCalculator = PriceCalculator()
    private val nutritionCalculator = NutritionCalculator()

    /**
     * Price and nutrition parsing is the expensive part of [MealPlanner.candidates]
     * (it walks every ingredient of every recipe), so memoize it per recipe and
     * throw the cache away only when the tables themselves change.
     */
    private var preparedPrices: PriceTable? = null
    private var preparedNutrition: NutritionTable? = null
    private val prepared = HashMap<String, PreparedIngredient>()

    private data class PreparedIngredient(
        val costPerServing: Double?,
        val facts: NutritionFacts?,
    )

    private fun prepare(recipe: Recipe, prices: PriceTable, nutrition: NutritionTable): PreparedIngredient {
        if (preparedPrices !== prices || preparedNutrition !== nutrition) {
            preparedPrices = prices
            preparedNutrition = nutrition
            prepared.clear()
        }
        prepared[recipe.id]?.let { return it }
        val cost = priceCalculator
            .perServing(recipe, prices, nutrition)
            ?.takeIf { it.isRepresentative }
            ?.perServing
        val facts = nutritionCalculator
            .perServing(recipe, nutrition)
            ?.perServing
        return PreparedIngredient(cost, facts).also { prepared[recipe.id] = it }
    }

    private val pricing = MutableStateFlow<PlanContext?>(null)
    /**
     * Raw text from the budget field. Kept separate from the flow that feeds
     * the planner so typing is instant and clearing the field does not snap
     * back to the default value mid-edit.
     */
    private val budgetDraft = MutableStateFlow<String?>(null)
    private val appliedBudget = budgetDraft
        .map { it?.toBudgetOrNull() }
        .debounce(BUDGET_DEBOUNCE_MS)
    private val variant = MutableStateFlow(0)

    private val context = combine(
        pricing,
        settingsRepository.settings,
        priceRepository.rates,
    ) { context, settings, rates ->
        context?.let {
            PlanContext(
                nutrition = it.nutrition,
                prices = it.prices.localized(
                    region = settings.region,
                    rateOverride = rates?.rateFor(settings.region.currency),
                ),
                currency = settings.region.currency,
                defaultBudget = settings.weeklyBudget,
                eaters = settings.eaters,
                diet = settings.diet,
                allergies = settings.allergies,
                targetKcal = settings.targetKcal,
                targetProtein = settings.targetProtein,
                targetFat = settings.targetFat,
                targetCarbs = settings.targetCarbs,
            )
        }
    }

    private val candidates = combine(
        repository.observeRecipes(""),
        pantryRepository.observeItems(),
        context,
    ) { recipes, pantry, context ->
        context?.let { planContext ->
            val allowed = recipes.filter { recipe ->
                planContext.diet.allows(recipe) &&
                    planContext.allergies.none { it.matches(recipe) }
            }
            val pantryNames = pantry.map { it.name }
            allowed
                .mapNotNull { recipe ->
                    val cached = prepare(recipe, planContext.prices, planContext.nutrition)
                    val cost = cached.costPerServing ?: return@mapNotNull null
                    MealCandidate(
                        recipe = recipe,
                        costPerServing = cost,
                        kcalPerServing = cached.facts?.kcal,
                        proteinPerServing = cached.facts?.protein,
                        fatPerServing = cached.facts?.fat,
                        carbsPerServing = cached.facts?.carbs,
                        coverage = engine.rankOne(recipe, pantryNames).coverage,
                    )
                }
                .distinctBy { it.recipe.id }
                .sortedWith(
                    compareBy<MealCandidate> { it.costPerServing }
                        .thenBy { it.recipe.name.lowercase() },
                )
        }
    }.flowOn(Dispatchers.Default)

    private val plan = combine(
        candidates,
        appliedBudget,
        context,
        variant,
    ) { candidates, budget, context, variant ->
        if (candidates == null || context == null) return@combine null
        planner.plan(
            candidates = candidates,
            budget = budget ?: context.defaultBudget,
            currency = context.currency,
            variant = variant,
            eaters = context.eaters,
            targetKcalPerDay = context.targetKcal.takeIf { it > 0 },
            targetProteinPerDay = context.targetProtein.takeIf { it > 0 },
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<PlanUiState> = combine(
        // Emit an empty plan immediately: the budget field must stay editable
        // while the first (expensive) plan pass is still running.
        plan.onStart { emit(null) },
        budgetDraft,
        context,
    ) { plan, budget, context ->
        PlanUiState(
            plan = plan,
            budgetText = budget ?: context?.defaultBudget?.toBudgetText().orEmpty(),
            currency = context?.currency ?: "USD",
            eaters = context?.eaters ?: 1,
            targetKcal = context?.targetKcal ?: 2000,
            targetProtein = context?.targetProtein ?: 100.0,
            targetFat = context?.targetFat ?: 70.0,
            targetCarbs = context?.targetCarbs ?: 250.0,
            isReady = plan != null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanUiState(),
    )

    init {
        viewModelScope.launch {
            pricing.value = PlanContext(
                nutrition = nutritionRepository.table(),
                prices = priceRepository.table(),
                currency = "USD",
                defaultBudget = 0.0,
                eaters = 1,
                diet = Diet.Any,
                allergies = emptySet(),
                targetKcal = 2000,
                targetProtein = 100.0,
                targetFat = 70.0,
                targetCarbs = 250.0,
            )
        }
    }

    fun onBudgetChange(value: String) {
        budgetDraft.value = value
            .filter { it.isDigit() || it == '.' || it == ',' }
            .take(MAX_BUDGET_LENGTH)
    }

    fun regenerate() {
        val current = uiState.value
        val amount = current.budgetText.toBudgetOrNull()
        viewModelScope.launch {
            if (amount != null) {
                settingsRepository.setBudget(amount, current.currency)
            }
            variant.value += 1
        }
    }

    private fun String.toBudgetOrNull(): Double? =
        trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    private fun Double.toBudgetText(): String =
        if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.US, "%.2f", this)

    companion object {
        private const val MAX_BUDGET_LENGTH = 9
        private const val BUDGET_DEBOUNCE_MS = 400L

        val Factory = appViewModelFactory { container ->
            PlanViewModel(
                repository = container.recipeRepository,
                pantryRepository = container.pantryRepository,
                nutritionRepository = container.nutritionRepository,
                priceRepository = container.priceRepository,
                settingsRepository = container.settingsRepository,
            )
        }
    }
}
