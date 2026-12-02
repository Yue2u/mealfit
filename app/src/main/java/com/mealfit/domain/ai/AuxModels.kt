package com.mealfit.domain.ai

/**
 * Auxiliary on-device models that are not chef tiers: the natural-language
 * router and the embedding matcher. Same download rules as chef weights:
 * pinned revision, exact size, SHA-256, downloaded on demand.
 */
data class AuxModelSpec(
    val id: String,
    val displayName: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
    val minRamBytes: Long,
)

object AuxModelCatalog {

    val router = AuxModelSpec(
        id = "qwen3-0.6b-router",
        displayName = "Qwen3 0.6B (router)",
        fileName = "qwen3-0.6b-router.litertlm",
        url = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/8d42ab5f1db14cad987fac57aeb17d070f9e180d/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        sizeBytes = 343_490_560L,
        sha256 = "bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0",
        minRamBytes = 2_000_000_000L,
    )

    val embedder = AuxModelSpec(
        id = "embeddinggemma-300m-task",
        displayName = "EmbeddingGemma 300M",
        fileName = "embedding_gemma.task",
        url = "https://huggingface.co/litert-community/MediaPipe-TextEmbedder-EmbeddingGemma-300M/resolve/93c96b51d328c85e4cbbfe3039d3cd9b98d8a55d/embedding_gemma.task",
        sizeBytes = 183_816_181L,
        sha256 = "913b7a1edc7c7c3d1da3979ec1d0648ed9e0a370f181bb59ab177ca4b97707ad",
        minRamBytes = 3_000_000_000L,
    )

    val all = listOf(router, embedder)
}
