package com.kael.notenapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.kael.notenapp.model.Scale

/** Grade color gradient. POINTS_15: red at 1 points, yellow middle, green at 15. NOTES_6: red at 6, green at 1 (lower = better). */
fun gradeColor(value: Double, dark: Boolean, scale: Scale = Scale.POINTS_15): Color {
    val (low, mid, high) = if (dark) {
        Triple(Color(0xFFEF9A9A), Color(0xFFFFE082), Color(0xFFA5D6A7))
    } else {
        Triple(Color(0xFFC62828), Color(0xFFF9A825), Color(0xFF2E7D32))
    }
    val t = if (scale == Scale.NOTES_6) ((6.0 - value) / 5.0).coerceIn(0.0, 1.0)
    else ((value - 1.0) / 14.0).coerceIn(0.0, 1.0)
    return if (t < 0.5) lerp(low, mid, (t * 2).toFloat()) else lerp(mid, high, ((t - 0.5) * 2).toFloat())
}