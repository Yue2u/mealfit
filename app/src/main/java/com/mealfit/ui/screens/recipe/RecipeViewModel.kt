package com.mealfit.ui.screens.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.repository.ShoppingRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.model.PantryItem
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.NutritionCalculator
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.nutrition.RecipeNutrition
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
    val addedToShopping: Boolean = false,
    val isLoading: Boolean = true,
)

class RecipeViewModel(
    repository: RecipeRepository,
    pantryRepository: PantryRepository,
    nutritionRepository: NutritionRepository,
    private val shoppingRepository: ShoppingRepository,
    recipeId: String,
) : ViewModel() {

    private val engine = MealEngine()
    private val calculator = NutritionCalculator()
    private val isLoading = MutableStateFlow(true)
    private val nutritionTable = MutableStateFlow<NutritionTable?>(null)
    private val addedToShopping = MutableStateFlow(false)

    init {
        viewModelScope.launch { nutritionTable.value = nutritionRepository.table() }
    }

    val uiState: StateFlow<RecipeUiState> = combine(
        repository.observeRecipe(recipeId).onEach { isLoading.value = false },
        pantryRepository.observeItems(),
        isLoading,
        nutritionTable,
        addedToShopping,
    ) { recipe, pantry, loading, table, added ->
        RecipeUiState(
            recipe = recipe,
            ranked = recipe?.let { engine.rankOne(it, pantry.map(PantryItem::name)) },
            nutrition = if (recipe != null && table != null) {
                calculator.perServing(recipe, table)
            } else {
                null
            },
            addedToShopping = added,
            isLoading = loading,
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
                shoppingRepository = container.shoppingRepository,
                recipeId = recipeId,
            )
        }
    }
}
