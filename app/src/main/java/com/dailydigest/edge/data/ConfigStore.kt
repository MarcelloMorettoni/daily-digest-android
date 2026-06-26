package com.dailydigest.edge.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Loads/saves [Config] as a single JSON file in the app's private storage —
 * the on-device analogue of the server's `config.json`. Exposed as a [StateFlow]
 * so Compose recomposes when settings change.
 */
class ConfigStore(context: Context) {

    private val file = File(context.filesDir, "config.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _config = MutableStateFlow(load())
    val config: StateFlow<Config> = _config.asStateFlow()

    private fun load(): Config = try {
        if (file.exists()) json.decodeFromString(Config.serializer(), file.readText())
        else Config()
    } catch (e: Exception) {
        // Corrupt or schema-drifted config: fall back to defaults rather than crash.
        Config()
    }

    suspend fun update(transform: (Config) -> Config) {
        val next = transform(_config.value)
        _config.value = next
        withContext(Dispatchers.IO) {
            runCatching { file.writeText(json.encodeToString(Config.serializer(), next)) }
        }
    }
}
