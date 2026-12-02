package com.mealfit.domain.ai

/**
 * Local chef models. Weights are downloaded on demand and never shipped in the
 * APK. A bigger model is not automatically better for the user: it needs more
 * RAM and free storage and answers slower on CPU, so the app recommends a tier
 * from the device specs and lets the user override it.
 */
enum class ModelTier {
    LITE,
    BALANCED,
    QUALITY,
}

data class ChefModel(
    val id: String,
    val tier: ModelTier,
    val displayName: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val minRamBytes: Long,
    /** Short honest line about speed and quality, shown in the picker. */
    val summary: String,
) {
    val sizeGb: Double
        get() = sizeBytes / BYTES_PER_GB

    val minRamGb: Int
        get() = kotlin.math.ceil(minRamBytes / BYTES_PER_GB).toInt()

    fun fitsRam(totalRamBytes: Long): Boolean = totalRamBytes >= minRamBytes

    fun fitsStorage(freeStorageBytes: Long): Boolean =
        freeStorageBytes >= sizeBytes + STORAGE_HEADROOM_BYTES

    companion object {
        const val BYTES_PER_GB = 1_000_000_000.0
        const val STORAGE_HEADROOM_BYTES = 1_000_000_000L
    }
}

data class DeviceSpecs(
    val totalRamBytes: Long,
    val freeStorageBytes: Long,
    val abi: String,
) {
    val ramGb: Int
        get() = (totalRamBytes / ChefModel.BYTES_PER_GB).toInt()

    val freeStorageGb: Int
        get() = (freeStorageBytes / ChefModel.BYTES_PER_GB).toInt()
}

/**
 * The three supported sizes. Sizes and URLs are pinned to exact Hugging Face
 * revisions from the litert-community org.
 */
object ModelCatalog {

    val lite = ChefModel(
        id = "qwen3-0.6b-int4",
        tier = ModelTier.LITE,
        displayName = "Qwen3 0.6B (int4)",
        fileName = "qwen3-0.6b-int4.litertlm",
        url = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        sizeBytes = 343_490_560L,
        minRamBytes = 2L * 1_000_000_000,
        summary = "Fast and tiny. Good for short answers and numbers, weak at open questions.",
    )

    val balanced = ChefModel(
        id = "qwen3.5-2b-int8",
        tier = ModelTier.BALANCED,
        displayName = "Qwen3.5 2B (int8)",
        fileName = "qwen3.5-2b-int8.litertlm",
        url = "https://huggingface.co/litert-community/Qwen3.5-2B/resolve/main/Qwen3.5-2B_int8.litertlm",
        sizeBytes = 2_119_843_840L,
        minRamBytes = 7_500_000_000L,
        summary = "Balanced: understands substitutions and portions, needs 8 GB RAM.",
    )

    val quality = ChefModel(
        id = "qwen3.5-4b-int4",
        tier = ModelTier.QUALITY,
        displayName = "Qwen3.5 4B (int4)",
        fileName = "qwen3.5-4b-int4.litertlm",
        url = "https://huggingface.co/litert-community/Qwen3.5-4B/resolve/main/Qwen3.5-4B_mixed_int4.litertlm",
        sizeBytes = 2_754_166_784L,
        minRamBytes = 11_500_000_000L,
        summary = "Best answers, slower on CPU. Needs 12 GB RAM and more free space.",
    )

    val all: List<ChefModel> = listOf(lite, balanced, quality)

    fun byId(id: String?): ChefModel? = all.firstOrNull { it.id == id }

    /**
     * The best tier the device can actually run. Checks both RAM and free
     * storage so we never recommend a model that cannot fit on disk.
     */
    fun recommended(device: DeviceSpecs): ChefModel = all
        .sortedByDescending { it.tier.ordinal }
        .firstOrNull { it.fitsRam(device.totalRamBytes) && it.fitsStorage(device.freeStorageBytes) }
        ?: lite

    fun nextSmaller(model: ChefModel): ChefModel? =
        all.filter { it.tier.ordinal < model.tier.ordinal }
            .maxByOrNull { it.tier.ordinal }
}

sealed interface ModelStatus {
    data object Missing : ModelStatus

    data class Downloading(val downloaded: Long, val total: Long) : ModelStatus {
        val progress: Float?
            get() = if (total <= 0) null else (downloaded.toFloat() / total).coerceIn(0f, 1f)
    }

    data class Ready(val sizeBytes: Long) : ModelStatus

    data class Failed(val message: String?) : ModelStatus
}
