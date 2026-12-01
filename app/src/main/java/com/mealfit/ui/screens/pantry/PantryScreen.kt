package com.mealfit.ui.screens.pantry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.model.PantryItem

@Composable
fun PantryScreen(
    viewModel: PantryViewModel = viewModel(factory = PantryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PantryContent(
        state = state,
        onInputChange = viewModel::onInputChange,
        onAdd = viewModel::addItem,
        onRemove = viewModel::removeItem,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PantryContent(
    state: PantryUiState,
    onInputChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.pantry_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = state.input,
            onValueChange = onInputChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = state.duplicateName != null,
            label = { Text(stringResource(R.string.pantry_add_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
            trailingIcon = {
                IconButton(onClick = onAdd) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.pantry_add_action),
                    )
                }
            },
            supportingText = state.duplicateName?.let { name ->
                { Text(stringResource(R.string.pantry_duplicate, name)) }
            },
        )

        Text(
            text = pluralStringResource(
                R.plurals.pantry_item_count,
                state.items.size,
                state.items.size,
            ),
            style = MaterialTheme.typography.titleMedium,
        )

        if (state.items.isEmpty() && !state.isLoading) {
            Text(
                text = stringResource(R.string.pantry_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.items.forEach { item ->
                PantryChip(item = item, onRemove = { onRemove(item.id) })
            }
        }
    }
}

@Composable
private fun PantryChip(item: PantryItem, onRemove: () -> Unit) {
    InputChip(
        selected = false,
        onClick = {},
        label = {
            Text(
                if (item.quantity.isBlank()) item.name else "${item.name} · ${item.quantity}",
            )
        },
        trailingIcon = {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.pantry_remove_item, item.name),
                )
            }
        },
    )
}
