package com.mealfit.data.ai

import com.mealfit.domain.search.IntentJsonParser
import com.mealfit.domain.search.MealFilters

/**
 * Optional model-based parser on top of the deterministic router. The small
 * local router model turns a sentence into MealFilters JSON; any failure keeps
 * the heuristic result, so search never depends on the model.
 */
class AiIntentParser(
    private val engine: LocalChefEngine,
    private val modelManager: AuxModelManager,
    private val parser: IntentJsonParser = IntentJsonParser(),
) {

    suspend fun parse(query: String, fallback: MealFilters): MealFilters? {
        val text = query.trim()
        if (text.isEmpty()) return null
        val path = modelManager.modelPath() ?: return null
        if (!engine.ensureLoaded(path)) return null
        val raw = runCatching {
            engine.generate(
                systemPrompt = SYSTEM,
                userPrompt = text,
            ) {}
        }.getOrNull() ?: return null
        return parser.parse(raw, fallback)
    }

    private companion object {
        val SYSTEM = """
            You convert a food search into one compact JSON object.
            Return JSON only, no explanation, no markdown fences.
            Schema:
            {"query": string, "cuisine": string|null,
             "diet": "Any"|"Vegetarian"|"Vegan",
             "maxCost": number|null, "maxMinutes": integer|null,
             "maxKcal": integer|null, "minProtein": number|null}
            Use null when the user did not mention a value.
            Keep the dish words in "query"; remove filter words.
            cuisine must be one of: ${IntentJsonParser.SUPPORTED_CUISINES.joinToString()} or null.
            Example: "cheap vegan thai curry under 10 dollars in 30 minutes"
            -> {"query":"curry","cuisine":"Thai","diet":"Vegan","maxCost":10,
                "maxMinutes":30,"maxKcal":null,"minProtein":null}
        """.trimIndent()
    }
}
