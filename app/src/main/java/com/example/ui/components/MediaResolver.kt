package com.example.ui.components

import androidx.annotation.DrawableRes
import com.example.R
import java.io.File

@DrawableRes
fun resolveBundledDrawable(ref: String): Int? {
    if (!ref.startsWith("drawable:")) return null
    return when (ref.removePrefix("drawable:")) {
        "img_campus_courtyard" -> R.drawable.img_campus_courtyard
        "img_campus_rain_tea" -> R.drawable.img_campus_rain_tea
        "img_sajek_sunrise" -> R.drawable.img_sajek_sunrise
        "img_coxs_bazar_sunset" -> R.drawable.img_coxs_bazar_sunset
        else -> null
    }
}

fun resolveImageModel(ref: String): Any {
    val drawableRes = resolveBundledDrawable(ref)
    if (drawableRes != null) return drawableRes
    val file = File(ref)
    return if (file.exists()) file else ref
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${"%.0f".format(kb)} KB"
    val mb = kb / 1024.0
    return "${"%.2f".format(mb)} MB"
}
