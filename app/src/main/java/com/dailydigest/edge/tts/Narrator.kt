package com.dailydigest.edge.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.dailydigest.edge.data.VoiceConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * On-device narration via Android's built-in TextToSpeech — the local replacement
 * for the server's Piper step. No audio file is produced; we stream speech directly.
 */
class Narrator(context: Context) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context.applicationContext, this)
    private var initialised = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking

    override fun onInit(status: Int) {
        initialised = status == TextToSpeech.SUCCESS
        if (initialised) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { _isSpeaking.value = true }
                override fun onDone(utteranceId: String?) { _isSpeaking.value = false }
                @Deprecated("legacy") override fun onError(utteranceId: String?) { _isSpeaking.value = false }
            })
        }
    }

    fun speak(text: String, voice: VoiceConfig) {
        if (!initialised || text.isBlank()) return
        runCatching { tts.language = Locale.forLanguageTag(voice.locale) }
        tts.setSpeechRate(voice.speed)
        tts.setPitch(voice.pitch)
        // QUEUE_FLUSH replaces anything currently playing. Long scripts are chunked
        // automatically by the engine.
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "digest")
    }

    fun stop() {
        tts.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        runCatching { tts.shutdown() }
    }
}
