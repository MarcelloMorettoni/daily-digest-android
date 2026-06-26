package com.dailydigest.edge.llm

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Gemini Nano on-device via AICore. This is a stub by default so the project builds
 * everywhere; the real implementation needs the (gated) AICore SDK and a supported
 * device (Pixel 8/8 Pro+, Galaxy S24+, etc. with AICore installed).
 *
 * To enable it:
 *  1. Uncomment `implementation(libs.google.aicore)` in app/build.gradle.kts.
 *  2. Replace the body below with the implementation in the comment block.
 *
 * --- Real implementation (AICore) ---------------------------------------------
 *  import com.google.ai.edge.aicore.GenerativeModel
 *  import com.google.ai.edge.aicore.generationConfig
 *
 *  private var modelImpl: GenerativeModel? = null
 *
 *  override suspend fun load() {
 *      val config = generationConfig {
 *          context = appContext
 *          temperature = 0.4f
 *          topK = 16
 *          maxOutputTokens = 1024
 *      }
 *      modelImpl = GenerativeModel(generationConfig = config)
 *      modelImpl!!.prepareInferenceEngine()   // downloads/loads Nano via AICore
 *  }
 *
 *  override fun generate(systemPrompt, userPrompt, temperature): Flow<String> =
 *      modelImpl!!.generateContentStream("$systemPrompt\n\n$userPrompt")
 *          .map { it.text ?: "" }
 * ------------------------------------------------------------------------------
 */
class GeminiNanoEngine : LlmEngine {

    override val label: String get() = "Gemini Nano · AICore"
    override val isReady: Boolean get() = false

    override suspend fun load() {
        throw LlmNotReadyException(
            "Gemini Nano (AICore) is not enabled in this build. Enable the aicore " +
                "dependency and implementation (see GeminiNanoEngine), then run on a " +
                "supported device. Until then, use the Google AI Edge (Gemma) engine.",
        )
    }

    override fun generate(systemPrompt: String, userPrompt: String, temperature: Float): Flow<String> =
        flow { throw LlmNotReadyException("Gemini Nano engine is not enabled in this build.") }

    override fun close() = Unit
}
