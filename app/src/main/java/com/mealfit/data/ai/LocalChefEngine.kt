package com.mealfit.data.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.mealfit.domain.ai.ChefEngineState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Single-owner LiteRT-LM wrapper. Initialization and generation run on one
 * background thread, never on the main thread. The engine is application-
 * scoped and unloaded when the chat screen goes away.
 */
class LocalChefEngine(context: Context) {

    private val appContext = context.applicationContext
    private val dispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "mealfit-chef")
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    @Volatile
    private var engine: Engine? = null

    @Volatile
    private var conversation: Conversation? = null

    private var loadedPath: String? = null

    private val _state = MutableStateFlow(ChefEngineState())
    val state: StateFlow<ChefEngineState> = _state.asStateFlow()

    suspend fun ensureLoaded(path: String): Boolean = withContext(dispatcher) {
        if (engine != null && loadedPath == path) return@withContext true
        releaseInternal()
        _state.value = ChefEngineState(loading = true)
        try {
            val config = EngineConfig(
                modelPath = path,
                backend = Backend.CPU(),
                cacheDir = appContext.cacheDir.path,
            )
            engine = Engine(config).also { it.initialize() }
            loadedPath = path
            _state.value = ChefEngineState(loaded = true)
            true
        } catch (error: Throwable) {
            releaseInternal()
            _state.value = ChefEngineState(
                error = error.message ?: "Could not load the local model",
            )
            false
        }
    }

    suspend fun generate(
        systemPrompt: String,
        userPrompt: String,
        onPartial: (String) -> Unit,
    ): String = withContext(dispatcher) {
        val engine = engine ?: throw IllegalStateException("The local chef model is not loaded")
        _state.value = _state.value.copy(busy = true, reply = "", error = null)
        try {
            conversation?.close()
            val conversation = engine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(systemPrompt),
                    maxOutputToken = MAX_OUTPUT_TOKENS,
                    samplerConfig = SamplerConfig(
                        topK = 20,
                        topP = 0.9,
                        temperature = 0.4,
                        seed = 0,
                    ),
                    thinkingConfig = ThinkingConfig(enableThinking = false),
                ),
            )
            this@LocalChefEngine.conversation = conversation

            val answer = StringBuilder()
            conversation.sendMessageAsync(userPrompt).collect { message ->
                val chunk = message.toString()
                if (chunk.isNotEmpty()) {
                    answer.append(chunk)
                    _state.value = _state.value.copy(reply = answer.toString(), busy = true)
                    onPartial(answer.toString())
                }
            }
            _state.value = _state.value.copy(reply = answer.toString(), busy = false)
            answer.toString()
        } catch (error: Throwable) {
            _state.value = _state.value.copy(busy = false, error = error.message)
            throw error
        }
    }

    /**
     * Closes the conversation and the engine off the main thread. Safe to call
     * when nothing is loaded.
     */
    fun unload() {
        scope.launch { releaseInternal() }
    }

    private fun releaseInternal() {
        runCatching { conversation?.close() }
        conversation = null
        runCatching { engine?.close() }
        engine = null
        loadedPath = null
        _state.value = ChefEngineState()
    }

    private companion object {
        const val MAX_OUTPUT_TOKENS = 512
    }
}
