package com.mealfit.domain.ai

data class ChefEngineState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val reply: String = "",
    val error: String? = null,
)
