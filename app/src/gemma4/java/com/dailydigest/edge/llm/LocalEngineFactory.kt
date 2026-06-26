package com.dailydigest.edge.llm

import android.content.Context
import com.dailydigest.edge.data.ModelConfig

/**
 * gemma4 flavor: the on-device "local" engine is Gemma 4 via LiteRT-LM.
 * Mirrors the gemma3 source set's [LocalEngineFactory] so `main` code is flavor-agnostic.
 */
object LocalEngineFactory {
    fun create(context: Context, model: ModelConfig): LlmEngine =
        LiteRtLmEngine(context, model)
}
