package com.dailydigest.edge.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * One stored briefing run — the on-device analogue of the server's SQLite history.
 *
 * Persistence is a plain JSON file (see [DigestStore]) rather than Room/SQLite: it
 * keeps the build free of KSP annotation processing, which is incompatible with the
 * LiteRT-LM (Gemma 4) library's bytecode. History is tiny, so JSON is more than enough.
 */
@Serializable
data class DigestRecord(
    val id: Long,
    val createdAt: Long,
    val title: String,
    val script: String,
    val itemCount: Int,
    val categoriesCovered: String,
    val model: String,
    val status: String,
    val durationMs: Long,
    val log: String,
)

/** Loads/saves the briefing history as a JSON list; exposed as a [StateFlow]. */
class DigestStore(context: Context) {

    private val file = File(context.filesDir, "history.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(DigestRecord.serializer())

    private val _items = MutableStateFlow(load())
    /** Newest first. */
    val items: StateFlow<List<DigestRecord>> = _items.asStateFlow()

    private fun load(): List<DigestRecord> = try {
        if (file.exists()) json.decodeFromString(serializer, file.readText()) else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    suspend fun add(record: DigestRecord) {
        val next = listOf(record) + _items.value
        _items.value = next
        persist(next)
    }

    suspend fun delete(id: Long) {
        val next = _items.value.filterNot { it.id == id }
        _items.value = next
        persist(next)
    }

    private suspend fun persist(list: List<DigestRecord>) = withContext(Dispatchers.IO) {
        runCatching { file.writeText(json.encodeToString(serializer, list)) }
        Unit
    }
}
