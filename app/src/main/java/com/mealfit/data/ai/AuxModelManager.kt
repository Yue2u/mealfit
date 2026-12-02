package com.mealfit.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mealfit.R
import com.mealfit.domain.ai.AuxModelSpec
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ModelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Download and status for an auxiliary model (router or embedder). Uses the
 * same WorkManager worker as chef weights, with the artifact passed in input
 * data, so Wi-Fi-only, foreground progress and SHA-256 apply here too.
 */
class AuxModelManager(
    context: Context,
    private val workManager: WorkManager,
    private val spec: AuxModelSpec,
) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val workName = "aux_download_${spec.id}"

    private val _status = MutableStateFlow(statusFor())
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    init {
        scope.launch {
            workManager.getWorkInfosForUniqueWorkFlow(workName).collect { infos ->
                sync(infos)
            }
        }
    }

    fun modelPath(): String? = file()
        .takeIf { it.isFile && it.length() >= MIN_BYTES }
        ?.absolutePath

    fun isReady(): Boolean = modelPath() != null

    fun download() {
        val free = ModelStorage.freeBytes(appContext)
        if (free < spec.sizeBytes + ChefModel.STORAGE_HEADROOM_BYTES) {
            _status.value = ModelStatus.Failed(appContext.getString(R.string.model_error_storage))
            return
        }
        val wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true)
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build(),
            )
            .setInputData(
                workDataOf(
                    ModelDownloadWorker.KEY_MODEL_ID to spec.id,
                    ModelDownloadWorker.KEY_FILE_NAME to spec.fileName,
                    ModelDownloadWorker.KEY_URL to spec.url,
                    ModelDownloadWorker.KEY_SHA256 to spec.sha256,
                    ModelDownloadWorker.KEY_SIZE to spec.sizeBytes,
                    ModelDownloadWorker.KEY_DISPLAY_NAME to spec.displayName,
                    ModelDownloadWorker.KEY_IS_CHEF to false,
                ),
            )
            .addTag(TAG_AUX)
            .addTag(tag())
            .build()
        workManager.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)
        _status.value = ModelStatus.Waiting(needsWifi = wifiOnly)
    }

    fun delete() {
        workManager.cancelUniqueWork(workName)
        part().delete()
        file().delete()
        _status.value = ModelStatus.Missing
    }

    private fun sync(infos: List<WorkInfo>) {
        val info = infos.lastOrNull { tag() in it.tags } ?: run {
            if (_status.value !is ModelStatus.Downloading) _status.value = statusFor()
            return
        }
        _status.value = when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED ->
                ModelStatus.Waiting(prefs.getBoolean(KEY_WIFI_ONLY, true))

            WorkInfo.State.RUNNING -> ModelStatus.Downloading(
                downloaded = info.progress.getLong(ModelDownloadWorker.KEY_DOWNLOADED, 0),
                total = info.progress.getLong(ModelDownloadWorker.KEY_TOTAL, spec.sizeBytes),
            )

            WorkInfo.State.SUCCEEDED -> statusFor()
            WorkInfo.State.FAILED -> ModelStatus.Failed(
                info.outputData.getString(ModelDownloadWorker.KEY_ERROR),
            )
            WorkInfo.State.CANCELLED -> statusFor()
            else -> _status.value
        }
    }

    private fun statusFor(): ModelStatus {
        val file = file()
        return if (file.isFile && file.length() >= MIN_BYTES) {
            ModelStatus.Ready(file.length())
        } else {
            ModelStatus.Missing
        }
    }

    private fun file() = File(ModelStorage.dir(appContext), spec.fileName)

    private fun part() = File(ModelStorage.dir(appContext), "${spec.fileName}.part")

    private fun tag() = "aux:${spec.id}"

    private companion object {
        const val PREFS_NAME = "mealfit_models"
        const val KEY_WIFI_ONLY = "wifi_only"
        const val TAG_AUX = "aux_download"
        const val MIN_BYTES = 1_000_000L
    }
}
