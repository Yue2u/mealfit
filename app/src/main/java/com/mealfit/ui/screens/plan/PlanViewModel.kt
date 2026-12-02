package com.mealfit.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.planning.MealPlanner
import com.mealfit.domain.planning.WeeklyPlan
import com.mealfit.domain.pricing.PriceTable
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class PlanUiState(
    val plan: WeeklyPlan? = null,
    val budgetText: String = "",
    val currency: String = "USD",
    val isReady: Boolean = false,
)

private data class PlanContext(
    val nutrition: NutritionTable,
    val prices: PriceTable,
    val currency: String,
    val defaultBudget: Double,
)

class PlanViewModel(
    repository: RecipeRepository,
    pantryRepository: PantryRepository,
    nutritionRepository: NutritionRepository,
    priceRepository: PriceRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val planner = MealPlanner()
    private val pricing = MutableStateFlow<PlanContext?>(null)
    private val budgetInput = MutableStateFlow("")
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
            )
        }
    }

    private val candidates = combine(
        repository.observeRecipes(""),
        pantryRepository.observeItems(),
        context,
    ) { recipes, pantry, context ->
        context?.let { planContext ->
            planner.candidates(
                recipes = recipes,
                pantryNames = pantry.map { it.name },
                prices = planContext.prices,
                nutrition = planContext.nutrition,
            )
        }
    }.flowOn(Dispatchers.Default)

    private val plan = combine(
        candidates,
        budgetInput,
        context,
        variant,
    ) { candidates, budget, context, variant ->
        if (candidates == null || context == null) return@combine null
        planner.plan(
            candidates = candidates,
            budget = budget.toBudgetOrNull() ?: context.defaultBudget,
            currency = context.currency,
            variant = variant,
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<PlanUiState> = combine(
        plan,
        budgetInput,
        context,
    ) { plan, budget, context ->
        PlanUiState(
            plan = plan,
            budgetText = budget.ifBlank { context?.defaultBudget?.toBudgetText().orEmpty() },
            currency = context?.currency ?: "USD",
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
            )
        }
    }

    fun onBudgetChange(value: String) {
        budgetInput.value = value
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
