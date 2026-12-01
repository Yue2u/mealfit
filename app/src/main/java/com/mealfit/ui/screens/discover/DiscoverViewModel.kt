package com.mealfit.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.network.DataError
import com.mealfit.data.network.Outcome
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.domain.model.Recipe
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
    val recipes: List<Recipe> = emptyList(),
    val isRefreshing: Boolean = false,
    val error: DataError? = null,
) {
    val isOfflineWithCache: Boolean
        get() = error != null && recipes.isNotEmpty()
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiscoverViewModel(
    private val repository: RecipeRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val isRefreshing = MutableStateFlow(false)
    private val error = MutableStateFlow<DataError?>(null)

    private val recipes = query
        .debounce(QUERY_DEBOUNCE_MS)
        .distinctUntilChanged()
        .flatMapLatest { repository.observeRecipes(it) }

    val uiState: StateFlow<DiscoverUiState> = combine(
        query,
        recipes,
        isRefreshing,
        error,
    ) { query, recipes, refreshing, error ->
        DiscoverUiState(
            query = query,
            recipes = recipes,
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
            DiscoverViewModel(container.recipeRepository)
        }
    }
}
