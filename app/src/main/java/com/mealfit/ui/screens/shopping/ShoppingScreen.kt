package com.mealfit.ui.screens.shopping

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.model.ShoppingItem
import com.mealfit.ui.components.EmptyState
import com.mealfit.ui.components.GradientHero
import com.mealfit.ui.components.MealFitCard
import com.mealfit.ui.components.PillBadge
import com.mealfit.ui.components.SectionHeader
import com.mealfit.ui.components.SoftProgressTrack
import com.mealfit.ui.theme.MealFitSpacing

@Composable
fun ShoppingScreen(
    viewModel: ShoppingViewModel = viewModel(factory = ShoppingViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ShoppingContent(
        state = state,
        onToggle = viewModel::toggle,
        onRemove = viewModel::remove,
        onClearChecked = viewModel::clearChecked,
    )
}

@Composable
private fun ShoppingContent(
    state: ShoppingUiState,
    onToggle: (ShoppingItem) -> Unit,
    onRemove: (Long) -> Unit,
    onClearChecked: () -> Unit,
) {
    val toBuy = state.items.filterNot { it.checked }
    val done = state.items.filter { it.checked }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = MealFitSpacing.screenHorizontal,
            vertical = MealFitSpacing.screenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
    ) {
        if (state.items.isNotEmpty()) {
            item(key = "progress") {
                ShoppingHeader(
                    state = state,
                    onClearChecked = onClearChecked,
                )
            }
        }

        if (state.items.isEmpty() && !state.isLoading) {
            item(key = "empty") {
                MealFitCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    EmptyState(
                        emoji = "🛒",
                        title = stringResource(R.string.shopping_empty_title),
                        message = stringResource(R.string.shopping_empty),
                    )
                }
            }
        }

        if (toBuy.isNotEmpty()) {
            item(key = "todo_header") {
                GroupHeader(
                    title = stringResource(R.string.shopping_group_todo),
                    count = toBuy.size,
                )
            }
            item(key = "todo_list") {
                ShoppingGroupCard(
                    items = toBuy,
                    onToggle = onToggle,
                    onRemove = onRemove,
                )
            }
        }

        if (done.isNotEmpty()) {
            item(key = "done_header") {
                GroupHeader(
                    title = stringResource(R.string.shopping_group_done),
                    count = done.size,
                )
            }
            item(key = "done_list") {
                ShoppingGroupCard(
                    items = done,
                    onToggle = onToggle,
                    onRemove = onRemove,
                )
            }
        }

        if (state.items.isNotEmpty()) {
            item(key = "bottom_space") {
                Spacer(Modifier.height(MealFitSpacing.sm))
            }
        }
    }
}

@Composable
private fun ShoppingHeader(
    state: ShoppingUiState,
    onClearChecked: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val onHero = colors.onPrimaryContainer
    val total = state.items.size
    val fraction by animateFloatAsState(
        targetValue = if (total == 0) 0f else state.checkedCount.toFloat() / total,
        animationSpec = tween(durationMillis = 450),
        label = "shoppingFraction",
    )
    val allDone = total > 0 && state.checkedCount == total

    GradientHero(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MealFitSpacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.shopping_progress_title).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = onHero.copy(alpha = 0.72f),
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.shopping_progress_count,
                        total,
                        state.checkedCount,
                        total,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = onHero,
                )
                if (allDone) {
                    Text(
                        text = stringResource(R.string.shopping_all_done),
                        style = MaterialTheme.typography.bodyMedium,
                        color = onHero.copy(alpha = 0.85f),
                    )
                }
            }
            Spacer(Modifier.width(MealFitSpacing.md))
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.size(62.dp),
                    color = onHero,
                    trackColor = onHero.copy(alpha = 0.2f),
                    strokeWidth = 7.dp,
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    text = "${(fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = onHero,
                )
            }
        }
        Spacer(Modifier.height(MealFitSpacing.md))
        SoftProgressTrack(
            fraction = fraction,
            color = onHero,
            trackColor = onHero.copy(alpha = 0.18f),
            height = 8.dp,
        )
        if (state.checkedCount > 0) {
            Spacer(Modifier.height(MealFitSpacing.sm))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClearChecked) {
                    Text(
                        text = stringResource(R.string.shopping_clear_checked),
                        color = onHero,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(title: String, count: Int) {
    SectionHeader(
        title = title,
        trailing = {
            PillBadge(
                text = "$count",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
private fun ShoppingGroupCard(
    items: List<ShoppingItem>,
    onToggle: (ShoppingItem) -> Unit,
    onRemove: (Long) -> Unit,
) {
    MealFitCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        contentPadding = PaddingValues(MealFitSpacing.xs),
    ) {
        items.forEachIndexed { index, item ->
            ShoppingRow(
                item = item,
                onToggle = { onToggle(item) },
                onRemove = { onRemove(item.id) },
            )
            if (index < items.lastIndex) {
                Spacer(Modifier.height(MealFitSpacing.xxs))
            }
        }
    }
}

@Composable
private fun ShoppingRow(
    item: ShoppingItem,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val checked = item.checked
    val background by animateColorAsState(
        targetValue = if (checked) colors.primaryContainer.copy(alpha = 0.4f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "rowBackground",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (checked) 0.6f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "rowAlpha",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .heightIn(min = MealFitSpacing.minTouchTarget)
            .padding(start = MealFitSpacing.md, end = MealFitSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (checked) colors.primary else Color.Transparent)
                .border(
                    width = if (checked) 0.dp else 1.5.dp,
                    color = if (checked) Color.Transparent else colors.outline,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = MealFitSpacing.sm),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                color = colors.onSurface.copy(alpha = contentAlpha),
                maxLines = 2,
            )
            if (item.quantity.isNotBlank()) {
                Text(
                    text = item.quantity,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = contentAlpha),
                    textDecoration = if (checked) TextDecoration.LineThrough else null,
                )
            }
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.shopping_remove_item, item.name),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
