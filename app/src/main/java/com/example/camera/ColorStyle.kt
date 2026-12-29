package com.example.camera

import android.graphics.Bitmap
import kotlin.math.pow

/** Gaya warna dari pad: tone = terang/gelap, warm = hangat/sejuk (masing-masing -1..1). */
object ColorStyle {
    @Volatile var tone: Float = 0f
    @Volatile var warm: Float = 0f
    /** 0 = warna penuh, 1 = hitam putih (kebalikan slider Palet). */
    @Volatile var fade: Float = 0f
    val isNeutral: Boolean get() = tone == 0f && warm == 0f && fade == 0f

    /** Rumus sama dengan shader preview, supaya hasil foto sesuai tampilan. */
    fun applyInPlace(bitmap: Bitmap) {
        if (isNeutral) return
        val gamma = 1f - tone * 0.35f
        fun table(shift: Float) = IntArray(256) {
            ((it / 255f + shift).coerceIn(0f, 1f).pow(gamma) * 255f + 0.5f).toInt()
        }
        val red = table(warm * 0.10f)
        val green = table(0f)
        val blue = table(-warm * 0.10f)
        val row = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices) {
                val p = row[x]
                var r = red[(p shr 16) and 255]
                var g = green[(p shr 8) and 255]
                var b = blue[p and 255]
                if (fade > 0f) {
                    val gray = 0.299f * r + 0.587f * g + 0.114f * b
                    r = (r + (gray - r) * fade).toInt()
                    g = (g + (gray - g) * fade).toInt()
                    b = (b + (gray - b) * fade).toInt()
                }
                row[x] = (p and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
            }
            bitmap.setPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
        }
    }
}
