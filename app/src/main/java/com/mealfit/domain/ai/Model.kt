package com.mealfit.domain.ai

/**
 * The local chef model is downloaded on demand, never shipped in the APK.
 * Qwen2.5-0.5B-Instruct is Apache-2.0 and works with MediaPipe GenAI.
 */
object ModelSpec {
    const val DISPLAY_NAME = "Qwen2.5 0.5B Instruct"
    const val FILE_NAME = "qwen2.5-0.5b-instruct-q8.task"
    const val URL =
        "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
    const val SIZE_BYTES = 546_660_344L
    const val MIN_BYTES = 100_000_000L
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
