package com.mealfit.ui.screens.recipe

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.mealfit.domain.search.UnitSystem
import com.mealfit.ui.common.formatIngredientMeasure
import com.mealfit.ui.common.formatMoney
import com.mealfit.ui.components.MealFitCard
import com.mealfit.ui.components.PillBadge
import com.mealfit.ui.components.SectionHeader
import com.mealfit.ui.components.SoftProgressTrack
import com.mealfit.ui.theme.MacroCarbs
import com.mealfit.ui.theme.MacroFat
import com.mealfit.ui.theme.MacroProtein
import com.mealfit.ui.theme.MealFitSpacing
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
        state.isLoading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        state.recipe == null -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(MealFitSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
        ) {
            BackButton(onBack = onBack)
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
            units = state.units,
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
    units: UnitSystem,
    onAddMissing: () -> Unit,
    onAskChef: () -> Unit,
    onBack: () -> Unit,
) {
    val steps = remember(recipe.instructions) { recipe.instructions.toSteps() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = MealFitSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
    ) {
        item(key = "hero") {
            RecipeHero(
                recipe = recipe,
                cost = cost,
                nutrition = nutrition,
                onBack = onBack,
            )
        }

        if (nutrition != null) {
            item(key = "nutrition") {
                NutritionCard(
                    nutrition = nutrition,
                    modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
                )
            }
        }

        if (cost != null) {
            item(key = "cost") {
                CostCard(
                    cost = cost,
                    modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
                )
            }
        }

        item(key = "ask_chef") {
            ChefCta(
                onClick = onAskChef,
                modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
            )
        }

        if (ranked != null) {
            if (ranked.have.isNotEmpty()) {
                item(key = "have_header") {
                    SectionHeader(
                        title = stringResource(R.string.recipe_have),
                        subtitle = stringResource(
                            R.string.recipe_have_summary,
                            ranked.have.size,
                            ranked.total,
                        ),
                        modifier = Modifier.padding(
                            start = MealFitSpacing.lg,
                            end = MealFitSpacing.lg,
                            top = MealFitSpacing.sm,
                        ),
                        trailing = {
                            PillBadge(
                                text = pluralStringResource(
                                    R.plurals.recipe_ingredient_count,
                                    ranked.have.size,
                                    ranked.have.size,
                                ),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        },
                    )
                }
                item(key = "have_list") {
                    IngredientList(
                        ingredients = ranked.have,
                        have = true,
                        units = units,
                        modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
                    )
                }
            }
            if (ranked.missing.isNotEmpty()) {
                item(key = "buy_header") {
                    SectionHeader(
                        title = stringResource(R.string.recipe_to_buy),
                        subtitle = pluralStringResource(
                            R.plurals.missing_ingredient_count,
                            ranked.missing.size,
                            ranked.missing.size,
                        ),
                        modifier = Modifier.padding(
                            start = MealFitSpacing.lg,
                            end = MealFitSpacing.lg,
                            top = MealFitSpacing.sm,
                        ),
                    )
                }
                item(key = "buy_list") {
                    IngredientList(
                        ingredients = ranked.missing,
                        have = false,
                        units = units,
                        modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
                    )
                }
                item(key = "add_shopping") {
                    AddMissingButton(
                        added = addedToShopping,
                        onClick = onAddMissing,
                        modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
                    )
                }
            }
        } else {
            item(key = "ingredients_header") {
                SectionHeader(
                    title = stringResource(R.string.recipe_ingredients),
                    modifier = Modifier.padding(
                        start = MealFitSpacing.lg,
                        end = MealFitSpacing.lg,
                        top = MealFitSpacing.sm,
                    ),
                )
            }
            item(key = "ingredients_list") {
                IngredientList(
                    ingredients = recipe.ingredients,
                    have = null,
                    units = units,
                    modifier = Modifier.padding(horizontal = MealFitSpacing.lg),
                )
            }
        }

        item(key = "steps_header") {
            SectionHeader(
                title = stringResource(R.string.recipe_steps),
                modifier = Modifier.padding(
                    start = MealFitSpacing.lg,
                    end = MealFitSpacing.lg,
                    top = MealFitSpacing.md,
                ),
            )
        }
        item(key = "steps_list") {
            MealFitCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MealFitSpacing.lg),
                contentPadding = PaddingValues(MealFitSpacing.lg),
            ) {
                steps.forEachIndexed { index, step ->
                    if (index > 0) {
                        Spacer(Modifier.height(MealFitSpacing.md))
                    }
                    StepRow(index = index, text = step)
                }
            }
        }
    }
}

