package com.mealfit.ui.screens.discover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.mealfit.R
import com.mealfit.data.network.DataError
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.search.Diet
import com.mealfit.ui.common.formatMoney

@Composable
fun DiscoverScreen(
    onRecipeClick: (String) -> Unit,
    viewModel: DiscoverViewModel = viewModel(factory = DiscoverViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DiscoverContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onBudgetChange = viewModel::onBudgetChange,
        onClearBudget = viewModel::clearBudget,
        onTogglePantry = viewModel::togglePantryOnly,
        onClearFilters = viewModel::clearFilters,
        onRetry = viewModel::retry,
        onRecipeClick = onRecipeClick,
    )
}

@Composable
private fun DiscoverContent(
    state: DiscoverUiState,
    onQueryChange: (String) -> Unit,
    onBudgetChange: (String) -> Unit,
    onClearBudget: () -> Unit,
    onTogglePantry: () -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onRecipeClick: (String) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "search") {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                placeholder = { Text(stringResource(R.string.discover_search_hint)) },
            )
        }

        if (state.pantrySize > 0) {
            item(key = "filter") {
                FilterChip(
                    selected = state.onlyPantry,
                    onClick = onTogglePantry,
                    label = { Text(stringResource(R.string.discover_match_pantry)) },
                )
            }
        }

        if (state.filters.hasFilters) {
            item(key = "smart_filters") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.filters.cuisine?.let { cuisine ->
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(stringResource(R.string.discover_filter_cuisine, cuisine))
                            },
                        )
                    }
                    if (state.filters.diet != Diet.Any) {
                        AssistChip(
                            onClick = {},
                            label = { Text(stringResource(state.filters.diet.labelRes())) },
                        )
                    }
                    state.filters.maxCostPerServing?.let { maxCost ->
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    stringResource(
                                        R.string.discover_filter_cost,
                                        formatMoney(maxCost, state.currency, locale),
                                    ),
                                )
                            },
                        )
                    }
                    TextButton(onClick = onClearFilters) {
                        Text(stringResource(R.string.discover_filter_clear))
                    }
                }
            }
        }

        item(key = "budget") {
            OutlinedTextField(
                value = state.budgetText,
                onValueChange = onBudgetChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.discover_budget_label, state.currency)) },
                placeholder = { Text(stringResource(R.string.discover_budget_hint)) },
                trailingIcon = {
                    if (state.budgetText.isNotEmpty()) {
                        IconButton(onClick = onClearBudget) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.discover_budget_clear),
                            )
                        }
                    }
                },
            )
        }

        if (state.isRefreshing) {
            item(key = "progress") {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        state.error?.let { error ->
            item(key = "error") {
                ErrorBanner(error = error, onRetry = onRetry)
            }
        }

        if (state.items.isEmpty() && !state.isRefreshing) {
            item(key = "empty") {
                Text(
                    text = stringResource(
                        if (state.budgetPerServing != null) {
                            R.string.discover_empty_budget
                        } else {
                            R.string.discover_empty
                        },
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }

        items(items = state.items, key = { it.recipe.id }) { ranked ->
            RecipeRow(
                ranked = ranked,
                currency = state.currency,
                showMatch = state.pantrySize > 0,
                onClick = { onRecipeClick(ranked.recipe.id) },
            )
        }
    }
}

@Composable
private fun RecipeRow(
    ranked: RankedRecipe,
    currency: String,
    showMatch: Boolean,
    onClick: () -> Unit,
) {
    val recipe = ranked.recipe
    val locale = LocalConfiguration.current.locales[0]
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = recipe.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(recipe.area, recipe.category).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ranked.costPerServing?.let { cost ->
                    Text(
                        text = stringResource(R.string.discover_cost, formatMoney(cost, currency, locale)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (showMatch && ranked.total > 0) {
                    Text(
                        text = stringResource(
                            R.string.discover_uses,
                            ranked.have.size,
                            ranked.total,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (ranked.missing.isEmpty()) {
                        Text(
                            text = stringResource(R.string.discover_nothing_to_buy),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = pluralStringResource(
                                R.plurals.missing_ingredient_count,
                                ranked.missing.size,
                                ranked.missing.size,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = pluralStringResource(
                            R.plurals.recipe_ingredient_count,
                            recipe.ingredients.size,
                            recipe.ingredients.size,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(error: DataError, onRetry: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = error.toMessage(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

@Composable
private fun DataError.toMessage(): String = when (this) {
    DataError.Network -> stringResource(R.string.error_network)
    is DataError.Http -> stringResource(R.string.error_http, code)
    DataError.Parse -> stringResource(R.string.error_parse)
    is DataError.Unknown -> stringResource(R.string.error_unknown)
}

private fun Diet.labelRes(): Int = when (this) {
    Diet.Any -> R.string.discover_filter_any
    Diet.Vegetarian -> R.string.discover_filter_vegetarian
    Diet.Vegan -> R.string.discover_filter_vegan
}
