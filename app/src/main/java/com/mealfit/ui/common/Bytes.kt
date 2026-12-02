package com.mealfit.ui.common

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberFileSize(bytes: Long): String {
    val context = LocalContext.current
    return remember(context, bytes) {
        Formatter.formatShortFileSize(context, bytes)
    }
}
