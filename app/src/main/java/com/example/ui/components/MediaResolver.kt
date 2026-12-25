package com.example.ui.components

import java.io.File

fun resolveImageModel(path: String): Any {
    val file = File(path)
    return if (file.exists()) file else path
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${"%.0f".format(kb)} KB"
    val mb = kb / 1024.0
    return "${"%.2f".format(mb)} MB"
}
