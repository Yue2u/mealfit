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
    val repo: String,
    /** Hugging Face commit SHA: the file is pinned even if `main` moves. */
    val revision: String,
    val fileName: String,
    /** Name of the file inside the Hugging Face repository. */
    val remoteFileName: String = fileName,
    /** SHA-256 of the exact file at [revision], checked after download. */
    val sha256: String,
    val sizeBytes: Long,
    val minRamBytes: Long,
) {
    val url: String
        get() = "https://huggingface.co/litert-community/$repo/resolve/$revision/$remoteFileName"

    val sizeGb: Double
        get() = sizeBytes / BYTES_PER_GB

    val minRamGb: Int
        get() = kotlin.math.ceil(minRamBytes / BYTES_PER_GB).toInt()

    fun fitsRam(totalRamBytes: Long): Boolean = totalRamBytes >= minRamBytes

    fun fitsStorage(freeStorageBytes: Long): Boolean =
        freeStorageBytes >= sizeBytes + STORAGE_HEADROOM_BYTES

    companion object {
        const val BYTES_PER_GB = 1_000_000_000.0
        const val STORAGE_HEADROOM_BYTES = 512_000_000L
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
        repo = "Qwen3-0.6B",
        revision = "8d42ab5f1db14cad987fac57aeb17d070f9e180d",
        fileName = "qwen3-0.6b-int4.litertlm",
        remoteFileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        sha256 = "bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0",
        sizeBytes = 343_490_560L,
        minRamBytes = 2L * 1_000_000_000,
    )

    val balanced = ChefModel(
        id = "gemma-4-e2b-it",
        tier = ModelTier.BALANCED,
        displayName = "Gemma 4 E2B",
        repo = "gemma-4-E2B-it-litert-lm",
        revision = "2e12bfd869b2962984f97a1f2a26807316d534cc",
        fileName = "gemma-4-e2b-it.litertlm",
        remoteFileName = "gemma-4-E2B-it.litertlm",
        sha256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c",
        sizeBytes = 2_588_147_712L,
        minRamBytes = 7_500_000_000L,
    )

    val quality = ChefModel(
        id = "gemma-4-e4b-it",
        tier = ModelTier.QUALITY,
        displayName = "Gemma 4 E4B",
        repo = "gemma-4-E4B-it-litert-lm",
        revision = "f254b5ba6e36f7d89cc7892e268e9877bc20f0a0",
        fileName = "gemma-4-e4b-it.litertlm",
        remoteFileName = "gemma-4-E4B-it.litertlm",
        sha256 = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
        sizeBytes = 3_659_530_240L,
        minRamBytes = 11_500_000_000L,
    )

    val all: List<ChefModel> = listOf(lite, balanced, quality)

    fun byId(id: String?): ChefModel? = all.firstOrNull { it.id == id }

    /**
     * The best tier the device can run, decided by RAM. Free storage is shown
     * separately: it changes over time and should disable a download, not
     * silently downgrade the recommendation.
     */
    fun recommended(device: DeviceSpecs): ChefModel = all
        .sortedByDescending { it.tier.ordinal }
        .firstOrNull { it.fitsRam(device.totalRamBytes) }
        ?: lite

    fun nextSmaller(model: ChefModel): ChefModel? =
        all.filter { it.tier.ordinal < model.tier.ordinal }
            .maxByOrNull { it.tier.ordinal }
}

sealed interface ModelStatus {
    data object Missing : ModelStatus

    /** Download is queued by WorkManager and waits for its network constraint. */
    data class Waiting(val needsWifi: Boolean) : ModelStatus

    data class Downloading(val downloaded: Long, val total: Long) : ModelStatus {
        val progress: Float?
            get() = if (total <= 0) null else (downloaded.toFloat() / total).coerceIn(0f, 1f)
    }

    data class Ready(val sizeBytes: Long) : ModelStatus

    data class Failed(val message: String?) : ModelStatus
}
