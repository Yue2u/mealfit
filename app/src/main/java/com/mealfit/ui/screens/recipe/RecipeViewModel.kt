package com.mealfit.ui.screens.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.model.PantryItem
import com.mealfit.domain.model.Recipe
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

data class RecipeUiState(
    val recipe: Recipe? = null,
    val ranked: RankedRecipe? = null,
    val isLoading: Boolean = true,
)

class RecipeViewModel(
    repository: RecipeRepository,
    pantryRepository: PantryRepository,
    recipeId: String,
) : ViewModel() {

    private val engine = MealEngine()
    private val isLoading = MutableStateFlow(true)

    val uiState: StateFlow<RecipeUiState> = combine(
        repository.observeRecipe(recipeId).onEach { isLoading.value = false },
        pantryRepository.observeItems(),
        isLoading,
    ) { recipe, pantry, loading ->
        RecipeUiState(
            recipe = recipe,
            ranked = recipe?.let { engine.rankOne(it, pantry.map(PantryItem::name)) },
            isLoading = loading,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecipeUiState(),
    )

    companion object {
        fun factory(recipeId: String) = appViewModelFactory { container ->
            RecipeViewModel(
                repository = container.recipeRepository,
                pantryRepository = container.pantryRepository,
                recipeId = recipeId,
            )
        }
    }
}
