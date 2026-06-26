package com.dailydigest.edge.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dailydigest.edge.AppContainer
import com.dailydigest.edge.DailyDigestApp
import com.dailydigest.edge.data.Config
import com.dailydigest.edge.data.Engine
import com.dailydigest.edge.data.RssSource
import com.dailydigest.edge.llm.GeminiNanoEngine
import com.dailydigest.edge.llm.LlmEngine
import com.dailydigest.edge.llm.LocalEngineFactory
import com.dailydigest.edge.llm.ModelManager
import com.dailydigest.edge.pipeline.DigestEvent
import com.dailydigest.edge.pipeline.DigestResult
import com.dailydigest.edge.data.DigestRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** UI state for the dashboard's run lifecycle. */
data class RunState(
    val running: Boolean = false,
    val log: List<String> = emptyList(),
    val streaming: String = "",
    val result: DigestResult? = null,
    val error: String? = null,
    val startedAt: Long = 0L,
)

/** UI state for downloading/importing the on-device model. */
sealed interface ModelState {
    data object Idle : ModelState
    data class Downloading(val downloaded: Long, val total: Long) : ModelState
    data object Ready : ModelState
    data class Failed(val message: String) : ModelState
}

class DigestViewModel(app: Application) : AndroidViewModel(app) {

    private val container: AppContainer = (app as DailyDigestApp).container

    val config: StateFlow<Config> = container.configStore.config

    val history: StateFlow<List<DigestRecord>> get() = container.digestStore.items

    val isSpeaking: StateFlow<Boolean> get() = container.narrator.isSpeaking

    private val _run = MutableStateFlow(RunState())
    val run: StateFlow<RunState> = _run.asStateFlow()

    private val _modelState = MutableStateFlow<ModelState>(
        if (container.modelManager.isDownloaded(config.value.model.downloadUrl) ||
            config.value.model.modelPath.isNotBlank()
        ) ModelState.Ready else ModelState.Idle,
    )
    val modelState: StateFlow<ModelState> = _modelState.asStateFlow()

    // --- Engine lifecycle ----------------------------------------------------

    private var engine: LlmEngine? = null
    private var engineKey: String? = null

    private fun engineFor(config: Config): LlmEngine {
        val key = "${config.model.engine}:${config.model.modelPath}"
        if (engine == null || engineKey != key) {
            engine?.close()
            engine = when (config.model.engine) {
                Engine.LOCAL -> LocalEngineFactory.create(getApplication<Application>(), config.model)
                Engine.GEMINI_NANO -> GeminiNanoEngine()
            }
            engineKey = key
        }
        return engine!!
    }

    // --- Config --------------------------------------------------------------

    fun updateConfig(transform: (Config) -> Config) {
        viewModelScope.launch { container.configStore.update(transform) }
    }

    // --- Run the digest ------------------------------------------------------

    fun generate() {
        if (_run.value.running) return
        val cfg = config.value
        _run.value = RunState(running = true, startedAt = System.currentTimeMillis())
        viewModelScope.launch {
            container.pipeline.run(cfg, engineFor(cfg)).collect { event ->
                _run.value = when (event) {
                    is DigestEvent.Log -> _run.value.copy(log = _run.value.log + event.line)
                    is DigestEvent.Token -> _run.value.copy(streaming = _run.value.streaming + event.text)
                    is DigestEvent.Completed -> {
                        persist(cfg, event.result, "success")
                        _run.value.copy(running = false, result = event.result)
                    }
                    is DigestEvent.Failed -> {
                        _run.value.copy(running = false, error = event.message, log = event.log)
                    }
                }
            }
        }
    }

    private fun persist(cfg: Config, result: DigestResult, status: String) {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            container.digestStore.add(
                DigestRecord(
                    id = now,
                    createdAt = now,
                    title = result.title,
                    script = result.script,
                    itemCount = result.itemCount,
                    categoriesCovered = result.covered.joinToString(", "),
                    model = engineFor(cfg).label,
                    status = status,
                    durationMs = now - _run.value.startedAt,
                    log = result.log.joinToString("\n"),
                ),
            )
        }
    }

    fun deleteHistory(id: Long) {
        viewModelScope.launch { container.digestStore.delete(id) }
    }

    // --- Narration -----------------------------------------------------------

    fun narrate(text: String) = container.narrator.speak(text, config.value.voice)
    fun stopNarration() = container.narrator.stop()

    // --- Model download / import --------------------------------------------

    fun downloadModel(hfToken: String?) {
        val url = config.value.model.downloadUrl
        viewModelScope.launch {
            container.modelManager.download(url, hfToken).collect { p ->
                when (p) {
                    is ModelManager.Progress.Downloading ->
                        _modelState.value = ModelState.Downloading(p.downloadedBytes, p.totalBytes)
                    is ModelManager.Progress.Done -> {
                        updateConfig { it.copy(model = it.model.copy(modelPath = p.path)) }
                        engine?.close(); engine = null // force reload with new weights
                        _modelState.value = ModelState.Ready
                    }
                    is ModelManager.Progress.Failed ->
                        _modelState.value = ModelState.Failed(p.message)
                }
            }
        }
    }

    fun importModel(uri: Uri, displayName: String) {
        viewModelScope.launch {
            runCatching { container.modelManager.importLocal(uri, displayName) }
                .onSuccess { path ->
                    updateConfig { it.copy(model = it.model.copy(modelPath = path, modelName = displayName)) }
                    engine?.close(); engine = null
                    _modelState.value = ModelState.Ready
                }
                .onFailure { _modelState.value = ModelState.Failed(it.message ?: "Import failed") }
        }
    }

    private val feedTester = com.dailydigest.edge.sources.RssFetcher()

    /** Quick connectivity test for a single feed; returns item count or throws. */
    suspend fun testFeed(source: RssSource): Int =
        feedTester.fetch(source, config.value.windowHours, config.value.maxItemsPerSource).size

    override fun onCleared() {
        super.onCleared()
        engine?.close()
        container.narrator.shutdown()
    }
}
