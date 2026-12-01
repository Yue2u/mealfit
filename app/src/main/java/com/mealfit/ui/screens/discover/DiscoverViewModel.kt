package com.mealfit.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.network.DataError
import com.mealfit.data.network.Outcome
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.matching.RankedRecipe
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
    val items: List<RankedRecipe> = emptyList(),
    val pantrySize: Int = 0,
    val onlyPantry: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: DataError? = null,
)

private data class RankedData(
    val items: List<RankedRecipe>,
    val pantrySize: Int,
    val onlyPantry: Boolean,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiscoverViewModel(
    private val repository: RecipeRepository,
    pantryRepository: PantryRepository,
) : ViewModel() {

    private val engine = MealEngine()

    private val query = MutableStateFlow("")
    private val onlyPantry = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val error = MutableStateFlow<DataError?>(null)

    private val ranked = combine(
        query
            .debounce(QUERY_DEBOUNCE_MS)
            .distinctUntilChanged()
            .flatMapLatest { repository.observeRecipes(it) },
        pantryRepository.observeItems(),
        onlyPantry,
    ) { recipes, pantry, only ->
        RankedData(
            items = engine.rank(recipes, pantry, onlyWithMatches = only),
            pantrySize = pantry.size,
            onlyPantry = only,
        )
    }

    val uiState: StateFlow<DiscoverUiState> = combine(
        ranked,
        query,
        isRefreshing,
        error,
    ) { data, query, refreshing, error ->
        DiscoverUiState(
            query = query,
            items = data.items,
            pantrySize = data.pantrySize,
            onlyPantry = data.onlyPantry,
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

    companion object {
        private const val QUERY_DEBOUNCE_MS = 300L
        private const val NETWORK_DEBOUNCE_MS = 600L
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = appViewModelFactory { container ->
            DiscoverViewModel(
                repository = container.recipeRepository,
                pantryRepository = container.pantryRepository,
            )
        }
    }
}
