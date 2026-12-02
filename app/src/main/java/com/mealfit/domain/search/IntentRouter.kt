package com.mealfit.domain.search

/**
 * Deterministic natural-language router: "cheap Italian pasta under 2" becomes
 * query "pasta" + cuisine Italian + max cost 2. It is the always-available
 * fallback for FunctionGemma: no model, no network, fully unit-tested.
 */
class IntentRouter {

    fun route(text: String): MealFilters {
        val source = text.trim()
        if (source.isEmpty()) return MealFilters()

        val lower = source.lowercase()
        val cuisineMatch = CUISINES.entries.firstOrNull { (needle, _) ->
            lower.contains(needle)
        }
        val diet = when {
            lower.contains("vegan") || lower.contains("веган") -> Diet.Vegan
            lower.contains("vegetarian") || lower.contains("вегетариан") -> Diet.Vegetarian
            else -> Diet.Any
        }
        val costMatch = COST_REGEX.find(source)
        val maxCost = costMatch
            ?.groupValues
            ?.getOrNull(1)
            ?.replace(',', '.')
            ?.toDoubleOrNull()
            ?.takeIf { it > 0 }

        if (cuisineMatch == null && diet == Diet.Any && maxCost == null) {
            return MealFilters(query = source)
        }

        var remaining = source
        cuisineMatch?.let { (needle, _) ->
            val word = Regex(
                "(?i)(?<![\\p{L}])[\\p{L}]*${Regex.escape(needle)}[\\p{L}]*",
            )
            remaining = remaining.replace(word, " ")
        }
        remaining = remaining
            .replace(DIET_WORDS, " ")
            .replace(FILLER_WORDS, " ")
        costMatch?.let { remaining = remaining.replace(it.value, " ", ignoreCase = true) }

        val query = remaining
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim(' ', ',', '.', '!', '?', ';', ':')

        return MealFilters(
            query = query,
            cuisine = cuisineMatch?.value,
            diet = diet,
            maxCostPerServing = maxCost,
        )
    }

    private companion object {
        /**
         * English and Russian stems mapped to TheMealDB area names.
         */
        val CUISINES: Map<String, String> = linkedMapOf(
            "italian" to "Italian",
            "итальян" to "Italian",
            "french" to "French",
            "француз" to "French",
            "japanese" to "Japanese",
            "япон" to "Japanese",
            "chinese" to "Chinese",
            "китай" to "Chinese",
            "indian" to "Indian",
            "индий" to "Indian",
            "mexican" to "Mexican",
            "мексикан" to "Mexican",
            "thai" to "Thai",
            "тайск" to "Thai",
            "greek" to "Greek",
            "греч" to "Greek",
            "spanish" to "Spanish",
            "испан" to "Spanish",
            "turkish" to "Turkish",
            "турец" to "Turkish",
            "american" to "American",
            "америк" to "American",
            "british" to "British",
            "британ" to "British",
            "irish" to "Irish",
            "ирланд" to "Irish",
            "russian" to "Russian",
            "русск" to "Russian",
            "ukrainian" to "Ukrainian",
            "украин" to "Ukrainian",
            "polish" to "Polish",
            "польск" to "Polish",
            "portuguese" to "Portuguese",
            "португал" to "Portuguese",
            "moroccan" to "Moroccan",
            "марокк" to "Moroccan",
            "tunisian" to "Tunisian",
            "тунис" to "Tunisian",
            "egyptian" to "Egyptian",
            "египет" to "Egyptian",
            "croatian" to "Croatian",
            "хорват" to "Croatian",
            "dutch" to "Dutch",
            "голланд" to "Dutch",
            "jamaican" to "Jamaican",
            "ямайк" to "Jamaican",
            "kenyan" to "Kenyan",
            "кений" to "Kenyan",
            "malaysian" to "Malaysian",
            "малайз" to "Malaysian",
            "filipino" to "Filipino",
            "филиппин" to "Filipino",
            "vietnamese" to "Vietnamese",
            "вьетнам" to "Vietnamese",
            "canadian" to "Canadian",
            "канад" to "Canadian",
        )

        val DIET_WORDS = Regex("(?i)(вегетариан[\\p{L}]*|веган[\\p{L}]*|vegetarian|vegan)")
        val FILLER_WORDS = Regex(
            "(?i)(?<![\\p{L}])(cheap|budget|dish|recipe|food|something|please|" +
                "дешев[\\p{L}]*|блюд[\\p{L}]*|рецепт[\\p{L}]*|еда|что-нибудь|пожалуйста|" +
                "вкусн[\\p{L}]*)(?![\\p{L}])",
        )
        val COST_REGEX = Regex(
            "(?i)(?:under|below|less than|max|up to|до|дешевле|не дороже|бюджет(?:ом)?|максимум)" +
                "\\s*(?:\\$|€|£|₽|usd|eur|gbp|rub)?\\s*([0-9]+(?:[.,][0-9]+)?)",
        )
    }
}
