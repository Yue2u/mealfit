package com.mealfit.data.ai

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mealfit.R
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.DeviceSpecs
import com.mealfit.domain.ai.ModelCatalog
import com.mealfit.domain.ai.ModelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the selected model and its download state. The actual download runs in
 * [ModelDownloadWorker], so it survives the app going to the background and can
 * wait for Wi-Fi. Only one model is kept at a time.
 */
class ModelManager(
    context: Context,
    private val workManager: WorkManager,
) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val device: DeviceSpecs = readDeviceSpecs()
    val models: List<ChefModel> = ModelCatalog.all
    val recommended: ChefModel = ModelCatalog.recommended(device)

    private val _selected = MutableStateFlow(resolveSelected())
    val selected: StateFlow<ChefModel> = _selected.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, true))
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _status = MutableStateFlow(statusFor(_selected.value))
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    init {
        ModelStorage.deleteUnknown(appContext)
        ModelStorage.dir(appContext).listFiles()
            ?.filter { it.name == ModelStorage.LEGACY_FILE_NAME }
            ?.forEach { it.delete() }

        scope.launch {
            workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME).collect { infos ->
                syncWorkStatus(infos)
            }
        }
    }

    fun modelPath(): String? = ModelStorage.file(appContext, _selected.value)
        .takeIf { it.isFile && it.length() >= ModelStorage.MIN_BYTES }
        ?.absolutePath

    fun fitsStorage(model: ChefModel): Boolean {
        val reclaimable = ModelStorage.reclaimableBytes(appContext, model)
        return ModelStorage.freeBytes(appContext) + reclaimable >=
            model.sizeBytes + ChefModel.STORAGE_HEADROOM_BYTES
    }

    /** User override. Persists the choice and reflects it in [status]. */
    fun select(model: ChefModel) {
        if (model.id == _selected.value.id) return
        workManager.cancelUniqueWork(WORK_NAME)
        ModelStorage.deletePartials(appContext)
        prefs.edit().putString(KEY_SELECTED, model.id).apply()
        _selected.value = model
        _status.value = statusFor(model)
    }

    fun setWifiOnly(enabled: Boolean) {
        if (_wifiOnly.value == enabled) return
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _wifiOnly.value = enabled
        // Re-enqueue a queued download with the new network constraint.
        if (_status.value is ModelStatus.Waiting && !ModelStorage.isReady(appContext, _selected.value)) {
            download()
        }
    }

    fun refresh() {
        _status.value = statusFor(_selected.value)
    }

    fun download() {
        val model = _selected.value
        if (!model.fitsRam(device.totalRamBytes)) {
            _status.value = ModelStatus.Failed(appContext.getString(R.string.model_error_ram))
            return
        }
        ModelStorage.deleteUnknown(appContext)
        if (!fitsStorage(model)) {
            _status.value = ModelStatus.Failed(appContext.getString(R.string.model_error_storage))
            return
        }
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(
                        if (_wifiOnly.value) NetworkType.UNMETERED else NetworkType.CONNECTED,
                    )
                    .build(),
            )
            .setInputData(workDataOf(ModelDownloadWorker.KEY_MODEL_ID to model.id))
            .addTag(TAG_DOWNLOAD)
            .addTag(ModelDownloadWorker.requestTag(model.id))
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        _status.value = ModelStatus.Waiting(needsWifi = _wifiOnly.value)
    }

    fun delete() {
        workManager.cancelUniqueWork(WORK_NAME)
        ModelStorage.deletePartials(appContext)
        ModelStorage.file(appContext, _selected.value).delete()
        _status.value = ModelStatus.Missing
    }

    private fun syncWorkStatus(infos: List<WorkInfo>) {
        val model = _selected.value
        val info = infos.lastOrNull {
            ModelDownloadWorker.requestTag(model.id) in it.tags
        } ?: run {
            if (_status.value !is ModelStatus.Downloading) {
                _status.value = statusFor(model)
            }
            return
        }
        _status.value = when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED ->
                ModelStatus.Waiting(needsWifi = _wifiOnly.value)

            WorkInfo.State.RUNNING -> {
                val downloaded = info.progress.getLong(ModelDownloadWorker.KEY_DOWNLOADED, 0)
                val total = info.progress.getLong(ModelDownloadWorker.KEY_TOTAL, model.sizeBytes)
                ModelStatus.Downloading(downloaded, total)
            }

            WorkInfo.State.SUCCEEDED -> statusFor(model)

            WorkInfo.State.FAILED ->
                ModelStatus.Failed(info.outputData.getString(ModelDownloadWorker.KEY_ERROR))

            WorkInfo.State.CANCELLED -> statusFor(model)

            else -> _status.value
        }
    }

    private fun resolveSelected(): ChefModel {
        val saved = prefs.getString(KEY_SELECTED, null)?.let(ModelCatalog::byId)
        if (saved != null && saved.fitsRam(device.totalRamBytes)) return saved
        // A downloaded model beats the spec-based recommendation: the user may
        // have picked a smaller one on purpose, or the free space may have
        // changed since the download. Never auto-select a model this device
        // cannot run.
        return models.firstOrNull { it.fitsRam(device.totalRamBytes) && ModelStorage.isReady(appContext, it) }
            ?: recommended
    }

    private fun statusFor(model: ChefModel): ModelStatus =
        if (ModelStorage.isReady(appContext, model)) {
            ModelStatus.Ready(ModelStorage.file(appContext, model).length())
        } else {
            ModelStatus.Missing
        }

    private fun readDeviceSpecs(): DeviceSpecs {
        val memory = ActivityManager.MemoryInfo()
        runCatching {
            appContext.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
        }
        return DeviceSpecs(
            totalRamBytes = memory.totalMem,
            freeStorageBytes = ModelStorage.freeBytes(appContext),
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
        )
    }

    private companion object {
        const val PREFS_NAME = "mealfit_models"
        const val KEY_SELECTED = "selected_model"
        const val KEY_WIFI_ONLY = "wifi_only"
        const val WORK_NAME = "model_download"
        const val TAG_DOWNLOAD = "model_download"
    }
}
