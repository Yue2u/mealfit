package com.mealfit.data.ai

import android.content.Context
import com.mealfit.domain.ai.AuxModelCatalog
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ModelCatalog
import java.io.File

/**
 * Shared knowledge about where model files live. Both the UI-scoped
 * [ModelManager] and the background worker use it, so a download can resume
 * while the app is not on screen.
 */
internal object ModelStorage {

    const val MIN_BYTES = 100_000_000L
    const val LEGACY_FILE_NAME = "qwen2.5-0.5b-instruct-q8.task"

    fun dir(context: Context): File = File(context.applicationContext.filesDir, "models")
        .apply { if (!exists()) mkdirs() }

    fun file(context: Context, model: ChefModel): File = File(dir(context), model.fileName)

    fun part(context: Context, model: ChefModel): File = File(dir(context), "${model.fileName}.part")

    fun isReady(context: Context, model: ChefModel): Boolean {
        val file = file(context, model)
        return file.isFile && file.length() >= MIN_BYTES
    }

    /**
     * StatFs throws on a path that does not exist yet, and the old code turned
     * that into "0 bytes free", which disabled every download on a fresh
     * install. The app files dir always exists, so measure that instead.
     */
    fun freeBytes(context: Context): Long = runCatching {
        android.os.StatFs(context.applicationContext.filesDir.path).availableBytes
    }.getOrDefault(0L)

    fun reclaimableBytes(context: Context, keep: ChefModel): Long = ModelCatalog.all
        .filter { it.id != keep.id }
        .sumOf { file(context, it).length() }

    fun deleteOthers(context: Context, keep: ChefModel) {
        ModelCatalog.all.filter { it.id != keep.id }.forEach { file(context, it).delete() }
        File(dir(context), LEGACY_FILE_NAME).delete()
        deleteUnknown(context)
    }

    fun deletePartials(context: Context) {
        ModelCatalog.all.forEach { part(context, it).delete() }
    }

    /** Removes leftovers from tiers that are no longer in the catalog. */
    fun deleteUnknown(context: Context) {
        val known = ModelCatalog.all.flatMapTo(mutableSetOf()) {
            listOf(it.fileName, "${it.fileName}.part")
        }
        AuxModelCatalog.all.forEach { model ->
            known += model.fileName
            known += "${model.fileName}.part"
        }
        dir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.name !in known) file.delete()
        }
    }
}
