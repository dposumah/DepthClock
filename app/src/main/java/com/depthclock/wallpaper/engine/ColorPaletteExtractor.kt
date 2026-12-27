package com.depthclock.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight zero-dependency palette extractor that samples the upper region
 * of a wallpaper to suggest a high-contrast, harmonious clock color pair.
 */
object ColorPaletteExtractor {

    data class AdaptivePalette(
        val primaryColor: Int,
        val secondaryColor: Int
    )

    fun extract(bitmap: Bitmap): AdaptivePalette {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) {
            return AdaptivePalette(0xFFF8FAFC.toInt(), 0xFF7DD3FC.toInt())
        }

        // Sample upper 45% of the wallpaper where the clock usually sits
        val sampleH = max(1, (h * 0.45f).toInt())
        val stepX = max(1, w / 24)
        val stepY = max(1, sampleH / 24)

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0L

        var bestSat = -1f
        var accentColor = 0xFF7DD3FC.toInt()
        val hsv = FloatArray(3)

        var y = 0
        while (y < sampleH) {
            var x = 0
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                sumR += r
                sumG += g
                sumB += b
                count++

                Color.RGBToHSV(r, g, b, hsv)
                if (hsv[1] > bestSat && hsv[2] > 0.25f) {
                    bestSat = hsv[1]
                    accentColor = pixel
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0L) {
            return AdaptivePalette(0xFFF8FAFC.toInt(), 0xFF7DD3FC.toInt())
        }

        val avgR = (sumR / count).toInt()
        val avgG = (sumG / count).toInt()
        val avgB = (sumB / count).toInt()

        // Perceived luminance (Rec. 709)
        val luminance = (0.2126f * avgR + 0.7152f * avgG + 0.0722f * avgB) / 255f

        val accentHsv = FloatArray(3)
        Color.colorToHSV(accentColor, accentHsv)

        return if (luminance < 0.58f) {
            // Dark/medium sky -> bright tinted pastel primary + vivid soft secondary
            val primaryHsv = floatArrayOf(
                accentHsv[0],
                min(0.18f, accentHsv[1] * 0.35f),
                0.98f
            )
            val secondaryHsv = floatArrayOf(
                (accentHsv[0] + 18f) % 360f,
                (accentHsv[1] * 0.55f).coerceIn(0.25f, 0.65f),
                0.96f
            )
            AdaptivePalette(
                primaryColor = Color.HSVToColor(primaryHsv),
                secondaryColor = Color.HSVToColor(secondaryHsv)
            )
        } else {
            // Bright sky -> rich deep tinted ink primary + deeper complementary secondary
            val primaryHsv = floatArrayOf(
                accentHsv[0],
                min(0.45f, accentHsv[1] * 0.7f),
                0.18f
            )
            val secondaryHsv = floatArrayOf(
                (accentHsv[0] + 24f) % 360f,
                min(0.55f, accentHsv[1] * 0.8f),
                0.32f
            )
            AdaptivePalette(
                primaryColor = Color.HSVToColor(primaryHsv),
                secondaryColor = Color.HSVToColor(secondaryHsv)
            )
        }
    }
}
