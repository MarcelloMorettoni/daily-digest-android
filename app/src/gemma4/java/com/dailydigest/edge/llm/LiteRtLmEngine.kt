package com.dailydigest.edge.llm

import android.content.Context
import com.dailydigest.edge.data.ModelConfig
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device inference with a Gemma 4 `.litertlm` bundle via LiteRT-LM — Google's
 * successor to the (now maintenance-mode) MediaPipe LLM Inference API. Fully offline.
 *
 * Model weights are downloaded/sideloaded (see [ModelManager]); the absolute path is
 * in [ModelConfig.modelPath]. API surface verified against litertlm-android 0.13.1.
 */
class LiteRtLmEngine(
    private val appContext: Context,
    private val model: ModelConfig,
) : LlmEngine {

    private var engine: Engine? = null
    private var activeBackend: String = "?"

    override val label: String get() = "LiteRT-LM · ${model.modelName} ($activeBackend)"
    override val isReady: Boolean get() = engine != null

    override suspend fun load() = withContext(Dispatchers.IO) {
        val path = model.modelPath
        check(path.isNotBlank() && File(path).exists()) {
            "Model file not found. Download or import a .litertlm model in Settings."
        }
        // Try GPU first (fast), then fall back to CPU. The generic .litertlm bundle
        // can fail to compile on a given device's GPU; CPU (XNNPACK) is the universal
        // baseline. For best speed, point Settings at a device-specific .litertlm.
        val attempts = listOf<Pair<String, Backend>>(
            "GPU" to Backend.GPU(),
            "CPU" to Backend.CPU(),
        )
        var lastError: Exception? = null
        for ((name, backend) in attempts) {
            var candidate: Engine? = null
            try {
                candidate = Engine(
                    EngineConfig(
                        modelPath = path,
                        backend = backend,
                        maxNumTokens = model.maxTokens,
                        cacheDir = appContext.cacheDir.path,
                    ),
                )
                candidate.initialize()
                engine = candidate
                activeBackend = name
                return@withContext
            } catch (ex: Exception) {
                lastError = ex
                runCatching { candidate?.close() }
            }
        }
        throw LlmNotReadyException(
            "LiteRT-LM could not initialise the model on GPU or CPU. " +
                "Your device may need a device-specific .litertlm variant. " +
                "Details: ${lastError?.message}",
        )
    }

    override fun generate(
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
    ): Flow<String> = flow {
        val e = engine ?: throw LlmNotReadyException("Model is not loaded yet.")
        val conversation = e.createConversation(
            ConversationConfig(
                samplerConfig = SamplerConfig(
                    topK = model.topK,
                    topP = model.topP.toDouble(),
                    temperature = temperature.toDouble(),
                ),
            ),
        )
        // Conversation applies Gemma's chat template internally; we pass the system
        // prompt prepended to the user turn as plain text. The Flow emits incremental
        // Message chunks — pull the text Content out of each.
        emitAll(
            conversation.sendMessageAsync("$systemPrompt\n\n$userPrompt").map { message ->
                message.contents.contents
                    .filterIsInstance<Content.Text>()
                    .joinToString("") { it.text }
            },
        )
    }.flowOn(Dispatchers.IO)

    override fun close() {
        runCatching { engine?.close() }
        engine = null
    }
}
