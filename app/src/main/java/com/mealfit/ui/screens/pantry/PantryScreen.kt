package com.mealfit.ui.screens.pantry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.model.PantryItem
import com.mealfit.ui.components.EmptyState
import com.mealfit.ui.components.GradientHero
import com.mealfit.ui.components.MealFitCard
import com.mealfit.ui.components.PillBadge
import com.mealfit.ui.theme.MealFitSpacing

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
    val count = state.items.size
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = MealFitSpacing.screenHorizontal,
                vertical = MealFitSpacing.screenVertical,
            )
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(MealFitSpacing.lg),
    ) {
        GradientHero(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pantry_hero_kicker).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                    Text(
                        text = pluralStringResource(R.plurals.pantry_item_count, count, count),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.pantry_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.84f),
                    )
                }
                Spacer(Modifier.width(MealFitSpacing.md))
                Text(
                    text = if (count == 0) "🧺" else "🥕",
                    fontSize = 44.sp,
                )
            }
        }

        MealFitCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                text = stringResource(R.string.pantry_add_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(MealFitSpacing.sm))
            OutlinedTextField(
                value = state.input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = state.duplicateName != null,
                shape = MaterialTheme.shapes.large,
                placeholder = { Text(stringResource(R.string.pantry_add_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                trailingIcon = {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        IconButton(onClick = onAdd) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.pantry_add_action),
                            )
                        }
                    }
                },
                supportingText = state.duplicateName?.let { name ->
                    { Text(stringResource(R.string.pantry_duplicate, name)) }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }

        if (count > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.pantry_items_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                PillBadge(
                    text = pluralStringResource(R.plurals.pantry_item_count, count, count),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        AnimatedVisibility(
            visible = count == 0 && !state.isLoading,
            enter = fadeIn(tween(220)) + expandVertically(tween(220)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
        ) {
            MealFitCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                EmptyState(
                    emoji = "🥕",
                    title = stringResource(R.string.pantry_empty_title),
                    message = stringResource(R.string.pantry_empty_hint),
                )
            }
        }

        AnimatedVisibility(
            visible = count > 0,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(140)),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
            ) {
                state.items.forEach { item ->
                    PantryChip(item = item, onRemove = { onRemove(item.id) })
                }
            }
        }
    }
}

@Composable
private fun PantryChip(item: PantryItem, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(start = MealFitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (item.quantity.isBlank()) item.name else "${item.name} · ${item.quantity}",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.pantry_remove_item, item.name),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(MealFitSpacing.xxs))
        }
    }
}
