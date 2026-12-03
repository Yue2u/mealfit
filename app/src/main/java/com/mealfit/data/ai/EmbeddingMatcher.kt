package com.mealfit.data.ai

import android.content.Context
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * Optional semantic bridge for ingredients: "capsicum" is close to "bell
 * pepper", "aubergine" to "eggplant", even when the token matcher misses it.
 *
 * EmbeddingGemma is loaded only when the user downloaded it. Results are cached
 * per pantry set, so typing in the search field does not re-run the model.
 */
class EmbeddingMatcher(
    context: Context,
    private val modelManager: AuxModelManager,
) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val vectorCache = mutableMapOf<String, FloatArray>()
    private val aliasCache = mutableMapOf<Set<String>, Set<String>>()

    private var embedder: TextEmbedder? = null
    private var loadedPath: String? = null

    fun isAvailable(): Boolean = modelManager.modelPath() != null

    suspend fun aliases(
        pantryNames: List<String>,
        canonicalNames: List<String>,
    ): Set<String> = withContext(Dispatchers.Default) {
        val key = pantryNames.toSet()
        if (key.isEmpty()) return@withContext emptySet()
        aliasCache[key]?.let { return@withContext it }
        val path = modelManager.modelPath() ?: return@withContext emptySet()
        mutex.withLock {
            aliasCache[key]?.let { return@withLock it }
            val running = ensureLoaded(path) ?: return@withLock emptySet()
            val canonical = canonicalNames.mapNotNull { name ->
                embed(running, name, TextEmbedder.TextRole.DOCUMENT)?.let { name to it }
            }
            val result = buildSet {
                pantryNames.forEach { pantry ->
                    val vector = embed(running, pantry, TextEmbedder.TextRole.QUERY) ?: return@forEach
                    val scored = canonical.asSequence()
                        .map { (name, candidate) -> name to cosine(vector, candidate) }
                        .sortedByDescending { it.second }
                        .toList()
                    val best = scored.firstOrNull() ?: return@forEach
                    val runnerUp = scored.getOrNull(1)?.second ?: 0f
                    val confident = best.second >= MIN_SCORE && best.second - runnerUp >= MIN_MARGIN
                    android.util.Log.d(
                        "EmbeddingMatcher",
                        "$pantry -> ${if (confident) best.first else "none"} " +
                            "(${best.first}=${best.second}, next=${scored.getOrNull(1)?.first}=$runnerUp)",
                    )
                    if (confident) add(best.first)
                }
            }
            aliasCache[key] = result
            result
        }
    }

    private fun ensureLoaded(path: String): TextEmbedder? {
        if (embedder != null && loadedPath == path) return embedder
        runCatching { embedder?.close() }
        embedder = null
        loadedPath = null
        vectorCache.clear()
        return runCatching {
            TextEmbedder.createFromFile(appContext, java.io.File(path)).also {
                embedder = it
                loadedPath = path
            }
        }.onFailure { error ->
            android.util.Log.e("EmbeddingMatcher", "load failed", error)
        }.getOrNull()
    }

    private fun embed(
        embedder: TextEmbedder,
        text: String,
        role: TextEmbedder.TextRole,
    ): FloatArray? {
        val key = "${role.name}:$text"
        vectorCache[key]?.let { return it }
        return runCatching {
            val context = TextEmbedder.TextFormatContext.builder()
                .setTaskType(
                    if (role == TextEmbedder.TextRole.QUERY) {
                        TextEmbedder.EmbeddingType.RETRIEVAL_QUERY
                    } else {
                        TextEmbedder.EmbeddingType.RETRIEVAL_DOCUMENT
                    },
                )
                .setRole(role)
                .build()
            val embedding = embedder.embed(text, context)
                .embeddingResult()
                .embeddings()
                .firstOrNull()
                ?.floatEmbedding()
                ?: return null
            vectorCache[key] = embedding
            embedding
        }.getOrNull()
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (index in a.indices) {
            dot += a[index] * b[index]
            normA += a[index] * a[index]
            normB += b[index] * b[index]
        }
        val denominator = sqrt(normA) * sqrt(normB)
        return if (denominator == 0f) 0f else dot / denominator
    }

    private companion object {
        /**
         * Retrieval-style embeddings are lower in absolute cosine than generic
         * similarity, so the bar is lower here; the margin over the runner-up
         * is what keeps loose neighbours like "cabbage" out.
         */
        const val MIN_SCORE = 0.5f
        const val MIN_MARGIN = 0.03f
    }
}
