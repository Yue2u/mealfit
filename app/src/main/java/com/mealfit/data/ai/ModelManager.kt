package com.mealfit.data.ai

import android.content.Context
import com.mealfit.domain.ai.ModelSpec
import com.mealfit.domain.ai.ModelStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Owns the on-device model file: download with progress, size check, delete.
 * The weights never enter the APK; the user starts the download explicitly.
 */
class ModelManager(
    context: Context,
    private val client: OkHttpClient,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {

    private val modelDir = File(context.applicationContext.filesDir, "models")
    private val modelFile = File(modelDir, ModelSpec.FILE_NAME)
    private val partFile = File(modelDir, "${ModelSpec.FILE_NAME}.part")

    init {
        // Free the space used by the MediaPipe Qwen2.5 model we replaced.
        File(modelDir, ModelSpec.LEGACY_FILE_NAME).delete()
    }

    private val _status = MutableStateFlow(initialStatus())
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    private var job: Job? = null

    fun modelPath(): String? =
        modelFile.takeIf { it.isFile && it.length() >= ModelSpec.MIN_BYTES }?.absolutePath

    fun refresh() {
        if (job?.isActive == true) return
        _status.value = initialStatus()
    }

    fun download() {
        if (job?.isActive == true) return
        job = scope.launch {
            _status.value = ModelStatus.Downloading(0, ModelSpec.SIZE_BYTES)
            try {
                modelDir.mkdirs()
                partFile.delete()
                val request = Request.Builder().url(ModelSpec.URL).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty response")
                    val total = body.contentLength().takeIf { it > 0 } ?: ModelSpec.SIZE_BYTES
                    var downloaded = 0L
                    body.byteStream().use { input ->
                        partFile.outputStream().use { output ->
                            val buffer = ByteArray(BUFFER_BYTES)
                            while (isActive) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                _status.value = ModelStatus.Downloading(downloaded, total)
                            }
                        }
                    }
                }
                if (!isActive) return@launch
                if (partFile.length() < ModelSpec.MIN_BYTES) {
                    throw IOException("Downloaded file is incomplete")
                }
                if (modelFile.exists() && !modelFile.delete()) {
                    throw IOException("Cannot replace the existing model")
                }
                if (!partFile.renameTo(modelFile)) {
                    throw IOException("Cannot move the model into place")
                }
                _status.value = ModelStatus.Ready(modelFile.length())
            } catch (cancelled: CancellationException) {
                partFile.delete()
                throw cancelled
            } catch (error: Throwable) {
                partFile.delete()
                _status.value = ModelStatus.Failed(error.message)
            }
        }
    }

    fun delete() {
        job?.cancel()
        job = null
        partFile.delete()
        modelFile.delete()
        _status.value = ModelStatus.Missing
    }

    private fun initialStatus(): ModelStatus {
        val size = modelFile.length()
        return if (modelFile.isFile && size >= ModelSpec.MIN_BYTES) {
            ModelStatus.Ready(size)
        } else {
            ModelStatus.Missing
        }
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
