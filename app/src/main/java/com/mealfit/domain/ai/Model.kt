package com.mealfit.domain.ai

/**
 * The local chef model is downloaded on demand, never shipped in the APK.
 * Qwen2.5-0.5B-Instruct is Apache-2.0 and works with MediaPipe GenAI.
 */
object ModelSpec {
    const val DISPLAY_NAME = "Qwen3 0.6B (int4)"
    const val FILE_NAME = "qwen3-0.6b-int4.litertlm"
    const val URL =
        "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"
    const val SIZE_BYTES = 343_490_560L
    const val MIN_BYTES = 100_000_000L
    const val LEGACY_FILE_NAME = "qwen2.5-0.5b-instruct-q8.task"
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
