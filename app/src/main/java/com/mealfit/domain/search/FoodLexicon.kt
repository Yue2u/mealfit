package com.mealfit.domain.search

import com.mealfit.domain.model.Recipe

/**
 * Bilingual food glossary shared by search and pantry matching.
 *
 * TheMealDB only ships English names and ingredients, while the UI and the
 * user are free to type Russian ("курица", "куриный суп"). The glossary maps
 * common Russian food stems to English words so both the catalogue search and
 * the pantry use the same vocabulary. It is deterministic, offline and small
 * on purpose: no model, no network, easy to unit-test and extend.
 */
object FoodLexicon {

    /**
     * Key is a lowercase stem (at least 3 letters). Values are English words
     * that should be searched for as well. Longest matching key wins, so
     * "виноград" is a grape and not wine.
     */
    private val translations: Map<String, List<String>> = mapOf(
        // Meat and poultry.
        "куриц" to listOf("chicken"),
        "курин" to listOf("chicken"),
        "курочк" to listOf("chicken"),
        "цыплен" to listOf("chicken"),
        "говяд" to listOf("beef"),
        "свинин" to listOf("pork"),
        "свин" to listOf("pork"),
        "баранин" to listOf("lamb"),
        "баран" to listOf("lamb"),
        "индейк" to listOf("turkey"),
        "утк" to listOf("duck"),
        "ветчин" to listOf("ham"),
        "бекон" to listOf("bacon"),
        "сосиск" to listOf("sausage"),
        "колбас" to listOf("sausage"),
        "фарш" to listOf("minced", "ground"),
        "мяс" to listOf("meat"),
        "грудк" to listOf("breast"),
        "бедр" to listOf("thigh"),
        "ножк" to listOf("leg"),
        "филе" to listOf("fillet"),

        // Fish and seafood.
        "рыб" to listOf("fish"),
        "лосос" to listOf("salmon"),
        "тунц" to listOf("tuna"),
        "треск" to listOf("cod"),
        "креветк" to listOf("prawn", "shrimp"),
        "морепродукт" to listOf("seafood"),
        "мидии" to listOf("mussel"),
        "кальмар" to listOf("squid"),
        "краб" to listOf("crab"),

        // Eggs and dairy.
        "яйц" to listOf("egg"),
        "яичн" to listOf("egg"),
        "молок" to listOf("milk"),
        "сыр" to listOf("cheese"),
        "сырн" to listOf("cheese"),
        "творог" to listOf("cottage cheese"),
        "сметан" to listOf("cream"),
        "йогурт" to listOf("yogurt"),
        "сливк" to listOf("cream"),

        // Vegetables and greens.
        "картоф" to listOf("potato"),
        "картошк" to listOf("potato"),
        "помидор" to listOf("tomato"),
        "томат" to listOf("tomato"),
        "огурец" to listOf("cucumber"),
        "огурц" to listOf("cucumber"),
        "лук" to listOf("onion"),
        "луков" to listOf("onion"),
        "чеснок" to listOf("garlic"),
        "чесночн" to listOf("garlic"),
        "морков" to listOf("carrot"),
        "капуст" to listOf("cabbage"),
        "перец" to listOf("pepper"),
        "баклажан" to listOf("aubergine", "eggplant"),
        "кабачок" to listOf("courgette", "zucchini"),
        "кабачк" to listOf("courgette", "zucchini"),
        "тыкв" to listOf("pumpkin"),
        "гриб" to listOf("mushroom"),
        "шпинат" to listOf("spinach"),
        "салат" to listOf("salad", "lettuce"),
        "кукуруз" to listOf("corn"),
        "горох" to listOf("pea"),
        "горош" to listOf("pea"),
        "фасол" to listOf("bean"),
        "чечевиц" to listOf("lentil"),
        "брокколи" to listOf("broccoli"),
        "сельдерей" to listOf("celery"),
        "свекл" to listOf("beetroot"),
        "редис" to listOf("radish"),
        "авокадо" to listOf("avocado"),
        "оливк" to listOf("olive"),
        "маслин" to listOf("olive"),
        "имбир" to listOf("ginger"),

        // Grains, pasta and bakery.
        "рис" to listOf("rice"),
        "рисов" to listOf("rice"),
        "макарон" to listOf("pasta"),
        "паст" to listOf("pasta"),
        "спагетт" to listOf("spaghetti"),
        "хлеб" to listOf("bread"),
        "мук" to listOf("flour"),
        "овсян" to listOf("oats"),
        "гречк" to listOf("buckwheat"),
        "лапш" to listOf("noodle"),
        "булгур" to listOf("bulgur"),
        "кускус" to listOf("couscous"),

        // Fruit.
        "яблок" to listOf("apple"),
        "банан" to listOf("banana"),
        "лимон" to listOf("lemon"),
        "апельсин" to listOf("orange"),
        "клубник" to listOf("strawberry"),
        "вишн" to listOf("cherry"),
        "виноград" to listOf("grape"),
        "персик" to listOf("peach"),
        "груш" to listOf("pear"),
        "ананас" to listOf("pineapple"),
        "манго" to listOf("mango"),

        // Pantry staples.
        "соль" to listOf("salt"),
        "сахар" to listOf("sugar"),
        "соус" to listOf("sauce"),
        "уксус" to listOf("vinegar"),
        "вино" to listOf("wine"),
        "мед" to listOf("honey"),
        "орех" to listOf("nut"),
        "орешк" to listOf("nut"),
        "миндал" to listOf("almond"),
        "шоколад" to listOf("chocolate"),
        "какао" to listOf("cocoa"),
        "кориц" to listOf("cinnamon"),
        "куркум" to listOf("turmeric"),
        "специ" to listOf("spice"),
        "зелен" to listOf("herb"),
        "петрушк" to listOf("parsley"),
        "укроп" to listOf("dill"),
        "кинз" to listOf("coriander"),
        "базилик" to listOf("basil"),
        "мят" to listOf("mint"),

        // Dish types.
        "суп" to listOf("soup"),
        "торт" to listOf("cake"),
        "пирог" to listOf("pie"),
        "печень" to listOf("biscuit", "cookie"),
        "каш" to listOf("porridge"),
        "плов" to listOf("pilaf"),
        "пицц" to listOf("pizza"),
        "бургер" to listOf("burger"),
        "сэндвич" to listOf("sandwich"),
        "бутерброд" to listOf("sandwich"),
        "омлет" to listOf("omelette"),
        "блин" to listOf("pancake"),
        "котлет" to listOf("cutlet"),
        "запеканк" to listOf("casserole"),
        "рагу" to listOf("stew"),
        "карри" to listOf("curry"),
    )

