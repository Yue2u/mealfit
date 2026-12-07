package com.mealfit.domain.matching

/**
 * Matches pantry products against recipe ingredient names.
 *
 * Deliberately deterministic: no network, no model, easy to unit-test.
 * The semantic matcher (EmbeddingGemma) will plug in behind the same interface later.
 */
object IngredientMatcher {

    private val tokenSynonyms = mapOf(
        "scallion" to "spring onion",
        "scallions" to "spring onions",
        "coriander" to "cilantro",
        "aubergine" to "eggplant",
        "courgette" to "zucchini",
        "prawn" to "shrimp",
        "prawns" to "shrimp",
        "mince" to "ground",
        "chilli" to "chili",
        "chillies" to "chilies",
    )

    fun normalize(raw: String): String = raw
        .lowercase()
        .map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("")
        .split(' ')
        .filter(String::isNotEmpty)
        .map(::singularize)
        .joinToString(" ")

    /**
     * Matching walks every nutrition and price entry for every ingredient of
     * every recipe, so the same names are tokenized millions of times. The
     * catalogues are immutable, which makes this cache safe.
     */
    private val tokenCache = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    fun tokens(raw: String): Set<String> = tokenCache.getOrPut(raw) {
        normalize(raw)
            .split(' ')
            .filter(String::isNotEmpty)
            .map { tokenSynonyms[it] ?: it }
            .flatMap { it.split(' ') }
            .toSet()
    }

    /**
     * Words that only narrow a product down ("chicken breast" is still chicken),
     * but do not change it ("milk chocolate" is not milk).
     */
    private val qualifiers = setOf(
        "breast", "thigh", "leg", "wing", "fillet", "ground", "minced",
        "fresh", "frozen", "large", "small", "medium", "whole",
        "chopped", "diced", "sliced", "grated", "peeled", "ripe",
        "boneless", "skinless", "organic", "raw", "cooked", "canned", "dried",
    )

    /**
     * True when the two names describe the same product: equal after normalisation,
     * or one differs from the other only by a qualifier ("chicken" vs "chicken breasts").
     */
    fun matches(pantryName: String, ingredientName: String): Boolean {
        val pantry = tokens(pantryName)
        val ingredient = tokens(ingredientName)
        if (pantry.isEmpty() || ingredient.isEmpty()) return false

        val onlyPantry = pantry - ingredient
        val onlyIngredient = ingredient - pantry
        return when {
            onlyPantry.isEmpty() && onlyIngredient.isEmpty() -> true
            onlyIngredient.isEmpty() -> onlyPantry.all { it in qualifiers }
            onlyPantry.isEmpty() -> onlyIngredient.all { it in qualifiers }
            else -> false
        }
    }

    /**
     * Semantic aliases are looser than pantry names: "bell pepper" should
     * match "red bell peppers" even though the recipe adds a descriptor. The
     * alias still has to appear in full, so "bell pepper" never matches
     * "black pepper".
     */
    fun matchesAlias(aliasName: String, ingredientName: String): Boolean {
        val alias = tokens(aliasName)
        val ingredient = tokens(ingredientName)
        return alias.isNotEmpty() && ingredient.containsAll(alias)
    }

    private fun singularize(token: String): String = when {
        token.length <= 3 -> token
        token.endsWith("ies") -> token.dropLast(3) + "y"
        token.endsWith("oes") -> token.dropLast(2)
        token.endsWith("ses") || token.endsWith("xes") || token.endsWith("ches") -> token.dropLast(2)
        token.endsWith("s") && !token.endsWith("ss") -> token.dropLast(1)
        else -> token
    }
}
