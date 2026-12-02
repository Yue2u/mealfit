package com.mealfit.data.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mealfit.MainActivity
import com.mealfit.R
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ModelCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Downloads one model in the background. Works for chef tiers and for auxiliary
 * models (router, embeddings), which pass their artifact details in input data
 * instead of living in [ModelCatalog].
 */
class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val artifact = readArtifact()
            ?: return@withContext failure(applicationContext.getString(R.string.model_error_unknown))

        val context = applicationContext
        if (artifact.isChef) ModelStorage.deleteUnknown(context)
        val target = File(ModelStorage.dir(context), artifact.fileName)
        val part = File(ModelStorage.dir(context), "${artifact.fileName}.part")
        val available = ModelStorage.freeBytes(context)
        val required = artifact.sizeBytes + ChefModel.STORAGE_HEADROOM_BYTES

        if (available < required) {
            return@withContext failure(context.getString(R.string.profile_ai_no_space))
        }

        ModelStorage.dir(context).mkdirs()
        part.delete()

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        try {
            showProgress(artifact.displayName, 0, artifact.sizeBytes)
            val request = Request.Builder().url(artifact.url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("Empty response")
                val total = body.contentLength().takeIf { it > 0 } ?: artifact.sizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastNotified = 0L
                var lastProgress = 0L
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastProgress >= PROGRESS_EVERY_BYTES) {
                                lastProgress = downloaded
                                setProgress(
                                    workDataOf(
                                        KEY_DOWNLOADED to downloaded,
                                        KEY_TOTAL to total,
                                    ),
                                )
                            }
                            if (downloaded - lastNotified >= NOTIFY_EVERY_BYTES) {
                                lastNotified = downloaded
                                showProgress(artifact.displayName, downloaded, total)
                            }
                        }
                    }
                }
                if (!isActive) return@withContext Result.failure()

                if (part.length() != artifact.sizeBytes) {
                    throw IOException("Downloaded ${part.length()} of ${artifact.sizeBytes} bytes")
                }
                val actual = digest.digest().toHex()
                if (!actual.equals(artifact.sha256, ignoreCase = true)) {
                    part.delete()
                    return@withContext failure(context.getString(R.string.model_error_checksum))
                }
            }

            if (target.exists() && !target.delete()) {
                throw IOException("Cannot replace the existing model")
            }
            if (!part.renameTo(target)) {
                throw IOException("Cannot move the model into place")
            }
            if (artifact.isChef) {
                val model = artifact.modelId?.let(ModelCatalog::byId)
                if (model != null) {
                    ModelStorage.deleteOthers(context, model)
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_SELECTED, model.id)
                        .apply()
                }
            }
            Result.success(workDataOf(KEY_MODEL_ID to artifact.modelId))
        } catch (cancelled: CancellationException) {
            part.delete()
            throw cancelled
        } catch (error: IOException) {
            part.delete()
            if (runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                failure(error.message ?: error.javaClass.simpleName)
            }
        } catch (error: Throwable) {
            part.delete()
            failure(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun readArtifact(): Artifact? {
        val modelId = inputData.getString(KEY_MODEL_ID)
        val chef = modelId?.let(ModelCatalog::byId)
        if (chef != null) {
            return Artifact(
                modelId = chef.id,
                displayName = chef.displayName,
                fileName = chef.fileName,
                url = chef.url,
                sizeBytes = chef.sizeBytes,
                sha256 = chef.sha256,
                isChef = true,
            )
        }
        val fileName = inputData.getString(KEY_FILE_NAME) ?: return null
        val url = inputData.getString(KEY_URL) ?: return null
        val sha = inputData.getString(KEY_SHA256) ?: return null
        val size = inputData.getLong(KEY_SIZE, 0L)
        if (size <= 0) return null
        return Artifact(
            modelId = modelId,
            displayName = inputData.getString(KEY_DISPLAY_NAME) ?: fileName,
            fileName = fileName,
            url = url,
            sizeBytes = size,
            sha256 = sha,
            isChef = inputData.getBoolean(KEY_IS_CHEF, false),
        )
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val title = inputData.getString(KEY_DISPLAY_NAME)
            ?: inputData.getString(KEY_MODEL_ID)?.let(ModelCatalog::byId)?.displayName
            ?: applicationContext.getString(R.string.model_notification_channel)
        return foregroundInfo(title, 0, inputData.getLong(KEY_SIZE, 0L))
    }

    private suspend fun showProgress(title: String, downloaded: Long, total: Long) {
        runCatching { setForeground(foregroundInfo(title, downloaded, total)) }
    }

    private fun foregroundInfo(title: String, downloaded: Long, total: Long): ForegroundInfo {
        val context = applicationContext
        ensureChannel(context)
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val progress = if (total > 0) {
            ((downloaded.toDouble() / total) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(R.string.model_notification_title, title))
            .setContentText(
                context.getString(
                    R.string.model_notification_progress,
                    formatBytes(downloaded),
                    formatBytes(total),
                ),
            )
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress, total <= 0)
            .setContentIntent(contentIntent)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.model_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
    }

    private fun formatBytes(bytes: Long): String =
        android.text.format.Formatter.formatShortFileSize(applicationContext, bytes)

    private fun failure(message: String): Result =
        Result.failure(workDataOf(KEY_ERROR to message))

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private data class Artifact(
        val modelId: String?,
        val displayName: String,
        val fileName: String,
        val url: String,
        val sizeBytes: Long,
        val sha256: String,
        val isChef: Boolean,
    )

    companion object {
        const val KEY_MODEL_ID = "model_id"
        const val KEY_ERROR = "error"
        const val KEY_DOWNLOADED = "downloaded"
        const val KEY_TOTAL = "total"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_URL = "url"
        const val KEY_SHA256 = "sha256"
        const val KEY_SIZE = "size"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_IS_CHEF = "is_chef"

        const val PREFS_NAME = "mealfit_models"
        const val KEY_SELECTED = "selected_model"

        private const val CHANNEL_ID = "model_download"
        private const val NOTIFICATION_ID = 42
        private const val BUFFER_BYTES = 64 * 1024
        private const val PROGRESS_EVERY_BYTES = 4L * 1024 * 1024
        private const val NOTIFY_EVERY_BYTES = 64L * 1024 * 1024
        private const val MAX_RETRIES = 2

        fun requestTag(modelId: String) = "model:$modelId"
    }
}
