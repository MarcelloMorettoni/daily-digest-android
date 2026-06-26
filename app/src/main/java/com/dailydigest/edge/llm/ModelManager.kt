package com.dailydigest.edge.llm

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads (and locates) the on-device model bundle. Models live under
 * `filesDir/models/`. Gemma models on Hugging Face are gated, so a download may
 * require an access token — passed as a Bearer header. Users can also sideload a
 * file via `adb push` and point [importLocal] at it.
 */
class ModelManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    val modelsDir: File get() = File(context.filesDir, "models").apply { mkdirs() }

    sealed interface Progress {
        data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : Progress
        data class Done(val path: String) : Progress
        data class Failed(val message: String) : Progress
    }

    fun localFileFor(url: String): File = File(modelsDir, fileNameOf(url))

    fun isDownloaded(url: String): Boolean = localFileFor(url).let { it.exists() && it.length() > 0 }

    /** Stream a download with progress. [hfToken] is optional (for gated repos). */
    fun download(url: String, hfToken: String? = null): Flow<Progress> = flow {
        val target = localFileFor(url)
        val tmp = File(target.absolutePath + ".part")
        try {
            val reqBuilder = Request.Builder().url(url)
            if (!hfToken.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $hfToken")
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        401 -> "needs a Hugging Face token — paste one in Settings."
                        403 -> "token OK but access denied — open the model page on huggingface.co and click \"Acknowledge license\" to accept its terms, then retry."
                        404 -> "file not found — check the model URL."
                        else -> "download failed."
                    }
                    emit(Progress.Failed("HTTP ${resp.code} — $hint"))
                    return@flow
                }
                val body = resp.body ?: run { emit(Progress.Failed("Empty response body")); return@flow }
                val total = body.contentLength()
                body.byteStream().use { input ->
                    tmp.outputStream().use { output ->
                        val buf = ByteArray(1 shl 16)
                        var read: Int
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            // Throttle progress emissions to keep the UI smooth.
                            if (downloaded - lastEmit > 1_000_000) {
                                emit(Progress.Downloading(downloaded, total))
                                lastEmit = downloaded
                            }
                        }
                    }
                }
            }
            if (tmp.renameTo(target)) emit(Progress.Done(target.absolutePath))
            else emit(Progress.Failed("Could not finalise download"))
        } catch (e: Exception) {
            tmp.delete()
            emit(Progress.Failed(e.message ?: "Download failed"))
        }
    }.flowOn(Dispatchers.IO)

    /** Copy a user-picked file (content Uri) into the models dir; returns its path. */
    fun importLocal(uri: android.net.Uri, displayName: String): String {
        val target = File(modelsDir, displayName)
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Cannot open picked file" }
            target.outputStream().use { input.copyTo(it) }
        }
        return target.absolutePath
    }

    private fun fileNameOf(url: String): String =
        url.substringAfterLast('/').substringBefore('?').ifBlank { "model.task" }
}
