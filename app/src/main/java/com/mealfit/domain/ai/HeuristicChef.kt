package com.mealfit.domain.ai

import com.mealfit.domain.matching.IngredientMatcher
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.RecipeCost
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Deterministic local chef used when the model file is absent or fails.
 * It only repeats facts from the recipe, nutrition and price tables, so it
 * works in airplane mode and never invents numbers.
 */
class HeuristicChef {

    fun answer(
        recipe: Recipe,
        nutrition: RecipeNutrition?,
        cost: RecipeCost?,
        question: String,
        language: String,
    ): String {
        val russian = language.lowercase().startsWith("ru")
        val lower = question.lowercase()
        val locale = if (russian) Locale("ru", "RU") else Locale.ENGLISH

        if (lower.containsAny("replace", "substitute", "instead", "замен", "вместо", "без ")) {
            return substitutionAnswer(recipe, question, russian)
        }
        if (lower.containsAny("calorie", "kcal", "protein", "macro", "калор", "ккал", "белк", "жир", "углевод", "кбжу")) {
            return nutritionAnswer(nutrition, russian, locale)
        }
        if (lower.containsAny("cost", "price", "budget", "cheap", "стоим", "цен", "бюджет", "дешев")) {
            return costAnswer(cost, russian, locale)
        }
        if (lower.containsAny("serving", "portion", "scale", "порци", "порцию", "масштаб", "количеств")) {
            return servingsAnswer(nutrition, russian)
        }
        if (lower.containsAny("time", "minutes", "долго", "время", "минут")) {
            return if (russian) {
                "TheMealDB не хранит время готовки, поэтому я не могу его оценить. " +
                    "Смотрите шаги: они подскажут, сколько всё займёт."
            } else {
                "TheMealDB doesn't provide cooking time, so I can't estimate it. " +
                    "Check the steps to judge how long the dish takes."
            }
        }
        return summaryAnswer(recipe, nutrition, cost, russian, locale)
    }

    private fun substitutionAnswer(recipe: Recipe, question: String, russian: Boolean): String {
        val normalizedQuestion = IngredientMatcher.normalize(question)
        val hintedKey = RUSSIAN_HINTS.entries
            .firstOrNull { (hint, _) -> question.lowercase().contains(hint) }
            ?.value
        val mentioned = recipe.ingredients.firstOrNull { ingredient ->
            hintedKey != null && IngredientMatcher.matches(hintedKey, ingredient.name)
        } ?: recipe.ingredients.firstOrNull { ingredient ->
            val normalized = IngredientMatcher.normalize(ingredient.name)
            normalized.isNotEmpty() &&
                normalizedQuestion.contains(normalized) &&
                SUBSTITUTES.keys.any { key -> IngredientMatcher.matches(key, ingredient.name) }
        }
        val target = mentioned
            ?: recipe.ingredients.firstOrNull { ingredient ->
                SUBSTITUTES.keys.any { key -> IngredientMatcher.matches(key, ingredient.name) }
            }

        val suggestion = target?.let { ingredient ->
            SUBSTITUTES.entries.firstOrNull { (key, _) ->
                IngredientMatcher.matches(key, ingredient.name)
            }?.value
        }

        return when {
            target != null && suggestion != null -> {
                val text = if (russian) suggestion.second else suggestion.first
                if (russian) {
                    "Вместо «${target.name}» можно попробовать: $text."
                } else {
                    "For ${target.name}, try: $text."
                }
            }

            russian -> "Уточните, какой ингредиент заменить, и я предложу замену из базового набора: " +
                "яйца, молоко, масло, сливки, мука, сахар, сыр, мясо."
            else -> "Tell me which ingredient to replace and I'll suggest a swap from a basic set: " +
                "eggs, milk, butter, cream, flour, sugar, cheese, meat."
        }
    }

    private fun nutritionAnswer(
        nutrition: RecipeNutrition?,
        russian: Boolean,
        locale: Locale,
    ): String {
        if (nutrition == null) {
            return if (russian) {
                "Для этого блюда нет оценки КБЖУ: не хватает мер или данных о продуктах."
            } else {
                "There is no nutrition estimate for this dish: some measures or products are missing."
            }
        }
        val number = decimalFormat(locale)
        val facts = nutrition.perServing
        return if (russian) {
            "На порцию примерно ${facts.kcal.roundToInt()} ккал: " +
                "белки ${number.format(facts.protein)} г, жиры ${number.format(facts.fat)} г, " +
                "углеводы ${number.format(facts.carbs)} г. " +
                "Оценка по ${nutrition.matchedIngredients} из ${nutrition.totalIngredients} ингредиентов."
        } else {
            "About ${facts.kcal.roundToInt()} kcal per serving: " +
                "protein ${number.format(facts.protein)} g, fat ${number.format(facts.fat)} g, " +
                "carbs ${number.format(facts.carbs)} g. " +
                "Based on ${nutrition.matchedIngredients} of ${nutrition.totalIngredients} ingredients."
        }
    }