@Composable
private fun RecipeHero(
    recipe: Recipe,
    cost: RecipeCost?,
    nutrition: RecipeNutrition?,
    onBack: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)),
    ) {
        AsyncImage(
            model = recipe.imageUrl,
            contentDescription = stringResource(R.string.recipe_photo_cd, recipe.name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.35f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.35f),
                            Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                ),
        )
        BackButton(
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(MealFitSpacing.md),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(MealFitSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
        ) {
            val meta = listOfNotNull(recipe.area, recipe.category).joinToString(" · ")
            if (meta.isNotEmpty()) {
                PillBadge(
                    text = meta,
                    containerColor = Color.Black.copy(alpha = 0.45f),
                    contentColor = Color.White,
                )
            }
            Text(
                text = recipe.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.sm)) {
                cost?.let {
                    PillBadge(
                        text = stringResource(
                            R.string.recipe_cost_per_serving,
                            formatMoney(it.perServing, it.currency, locale),
                        ),
                        icon = Icons.Filled.ShoppingCart,
                        containerColor = Color.White.copy(alpha = 0.92f),
                        contentColor = Color(0xFF12281A),
                    )
                }
                nutrition?.let {
                    PillBadge(
                        text = stringResource(
                            R.string.recipe_nutrition_kcal,
                            it.perServing.kcal.roundToInt(),
                        ),
                        containerColor = Color.Black.copy(alpha = 0.5f),
                        contentColor = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackButton(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.recipe_back),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NutritionCard(nutrition: RecipeNutrition, modifier: Modifier = Modifier) {
    val formatter = remember {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }
    }
    val facts = nutrition.perServing
    val maxMacro = maxOf(facts.protein, facts.fat, facts.carbs, 1.0)

    MealFitCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.recipe_nutrition_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(MealFitSpacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.recipe_nutrition_kcal, facts.kcal.roundToInt()),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            PillBadge(
                text = stringResource(R.string.recipe_nutrition_note, nutrition.servings),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(MealFitSpacing.lg))
        MacroBar(
            label = stringResource(R.string.recipe_macro_protein),
            value = formatter.format(facts.protein),
            fraction = (facts.protein / maxMacro).toFloat(),
            color = MacroProtein,
        )
        Spacer(Modifier.height(MealFitSpacing.md))
        MacroBar(
            label = stringResource(R.string.recipe_macro_fat),
            value = formatter.format(facts.fat),
            fraction = (facts.fat / maxMacro).toFloat(),
            color = MacroFat,
        )
        Spacer(Modifier.height(MealFitSpacing.md))
        MacroBar(
            label = stringResource(R.string.recipe_macro_carbs),
            value = formatter.format(facts.carbs),
            fraction = (facts.carbs / maxMacro).toFloat(),
            color = MacroCarbs,
        )
        if (nutrition.matchedIngredients < nutrition.totalIngredients) {
            Spacer(Modifier.height(MealFitSpacing.md))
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

@Composable
private fun MacroBar(
    label: String,
    value: String,
    fraction: Float,
    color: Color,
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "macroFraction",
    )
    Column(verticalArrangement = Arrangement.spacedBy(MealFitSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.recipe_grams, value),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        SoftProgressTrack(
            fraction = animatedFraction,
            color = color,
            height = 8.dp,
        )
    }
}

@Composable
private fun CostCard(cost: RecipeCost, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    MealFitCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.recipe_cost_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
                Text(
                    text = stringResource(
                        R.string.recipe_cost_per_serving,
                        formatMoney(cost.perServing, cost.currency, locale),
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Icon(
                imageVector = Icons.Filled.ShoppingCart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(MealFitSpacing.sm))
        Text(
            text = pluralStringResource(
                R.plurals.recipe_cost_total,
                cost.servings,
                formatMoney(cost.total, cost.currency, locale),
                cost.servings,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (cost.matchedIngredients < cost.totalIngredients) {
            Text(
                text = stringResource(
                    R.string.recipe_cost_partial,
                    cost.matchedIngredients,
                    cost.totalIngredients,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun ChefCta(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp),
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(horizontal = MealFitSpacing.lg),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.recipe_ask_chef),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.recipe_chef_cta_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(MealFitSpacing.sm))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
        )
    }
}

@Composable
private fun IngredientList(
    ingredients: List<RecipeIngredient>,
    have: Boolean?,
    units: UnitSystem,
    modifier: Modifier = Modifier,
) {
    MealFitCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        contentPadding = PaddingValues(vertical = MealFitSpacing.xs),
    ) {
        ingredients.forEachIndexed { index, ingredient ->
            IngredientRow(ingredient = ingredient, have = have, units = units)
            if (index < ingredients.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp, end = MealFitSpacing.lg),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
            }
        }
    }
}

@Composable
private fun IngredientRow(ingredient: RecipeIngredient, have: Boolean?, units: UnitSystem) {
    val colors = MaterialTheme.colorScheme
    val tint = when (have) {
        true -> colors.primary
        false -> colors.tertiary
        null -> colors.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MealFitSpacing.lg, vertical = MealFitSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (have != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (have) Icons.Filled.Check else Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ingredient.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (ingredient.measure.isNotBlank()) {
                Text(
                    text = formatIngredientMeasure(ingredient.measure, units),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AddMissingButton(
    added: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !added,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Icon(
            imageVector = if (added) Icons.Filled.CheckCircle else Icons.Filled.ShoppingCart,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(MealFitSpacing.sm))
        Text(
            text = if (added) {
                stringResource(R.string.recipe_added_to_shopping)
            } else {
                stringResource(R.string.recipe_add_missing)
            },
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun StepRow(index: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}

private val stepPrefix = Regex("""^\d+[.)]\s*""")

private fun String.toSteps(): List<String> = split(Regex("\\r?\\n"))
    .map { it.trim().replaceFirst(stepPrefix, "") }
    .filter(String::isNotEmpty)
