package com.dailydigest.edge.llm

import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over an on-device LLM. Two implementations:
 *  - [MediaPipeLlmEngine] — Gemma via Google AI Edge / MediaPipe LLM Inference.
 *  - [GeminiNanoEngine]   — Gemini Nano via AICore (gated devices).
 *
 * Both stream the response token-by-token so the UI can show generation live.
 */
interface LlmEngine {

    /** Human-readable engine + model label for the UI. */
    val label: String

    /** True once weights are loaded and the engine can generate. */
    val isReady: Boolean

    /** Load weights / open a session. Throws with a user-facing message on failure. */
    suspend fun load()

    /**
     * Generate a response, emitting incremental text chunks. The flow completes when
     * generation finishes. [systemPrompt] and [userPrompt] are combined per the model's
     * chat template inside the implementation.
     */
    fun generate(systemPrompt: String, userPrompt: String, temperature: Float): Flow<String>

    /** Release native resources. */
    fun close()
}

class LlmNotReadyException(message: String) : Exception(message)
