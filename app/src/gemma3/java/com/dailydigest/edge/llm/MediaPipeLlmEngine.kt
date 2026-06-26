package com.dailydigest.edge.llm

import android.content.Context
import com.dailydigest.edge.data.ModelConfig
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInference.LlmInferenceOptions
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession.LlmInferenceSessionOptions
import com.google.mediapipe.tasks.genai.llminference.ProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device inference with a Gemma `.task` bundle via Google AI Edge / MediaPipe
 * LLM Inference. Everything runs locally — no network, no API key.
 *
 * The model file is downloaded or sideloaded (see [com.dailydigest.edge.llm.ModelManager])
 * and its absolute path lives in [ModelConfig.modelPath].
 */
class MediaPipeLlmEngine(
    private val appContext: Context,
    private val model: ModelConfig,
) : LlmEngine {

    private var llm: LlmInference? = null

    override val label: String get() = "Google AI Edge · ${model.modelName}"
    override val isReady: Boolean get() = llm != null

    override suspend fun load() = withContext(Dispatchers.IO) {
        val path = model.modelPath
        check(path.isNotBlank() && File(path).exists()) {
            "Model file not found. Download or import a .task model in Settings."
        }
        val options = LlmInferenceOptions.builder()
            .setModelPath(path)
            .setMaxTokens(model.maxTokens)
            // Upper bound for top-k across sessions; per-run value set below.
            .setMaxTopK(maxOf(model.topK, 64))
            .build()
        llm = LlmInference.createFromOptions(appContext, options)
        Unit
    }

    override fun generate(
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
    ): Flow<String> = callbackFlow {
        val engine = llm ?: throw LlmNotReadyException("Model is not loaded yet.")

        val sessionOptions = LlmInferenceSessionOptions.builder()
            .setTopK(model.topK)
            .setTopP(model.topP)
            .setTemperature(temperature)
            .build()
        val session = LlmInferenceSession.createFromOptions(engine, sessionOptions)
        session.addQueryChunk(formatGemma(systemPrompt, userPrompt))

        // Streams partial results; `done == true` on the final chunk.
        val listener = ProgressListener<String> { partial, done ->
            if (!partial.isNullOrEmpty()) trySend(partial)
            if (done) close()
        }
        session.generateResponseAsync(listener)

        awaitClose { runCatching { session.close() } }
    }

    override fun close() {
        runCatching { llm?.close() }
        llm = null
    }

    /** Gemma instruction-tuned chat template. Gemma has no separate system role, so
     *  we prepend the system prompt to the single user turn. */
    private fun formatGemma(system: String, user: String): String =
        "<start_of_turn>user\n$system\n\n$user<end_of_turn>\n<start_of_turn>model\n"
}
