package com.dailydigest.edge.pipeline

import com.dailydigest.edge.data.Config
import com.dailydigest.edge.llm.LlmEngine
import com.dailydigest.edge.llm.PromptBuilder
import com.dailydigest.edge.sources.FeedItem
import com.dailydigest.edge.sources.RssFetcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Result of a successful run — mirrors the server's digest record. */
data class DigestResult(
    val title: String,
    val script: String,
    val itemCount: Int,
    val covered: List<String>,
    val log: List<String>,
)

/** Streamed events from a run, for live UI feedback. */
sealed interface DigestEvent {
    data class Log(val line: String) : DigestEvent
    data class Token(val text: String) : DigestEvent
    data class Completed(val result: DigestResult) : DigestEvent
    data class Failed(val message: String, val log: List<String>) : DigestEvent
}

/**
 * gather → synthesise (on-device LLM) → parse. Narration happens separately in the
 * UI via [com.dailydigest.edge.tts.Narrator]. Direct port of the server `pipeline`.
 */
class DigestPipeline(private val fetcher: RssFetcher = RssFetcher()) {

    fun run(config: Config, engine: LlmEngine): Flow<DigestEvent> = callbackFlow {
        val log = mutableListOf<String>()
        fun log(line: String) { log += line; trySend(DigestEvent.Log(line)) }

        try {
            // 1. Gather, grouped by category (only enabled categories/sources).
            log("Gathering sources (window ${config.windowHours}h)…")
            val enabledCats = config.categories.filter { it.enabled }.map { it.id }.toSet()
            val grouped = linkedMapOf<String, MutableList<FeedItem>>()
            config.categories.filter { it.enabled }.forEach { grouped[it.id] = mutableListOf() }

            for (src in config.rssSources) {
                if (!src.enabled || src.category !in enabledCats) continue
                try {
                    val items = fetcher.fetch(src, config.windowHours, config.maxItemsPerSource)
                    grouped.getOrPut(src.category) { mutableListOf() }.addAll(items)
                    log("RSS · ${src.name}: ${items.size} items")
                } catch (e: Exception) {
                    log("RSS · ${src.name}: ERROR ${e.message}")
                }
            }

            val totalItems = grouped.values.sumOf { it.size }
            log("Collected $totalItems items across ${grouped.size} categories.")
            if (totalItems == 0) {
                trySend(DigestEvent.Failed("No items gathered. Check connectivity and feeds.", log))
                close(); return@callbackFlow
            }

            // 2. Build the edge-sized prompt.
            val built = PromptBuilder.build(config, grouped)
            log("Prompt built with ${built.usedItems} items (${built.userPrompt.length} chars).")

            // 3. Load the model if needed and stream the briefing.
            if (!engine.isReady) {
                log("Loading model: ${engine.label}…")
                engine.load()
            }
            log("Generating with ${engine.label}…")
            val buffer = StringBuilder()
            engine.generate(config.systemPrompt, built.userPrompt, config.temperature)
                .collect { chunk ->
                    buffer.append(chunk)
                    trySend(DigestEvent.Token(chunk))
                }

            // 4. Parse title + narration out of the raw text.
            val raw = buffer.toString().trim()
            if (raw.isBlank()) {
                trySend(DigestEvent.Failed("Model returned an empty response.", log))
                close(); return@callbackFlow
            }
            val (title, script) = splitTitle(raw)
            log("Digest generated: '$title' (${script.length} chars).")

            trySend(
                DigestEvent.Completed(
                    DigestResult(
                        title = title,
                        script = script,
                        itemCount = built.usedItems,
                        covered = built.covered,
                        log = log.toList(),
                    ),
                ),
            )
            close()
        } catch (e: Exception) {
            log("FAILED: ${e.message}")
            trySend(DigestEvent.Failed(e.message ?: "Unknown error", log))
            close()
        }

        awaitClose { }
    }

    /** Pull a leading "TITLE: …" line off the response; fall back to the first line. */
    private fun splitTitle(raw: String): Pair<String, String> {
        val lines = raw.lines()
        val first = lines.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        return if (first.uppercase().startsWith("TITLE:")) {
            val title = first.substringAfter(':').trim().ifBlank { "Daily Digest" }
            val body = raw.substringAfter(first).trim()
            title to body.ifBlank { raw }
        } else {
            val title = first.take(80).ifBlank { "Daily Digest" }
            title to raw
        }
    }
}
