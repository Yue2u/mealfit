package com.mealfit.data.ai

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.StatFs
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.DeviceSpecs
import com.mealfit.domain.ai.ModelCatalog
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
 * Owns the on-device model files. The user picks a tier (the app recommends one
 * from RAM and free storage), then downloads or deletes it. Only one model is
 * kept at a time so a 16 GB phone does not fill up silently. Weights never
 * enter the APK.
 */
class ModelManager(
    context: Context,
    private val client: OkHttpClient,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {

    private val appContext = context.applicationContext
    private val modelDir = File(appContext.filesDir, "models")
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val device: DeviceSpecs = readDeviceSpecs()
    val models: List<ChefModel> = ModelCatalog.all
    val recommended: ChefModel = ModelCatalog.recommended(device)

    private val _selected = MutableStateFlow(resolveSelected())
    val selected: StateFlow<ChefModel> = _selected.asStateFlow()

    private val _status = MutableStateFlow(statusFor(_selected.value))
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    private var job: Job? = null

    init {
        // Free the space used by models we no longer ship.
        File(modelDir, LEGACY_FILE_NAME).delete()
        deleteUnknownModels()
    }

    fun modelPath(): String? = fileFor(_selected.value)
        .takeIf { it.isFile && it.length() >= MIN_BYTES }
        ?.absolutePath

    fun fitsStorage(model: ChefModel): Boolean {
        val reclaimable = models
            .filter { it.id != model.id }
            .sumOf { fileFor(it).length() }
        return freeStorageBytes() + reclaimable >=
            model.sizeBytes + ChefModel.STORAGE_HEADROOM_BYTES
    }

    /** User override. Persists the choice and reflects it in [status]. */
    fun select(model: ChefModel) {
        if (model.id == _selected.value.id) return
        job?.cancel()
        job = null
        clearPartials()
        prefs.edit().putString(KEY_SELECTED, model.id).apply()
        _selected.value = model
        _status.value = statusFor(model)
    }

    fun refresh() {
        if (job?.isActive == true) return
        _status.value = statusFor(_selected.value)
    }

    fun download() {
        if (job?.isActive == true) return
        deleteUnknownModels()
        val model = _selected.value
        if (!model.fitsRam(device.totalRamBytes)) {
            _status.value = ModelStatus.Failed("Not enough RAM for this model")
            return
        }
        // The old model is removed before the download starts, so account for
        // its bytes when checking whether the new file fits.
        val reclaimable = models
            .filter { it.id != model.id }
            .sumOf { fileFor(it).length() }
        val available = freeStorageBytes()
        val required = model.sizeBytes + ChefModel.STORAGE_HEADROOM_BYTES
        if (available + reclaimable < required) {
            _status.value = ModelStatus.Failed("Not enough free storage")
            return
        }
        // Keep the working model when there is room for both, so a failed
        // download does not leave the user without a chef.
        val canKeepCurrent = available >= required
        val target = fileFor(model)
        val part = partialFor(model)
        job = scope.launch {
            _status.value = ModelStatus.Downloading(0, model.sizeBytes)
            try {
                modelDir.mkdirs()
                if (!canKeepCurrent) deleteOtherModels(keep = model)
                part.delete()
                val request = Request.Builder().url(model.url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty response")
                    val total = body.contentLength().takeIf { it > 0 } ?: model.sizeBytes
                    var downloaded = 0L
                    body.byteStream().use { input ->
                        part.outputStream().use { output ->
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
                if (part.length() < MIN_BYTES) {
                    throw IOException("Downloaded file is incomplete")
                }
                if (target.exists() && !target.delete()) {
                    throw IOException("Cannot replace the existing model")
                }
                if (!part.renameTo(target)) {
                    throw IOException("Cannot move the model into place")
                }
                // Keep a single model on disk: the new one replaced the old one.
                deleteOtherModels(keep = model)
                prefs.edit().putString(KEY_SELECTED, model.id).apply()
                _status.value = ModelStatus.Ready(target.length())
            } catch (cancelled: CancellationException) {
                part.delete()
                throw cancelled
            } catch (error: Throwable) {
                part.delete()
                _status.value = ModelStatus.Failed(error.message)
            }
        }
    }

    fun delete() {
        job?.cancel()
        job = null
        clearPartials()
        fileFor(_selected.value).delete()
        _status.value = ModelStatus.Missing
    }

    private fun resolveSelected(): ChefModel {
        val saved = prefs.getString(KEY_SELECTED, null)?.let(ModelCatalog::byId)
        if (saved != null && saved.fitsRam(device.totalRamBytes)) return saved
        // A downloaded model beats the spec-based recommendation: the user may
        // have picked a smaller one on purpose, or the free space may have
        // changed since the download. Never auto-select a model this device
        // cannot run.
        return models.firstOrNull { it.fitsRam(device.totalRamBytes) && it.fileIsReady() }
            ?: recommended
    }

    private fun ChefModel.fileIsReady(): Boolean {
        val file = fileFor(this)
        return file.isFile && file.length() >= MIN_BYTES
    }

    private fun statusFor(model: ChefModel): ModelStatus {
        val size = fileFor(model).length()
        return if (fileFor(model).isFile && size >= MIN_BYTES) {
            ModelStatus.Ready(size)
        } else {
            ModelStatus.Missing
        }
    }

    private fun fileFor(model: ChefModel) = File(modelDir, model.fileName)

    private fun partialFor(model: ChefModel) = File(modelDir, "${model.fileName}.part")

    private fun clearPartials() {
        models.forEach { partialFor(it).delete() }
    }

    private fun deleteOtherModels(keep: ChefModel) {
        models.filter { it.id != keep.id }.forEach { fileFor(it).delete() }
        File(modelDir, LEGACY_FILE_NAME).delete()
        deleteUnknownModels(keep = keep)
    }

    /** Removes leftovers from model tiers that are no longer in the catalog. */
    private fun deleteUnknownModels(keep: ChefModel? = null) {
        val known = models.map { it.fileName }.toSet() + keep?.fileName
        modelDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in known) file.delete()
        }
    }

    private fun freeStorageBytes(): Long = runCatching {
        StatFs(appContext.filesDir.path).availableBytes
    }.getOrDefault(0L)

    private fun readDeviceSpecs(): DeviceSpecs {
        val memory = ActivityManager.MemoryInfo()
        runCatching {
            appContext.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
        }
        return DeviceSpecs(
            totalRamBytes = memory.totalMem,
            freeStorageBytes = freeStorageBytes(),
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
        )
    }

    private companion object {
        const val PREFS_NAME = "mealfit_models"
        const val KEY_SELECTED = "selected_model"
        const val LEGACY_FILE_NAME = "qwen2.5-0.5b-instruct-q8.task"
        const val MIN_BYTES = 100_000_000L
        const val BUFFER_BYTES = 64 * 1024
    }
}
