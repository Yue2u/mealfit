package com.mealfit.ui.screens.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.mealfit.R
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.RecipeCost
import com.mealfit.ui.common.formatMoney
import java.text.NumberFormat
import kotlin.math.roundToInt

@Composable
fun RecipeScreen(
    recipeId: String,
    onBack: () -> Unit,
    onAskChef: () -> Unit,
) {
    val viewModel: RecipeViewModel = viewModel(
        factory = remember(recipeId) { RecipeViewModel.factory(recipeId) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RecipeContent(
        state = state,
        onBack = onBack,
        onAddMissing = viewModel::addMissingToShoppingList,
        onAskChef = onAskChef,
    )
}

@Composable
private fun RecipeContent(
    state: RecipeUiState,
    onBack: () -> Unit,
    onAddMissing: () -> Unit,
    onAskChef: () -> Unit,
) {
    when {
        state.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        state.recipe == null -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.recipe_not_found),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> RecipeDetails(
            recipe = state.recipe,
            ranked = state.ranked,
            nutrition = state.nutrition,
            cost = state.cost,
            addedToShopping = state.addedToShopping,
            onAddMissing = onAddMissing,
            onAskChef = onAskChef,
            onBack = onBack,
        )
    }
}

@Composable
private fun RecipeDetails(
    recipe: Recipe,
    ranked: RankedRecipe?,
    nutrition: RecipeNutrition?,
    cost: RecipeCost?,
    addedToShopping: Boolean,
    onAddMissing: () -> Unit,
    onAskChef: () -> Unit,
    onBack: () -> Unit,
) {
    val steps = remember(recipe.instructions) { recipe.instructions.toSteps() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(onBack)
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        }

        item(key = "image") {
            AsyncImage(
                model = recipe.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }

        item(key = "meta") {
            val meta = listOfNotNull(recipe.area, recipe.category).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        if (nutrition != null) {
            item(key = "nutrition") {
                NutritionCard(nutrition = nutrition)
            }
        }

        if (cost != null) {
            item(key = "cost") {
                CostCard(cost = cost)
            }
        }

        item(key = "ask_chef") {
            OutlinedButton(
                onClick = onAskChef,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Text(stringResource(R.string.recipe_ask_chef))
            }
        }

        if (ranked != null) {
            if (ranked.have.isNotEmpty()) {
                item(key = "have_header") {
                    SectionTitle(
                        text = stringResource(R.string.recipe_have),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                items(count = ranked.have.size, key = { "have_$it" }) { index ->
                    IngredientRow(ingredient = ranked.have[index], have = true)
                }
            }
            if (ranked.missing.isNotEmpty()) {
                item(key = "buy_header") {
                    SectionTitle(
                        text = stringResource(R.string.recipe_to_buy),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                items(count = ranked.missing.size, key = { "buy_$it" }) { index ->
                    IngredientRow(ingredient = ranked.missing[index], have = false)
                }
                item(key = "add_shopping") {
                    Button(
                        onClick = onAddMissing,
                        enabled = !addedToShopping,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (addedToShopping) {
                                stringResource(R.string.recipe_added_to_shopping)
                            } else {
                                stringResource(R.string.recipe_add_missing)
                            },
                        )
                    }
                }
            }
        } else {
            item(key = "ingredients_header") {
                SectionTitle(
                    text = stringResource(R.string.recipe_ingredients),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(count = recipe.ingredients.size, key = { "ing_$it" }) { index ->
                IngredientRow(ingredient = recipe.ingredients[index], have = null)
            }
        }

        item(key = "divider") {
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        item(key = "steps_header") {
            SectionTitle(
                text = stringResource(R.string.recipe_steps),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        items(count = steps.size, key = { "step_$it" }) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${index + 1}.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = steps[index],
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.recipe_back),
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.padding(top = 8.dp),
    )
}

@Composable
private fun IngredientRow(ingredient: RecipeIngredient, have: Boolean?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (have != null) {
            Icon(
                imageVector = if (have) Icons.Filled.Check else Icons.Filled.ShoppingCart,
                contentDescription = null,
                tint = if (have) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = buildString {
                append(ingredient.name)
                if (ingredient.measure.isNotBlank()) append(" — ${ingredient.measure}")
            },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private val stepPrefix = Regex("""^\d+[.)]\s*""")

private fun String.toSteps(): List<String> = split(Regex("\\r?\\n"))
    .map { it.trim().replaceFirst(stepPrefix, "") }
    .filter(String::isNotEmpty)

@Composable
private fun NutritionCard(nutrition: RecipeNutrition) {
    val formatter = remember {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }
    }
    val facts = nutrition.perServing

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.recipe_nutrition_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.recipe_nutrition_kcal, facts.kcal.roundToInt()),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(
                    R.string.recipe_nutrition_macros,
                    formatter.format(facts.protein),
                    formatter.format(facts.fat),
                    formatter.format(facts.carbs),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.recipe_nutrition_note, nutrition.servings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (nutrition.matchedIngredients < nutrition.totalIngredients) {
                Text(
                    text = stringResource(
                        R.string.recipe_nutrition_partial,
                        nutrition.matchedIngredients,
                        nutrition.totalIngredients,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CostCard(cost: RecipeCost) {
    val locale = LocalConfiguration.current.locales[0]
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.recipe_cost_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.recipe_cost_per_serving,
                    formatMoney(cost.perServing, cost.currency, locale),
                ),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.recipe_cost_total,
                    cost.servings,
                    formatMoney(cost.total, cost.currency, locale),
                    cost.servings,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (cost.matchedIngredients < cost.totalIngredients) {
                Text(
                    text = stringResource(
                        R.string.recipe_cost_partial,
                        cost.matchedIngredients,
                        cost.totalIngredients,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
