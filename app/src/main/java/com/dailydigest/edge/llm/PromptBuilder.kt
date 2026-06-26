package com.dailydigest.edge.llm

import com.dailydigest.edge.data.Config
import com.dailydigest.edge.sources.FeedItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the user prompt fed to the on-device model from the gathered items,
 * grouped by category — a direct port of `pipeline._build_prompt` in the server,
 * trimmed to an edge-friendly character budget.
 */
object PromptBuilder {

    data class Built(val userPrompt: String, val usedItems: Int, val covered: List<String>)

    fun build(config: Config, grouped: Map<String, List<FeedItem>>): Built {
        val catName = config.categories.associate { it.id to it.name }
        val catGuidance = config.categories.associate { it.id to it.guidance }
        val budget = config.maxInputChars

        val lines = StringBuilder()
        val covered = mutableListOf<String>()
        var total = 0
        var used = 0

        for ((catId, items) in grouped) {
            if (items.isEmpty()) continue
            covered += catName[catId] ?: catId
            val header = buildString {
                append("\n=== ").append((catName[catId] ?: catId).uppercase()).append(" ===\n")
                catGuidance[catId]?.takeIf { it.isNotBlank() }?.let { append("(focus: ").append(it).append(")\n") }
            }
            lines.append(header); total += header.length
            for (it in items) {
                val entry = buildString {
                    append("- ").append(it.title).append(" [").append(it.source).append("]")
                    if (it.summary.isNotBlank()) append(": ").append(it.summary)
                    append("\n")
                }
                if (total + entry.length > budget) break
                lines.append(entry); total += entry.length; used++
            }
        }

        val today = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US).format(Date())
        val coverLine = if (covered.isNotEmpty())
            "Cover all ${covered.size} categories (${covered.joinToString(", ")})." else ""
        val targetWords = config.targetMinutes * 150

        val prompt = buildString {
            append("Today is ").append(today).append(".\n")
            append("Language: ").append(config.language).append(".\n")
            append("Tone: ").append(config.tone).append(".\n")
            append("Target spoken length: about ").append(config.targetMinutes)
                .append(" minutes (~").append(targetWords).append(" words).\n\n")
            append("Below is the raw material gathered in the last ")
                .append(config.windowHours).append(" hours, grouped by category. ")
            append("Develop each important story with a sentence or two of context and ")
            append("significance so the narration reaches roughly the target length. ")
            append(coverLine).append("\n\n")
            append("RAW MATERIAL:\n").append(lines)
        }
        return Built(prompt, used, covered)
    }
}
