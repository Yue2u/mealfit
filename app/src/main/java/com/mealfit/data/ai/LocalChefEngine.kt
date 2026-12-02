package com.mealfit.data.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.mealfit.domain.ai.ChefEngineState
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Single-owner wrapper around MediaPipe LLM Inference. Initialization and
 * generation run on one background thread, never on the main thread.
 */
class LocalChefEngine(context: Context) {

    private val appContext = context.applicationContext
    private val dispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "mealfit-chef")
    }.asCoroutineDispatcher()

    @Volatile
    private var inference: LlmInference? = null

    private var loadedPath: String? = null

    private val _state = MutableStateFlow(ChefEngineState())
    val state: StateFlow<ChefEngineState> = _state.asStateFlow()

    suspend fun ensureLoaded(path: String): Boolean = withContext(dispatcher) {
        if (inference != null && loadedPath == path) return@withContext true
        closeInternal()
        _state.value = ChefEngineState(loading = true)
        try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(path)
                .setMaxTokens(MAX_TOKENS)
                .setMaxTopK(40)
                .setPreferredBackend(LlmInference.Backend.CPU)
                .build()
            inference = LlmInference.createFromOptions(appContext, options)
            loadedPath = path
            _state.value = ChefEngineState(loaded = true)
            true
        } catch (error: Throwable) {
            closeInternal()
            _state.value = ChefEngineState(
                error = error.message ?: "Could not load the local model",
            )
            false
        }
    }

    suspend fun generate(prompt: String, onPartial: (String) -> Unit): String =
        withContext(dispatcher) {
            val engine = inference
                ?: throw IllegalStateException("The local chef model is not loaded")
            _state.value = _state.value.copy(busy = true, reply = "", error = null)
            try {
                // MediaPipe's async path needs a Looper-bound caller and hangs on
                // a plain worker thread here; the blocking call is reliable.
                val text = engine.generateResponse(prompt)
                _state.value = _state.value.copy(reply = text, busy = false)
                onPartial(text)
                text
            } catch (error: Throwable) {
                _state.value = _state.value.copy(busy = false, error = error.message)
                throw error
            }
        }

    private fun closeInternal() {
        runCatching { inference?.close() }
        inference = null
        loadedPath = null
    }

    private companion object {
        const val MAX_TOKENS = 1024
    }
}
