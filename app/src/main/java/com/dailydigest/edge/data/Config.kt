package com.dailydigest.edge.data

import com.dailydigest.edge.BuildConfig
import kotlinx.serialization.Serializable

/**
 * The whole app is driven by this one serializable config object — the on-device
 * equivalent of the original project's `data/config.json`. It is stored as JSON in
 * the app's private files dir (see [ConfigStore]).
 */
@Serializable
data class Config(
    val windowHours: Int = 24,
    val maxItemsPerSource: Int = 6,
    // Edge models have small context windows, so we feed them far less than the
    // server version. ~6k chars comfortably fits a 2k-token budget after templating.
    val maxInputChars: Int = 6000,
    val language: String = "English",
    val tone: String = "concise, neutral, analytical — a professional morning intelligence briefing",
    val targetMinutes: Int = 4,
    val temperature: Float = 0.4f,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val categories: List<Category> = DEFAULT_CATEGORIES,
    val rssSources: List<RssSource> = DEFAULT_RSS_SOURCES,
    val model: ModelConfig = ModelConfig(),
    val voice: VoiceConfig = VoiceConfig(),
)

@Serializable
data class Category(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val guidance: String = "",
)

@Serializable
data class RssSource(
    val id: String,
    val name: String,
    val url: String,
    val category: String,
    val enabled: Boolean = true,
)

/** Which on-device engine to run, and where its weights live. The defaults come from
 *  the active product flavor's BuildConfig (gemma3 → MediaPipe/Gemma 3; gemma4 →
 *  LiteRT-LM/Gemma 4), so each installed app starts pointed at the right model. */
@Serializable
data class ModelConfig(
    val engine: Engine = Engine.LOCAL,
    /** Absolute path to a downloaded/sideloaded model bundle (.task or .litertlm). */
    val modelPath: String = "",
    val modelName: String = BuildConfig.DEFAULT_MODEL_NAME,
    val downloadUrl: String = BuildConfig.DEFAULT_MODEL_URL,
    /** Max tokens the model may keep in context (prompt + response). */
    val maxTokens: Int = 4096,
    val topK: Int = 40,
    val topP: Float = 0.95f,
)

@Serializable
enum class Engine {
    /** The on-device engine compiled into this flavor: Gemma 3 via MediaPipe LLM
     *  Inference (gemma3) or Gemma 4 via LiteRT-LM (gemma4). */
    LOCAL,

    /** Gemini Nano via AICore. Only Pixel 8+/Galaxy S24+ class devices. */
    GEMINI_NANO,
}

/** On-device narration settings (Android TextToSpeech replaces Piper). */
@Serializable
data class VoiceConfig(
    val enabled: Boolean = true,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val locale: String = "en-US",
)

val DEFAULT_SYSTEM_PROMPT =
    """
    You are the editor of a sharp, trustworthy daily intelligence briefing for a busy, well-informed reader. You receive raw headlines and summaries gathered from RSS feeds over the last day, grouped by category. Synthesise them into a single coherent spoken briefing.

    Rules:
    - Be accurate and grounded ONLY in the supplied material. Never invent facts, numbers, or events. If coverage is thin for a category, say so briefly.
    - Prioritise what is genuinely important and new: developments, decisions, shifts in trajectory. Skip fluff, ads, and duplicate stories.
    - Connect related items and add light, neutral analytical context (the 'so what').
    - No hype, no clickbait, no editorialising beyond sober analysis.
    - Write a flowing spoken-word narration meant to be read aloud by a text-to-speech engine: natural sentences, smooth transitions, no markdown, no bullet symbols, no URLs, no code. Open with a short greeting and the date, close with a brief sign-off.

    Output format:
    First line: TITLE: <a short title for today's briefing>
    Then a blank line, then the full narration as plain prose.
    """.trimIndent()