    private fun costAnswer(cost: RecipeCost?, russian: Boolean, locale: Locale): String {
        if (cost == null) {
            return if (russian) {
                "Для этого блюда нет оценки стоимости: цены известны не для всех ингредиентов."
            } else {
                "There is no cost estimate for this dish: not every ingredient has a known price."
            }
        }
        val money = moneyFormat(locale, cost.currency)
        return if (russian) {
            "Примерно ${money.format(cost.perServing)} за порцию, " +
                "всего ${money.format(cost.total)} на ${cost.servings} порции. " +
                "Это офлайн-оценка, а не чек из магазина."
        } else {
            "About ${money.format(cost.perServing)} per serving, " +
                "${money.format(cost.total)} for ${cost.servings} servings. " +
                "It is an offline estimate, not a shop quote."
        }
    }

    private fun servingsAnswer(nutrition: RecipeNutrition?, russian: Boolean): String {
        val servings = nutrition?.servings
        return when {
            servings == null && russian -> "Количество порций зависит от рецепта; в приложении оценка идёт на 4 порции."
            servings == null -> "Servings depend on the recipe; the app estimates for 4 servings."
            russian -> "Оценка рассчитана на $servings порции. Для другого количества делите или " +
                "умножайте каждый ингредиент пропорционально."
            else -> "The estimate is for $servings servings. For another amount, scale every " +
                "ingredient proportionally."
        }
    }

    private fun summaryAnswer(
        recipe: Recipe,
        nutrition: RecipeNutrition?,
        cost: RecipeCost?,
        russian: Boolean,
        locale: Locale,
    ): String {
        val kcal = nutrition?.let { "≈ ${it.perServing.kcal.roundToInt()} kcal" } ?: "—"
        val price = cost?.let { moneyFormat(locale, it.currency).format(it.perServing) } ?: "—"
        val ingredients = recipe.ingredients.take(5).joinToString(", ") { it.name }
        return if (russian) {
            "«${recipe.name}»: ${recipe.ingredients.size} ингредиентов ($ingredients). " +
                "На порцию примерно $kcal и $price. " +
                "Спросите про замену продукта, КБЖУ или стоимость."
        } else {
            "${recipe.name}: ${recipe.ingredients.size} ingredients ($ingredients). " +
                "Per serving about $kcal and $price. " +
                "Ask about substitutions, macros or cost."
        }
    }

    private fun decimalFormat(locale: Locale): NumberFormat =
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }

    private fun moneyFormat(locale: Locale, currency: String): NumberFormat =
        NumberFormat.getCurrencyInstance(locale).apply {
            runCatching { this.currency = Currency.getInstance(currency) }
        }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { contains(it) }

    private val SUBSTITUTES: Map<String, Pair<String, String>> = mapOf(
        "egg" to (
            "yogurt or mashed banana in baking, tofu in savoury dishes" to
                "йогурт или банан в выпечке, тофу в несладких блюдах"
        ),
        "milk" to (
            "water with a little butter, or any plant milk" to
                "вода с небольшим количеством масла или любое растительное молоко"
        ),
        "butter" to (
            "olive oil (use about three quarters of the amount) or margarine" to
                "оливковое масло (около 3/4 количества) или маргарин"
            ),
        "cream" to (
            "milk with butter, or coconut milk" to
                "молоко с маслом или кокосовое молоко"
            ),
        "flour" to (
            "cornstarch (half the amount) or oat flour" to
                "кукурузный крахмал (половина количества) или овсяная мука"
            ),
        "sugar" to (
            "honey (three quarters of the amount) or maple syrup" to
                "мёд (3/4 количества) или кленовый сироп"
            ),
        "cheese" to (
            "another melting cheese or nutritional yeast" to
                "другой плавящийся сыр или пищевые дрожжи"
            ),
        "chicken" to (
            "turkey, tofu or chickpeas" to
                "индейка, тофу или нут"
            ),
        "beef" to (
            "lamb, mushrooms or lentils" to
                "баранина, грибы или чечевица"
            ),
        "soy sauce" to (
            "tamari, or a little salt with vinegar" to
                "тамари или немного соли с уксусом"
            ),
    )

    /** Russian words in the question map back to the English substitution keys. */
    private val RUSSIAN_HINTS: Map<String, String> = mapOf(
        "яй" to "egg",
        "молок" to "milk",
        "масл" to "butter",
        "сливк" to "cream",
        "мук" to "flour",
        "сахар" to "sugar",
        "сыр" to "cheese",
        "куриц" to "chicken",
        "мяс" to "beef",
        "соев" to "soy sauce",
    )
}
