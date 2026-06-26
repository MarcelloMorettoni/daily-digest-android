package com.dailydigest.edge.llm

import android.content.Context
import com.dailydigest.edge.data.ModelConfig

/**
 * gemma3 flavor: the on-device "local" engine is Gemma 3 via MediaPipe LLM Inference.
 * Same fully-qualified name exists in the gemma4 source set, so shared code in `main`
 * can call [LocalEngineFactory.create] without knowing which engine is compiled in.
 */
object LocalEngineFactory {
    fun create(context: Context, model: ModelConfig): LlmEngine =
        MediaPipeLlmEngine(context, model)
}