    /**
     * Extra English spellings and synonyms, so English queries hit both
     * "prawn" and "shrimp" style variants.
     */
    private val englishSynonyms: Map<String, List<String>> = mapOf(
        "prawn" to listOf("shrimp"),
        "shrimp" to listOf("prawn"),
        "aubergine" to listOf("eggplant"),
        "eggplant" to listOf("aubergine"),
        "courgette" to listOf("zucchini"),
        "zucchini" to listOf("courgette"),
        "coriander" to listOf("cilantro"),
        "cilantro" to listOf("coriander"),
        "chickpea" to listOf("garbanzo"),
    )

    fun normalize(text: String): String = text
        .lowercase()
        .replace('ё', 'е')
        .map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("")
        .split(' ')
        .filter(String::isNotEmpty)
        .joinToString(" ")

    /**
     * English alternatives for a pantry entry or a free-form query word.
     * Unknown words are returned unchanged so English input keeps working.
     */
    fun englishWords(word: String): Set<String> {
        val normalized = normalize(word)
        if (normalized.isEmpty()) return emptySet()
        return translationsFor(normalized).toSet() + englishSynonyms[normalized].orEmpty()
    }

    /**
     * Recipe haystack tokens: name, category, area, tags and ingredients.
     */
    fun haystackTokens(recipe: Recipe): List<String> = buildList {
        addAll(tokens(recipe.name))
        addAll(tokens(recipe.category.orEmpty()))
        addAll(tokens(recipe.area.orEmpty()))
        recipe.tags.forEach { addAll(tokens(it)) }
        recipe.ingredients.forEach { addAll(tokens(it.name)) }
    }

    /**
     * One entry per query word, each with the word itself plus translations.
     * Every entry must match somewhere, so "куриный суп" needs both.
     */
    fun queryTerms(query: String): List<Set<String>> =
        tokens(query).map { word -> setOf(word) + englishWords(word) }

    fun matches(recipe: Recipe, terms: List<Set<String>>): Boolean {
        if (terms.isEmpty()) return true
        val haystack = haystackTokens(recipe)
        return terms.all { alternatives ->
            alternatives.any { alternative ->
                haystack.any { token -> tokenMatches(alternative, token) }
            }
        }
    }

    /**
     * Translates a free-form query for TheMealDB. Returns null when nothing
     * was translated, so English queries are sent untouched.
     */
    fun englishSearchTerm(query: String): String? {
        val words = tokens(query)
        if (words.isEmpty()) return null
        var translatedAny = false
        val english = words.map { word ->
            val alternatives = englishWords(word)
            if (alternatives.isEmpty()) {
                word
            } else {
                translatedAny = true
                alternatives.first()
            }
        }
        return if (translatedAny) english.joinToString(" ") else null
    }

    /**
     * English name variants for a pantry entry ("куриная грудка" becomes
     * "chicken breast"), used by the ingredient matcher.
     */
    fun englishVariants(name: String): List<String> {
        val words = tokens(name)
        if (words.isEmpty()) return emptyList()
        if (words.all { englishWords(it).isEmpty() }) return emptyList()
        val translated = words.map { word -> englishWords(word).firstOrNull() ?: word }
        return listOf(translated.joinToString(" "))
    }

    private fun tokens(text: String): List<String> =
        normalize(text).split(' ').filter { it.length >= MIN_TOKEN_LENGTH }

    private fun translationsFor(word: String): List<String> {
        var best: String? = null
        var result: List<String> = emptyList()
        translations.forEach { (stem, english) ->
            if (!word.startsWith(stem)) return@forEach
            // Short stems like "сыр" should not match "сырой": exact word only.
            if (stem.length <= 3 && word != stem) return@forEach
            if (best == null || stem.length > best!!.length) {
                best = stem
                result = english
            }
        }
        return result
    }

    private fun tokenMatches(term: String, token: String): Boolean = when {
        term == token -> true
        term.length <= SHORT_TERM -> false
        token.length <= SHORT_TERM -> term.startsWith(token)
        else -> token.startsWith(term) || term.startsWith(token)
    }

    private const val MIN_TOKEN_LENGTH = 2
    private const val SHORT_TERM = 3
}
