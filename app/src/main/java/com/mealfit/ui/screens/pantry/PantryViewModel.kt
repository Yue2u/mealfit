package com.mealfit.ui.screens.pantry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.repository.AddPantryItemResult
import com.mealfit.data.repository.PantryRepository
import com.mealfit.domain.model.PantryItem
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PantryUiState(
    val items: List<PantryItem> = emptyList(),
    val input: String = "",
    val duplicateName: String? = null,
    val isLoading: Boolean = true,
)

class PantryViewModel(
    private val repository: PantryRepository,
) : ViewModel() {

    private val input = MutableStateFlow("")
    private val duplicateName = MutableStateFlow<String?>(null)
    private val isLoading = MutableStateFlow(true)

    val uiState: StateFlow<PantryUiState> = combine(
        repository.observeItems().onEach { isLoading.value = false },
        input,
        duplicateName,
        isLoading,
    ) { items, input, duplicate, loading ->
        PantryUiState(
            items = items,
            input = input,
            duplicateName = duplicate,
            isLoading = loading,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PantryUiState(),
    )

    fun onInputChange(value: String) {
        input.value = value
        duplicateName.value = null
    }

    fun addItem() {
        val raw = input.value
        viewModelScope.launch {
            when (repository.addItem(raw)) {
                AddPantryItemResult.Added -> {
                    input.value = ""
                    duplicateName.value = null
                }

                AddPantryItemResult.AlreadyExists -> {
                    duplicateName.value = raw.trim()
                }

                AddPantryItemResult.Blank -> Unit
            }
        }
    }

    fun removeItem(id: Long) {
        viewModelScope.launch { repository.removeItem(id) }
    }

    companion object {
        val Factory = appViewModelFactory { container ->
            PantryViewModel(container.pantryRepository)
        }
    }
}
