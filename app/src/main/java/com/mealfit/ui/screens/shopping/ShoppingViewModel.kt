package com.mealfit.ui.screens.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.repository.ShoppingRepository
import com.mealfit.domain.model.ShoppingItem
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShoppingUiState(
    val items: List<ShoppingItem> = emptyList(),
    val isLoading: Boolean = true,
) {
    val checkedCount: Int get() = items.count { it.checked }
}

class ShoppingViewModel(
    private val repository: ShoppingRepository,
) : ViewModel() {

    private val isLoading = MutableStateFlow(true)

    val uiState: StateFlow<ShoppingUiState> = repository.observeItems()
        .onEach { isLoading.value = false }
        .combine(isLoading) { items, loading ->
            ShoppingUiState(items = items, isLoading = loading)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ShoppingUiState(),
        )

    fun toggle(item: ShoppingItem) {
        viewModelScope.launch { repository.setChecked(item.id, !item.checked) }
    }

    fun remove(id: Long) {
        viewModelScope.launch { repository.remove(id) }
    }

    fun clearChecked() {
        viewModelScope.launch { repository.clearChecked() }
    }

    companion object {
        val Factory = appViewModelFactory { container ->
            ShoppingViewModel(container.shoppingRepository)
        }
    }
}
