package com.depthclock.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.depthclock.wallpaper.model.WallpaperConfig
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shared 3-layer compositing engine used by BOTH the Live Wallpaper Service and the
 * in-app interactive Preview, guaranteeing exact 1:1 visual parity.
 *
 * Layer 1 (Back): Background photo + dim + radial vignette (parallax -0.4x)
 * Layer 2 (Mid):  iOS/HyperOS Clock & Date (parallax +0.15x; hidden on Home Screen if enabled)
 * Layer 3 (Front): Foreground cutout subject (parallax +1.0x when depthEnabled)
 */
object DepthRenderer {

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dstRect = RectF()

    fun render(
        canvas: Canvas,
        width: Int,
        height: Int,
        background: Bitmap?,
        foreground: Bitmap?,
        config: WallpaperConfig,
        calendar: Calendar,
        adaptivePrimary: Int? = null,
        adaptiveSecondary: Int? = null,
        tiltX: Float = 0f, // Normalized -1f..1f
        tiltY: Float = 0f, // Normalized -1f..1f
        isHomeScreen: Boolean = false
    ) {
        if (width <= 0 || height <= 0) return

        // Base AMOLED black fill
        canvas.drawColor(Color.BLACK)

        // Parallax pixel shifts (zero when parallax disabled)
        val maxShiftPx = if (config.parallaxEnabled) {
            width * 0.042f * config.parallaxIntensity
        } else {
            0f
        }
        val bgShiftX = -tiltX * maxShiftPx * 0.45f
        val bgShiftY = -tiltY * maxShiftPx * 0.45f
        val clockShiftX = tiltX * maxShiftPx * 0.20f
        val clockShiftY = tiltY * maxShiftPx * 0.20f
        val fgShiftX = tiltX * maxShiftPx * 1.00f
        val fgShiftY = tiltY * maxShiftPx * 1.00f

        // Extra zoom margin when parallax is enabled so edges never expose black borders
        val parallaxOverscan = if (config.parallaxEnabled) {
            1f + 0.09f * config.parallaxIntensity
        } else {
            1f
        }

        // LAYER 1: Background image
        if (background != null && !background.isRecycled) {
            computeCropRect(
                srcW = background.width,
                srcH = background.height,
                dstW = width,
                dstH = height,
                userScale = config.photoScale * parallaxOverscan,
                offsetX = config.photoOffsetX,
                offsetY = config.photoOffsetY,
                shiftX = bgShiftX,
                shiftY = bgShiftY,
                outRect = dstRect
            )
            canvas.drawBitmap(background, null, dstRect, bitmapPaint)
        }

        // Background dim (improves clock legibility & saves AMOLED battery on Galaxy S23)
        if (config.backgroundDim > 0.005f) {
            overlayPaint.shader = null
            overlayPaint.color = Color.argb(
                (config.backgroundDim * 255f).roundToInt().coerceIn(0, 220),
                0, 0, 0
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
        }

        // Subtle radial vignette
        if (config.vignetteStrength > 0.01f) {
            val edgeAlpha = (config.vignetteStrength * 185f).roundToInt().coerceIn(0, 220)
            overlayPaint.shader = RadialGradient(
                width * 0.5f,
                height * 0.42f,
                max(width, height) * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(edgeAlpha / 3, 0, 0, 0), Color.argb(edgeAlpha, 0, 0, 0)),
                floatArrayOf(0.45f, 0.78f, 1.0f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
            overlayPaint.shader = null
        }

        // LAYER 2: Clock & Date (hidden on Home Screen when lockScreenOnlyClock is true)
        val shouldDrawClock = !(isHomeScreen && config.lockScreenOnlyClock)
        if (shouldDrawClock) {
            val primaryColor = if (config.useAdaptiveColor && adaptivePrimary != null) {
                adaptivePrimary
            } else {
                config.clockColorArgb
            }
            val secondaryColor = if (config.useAdaptiveColor && adaptiveSecondary != null) {
                adaptiveSecondary
            } else {
                config.clockSecondaryColorArgb
            }

            ClockRenderer.drawClock(
                canvas = canvas,
                width = width,
                height = height,
                config = config,
                calendar = calendar,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                parallaxDx = clockShiftX,
                parallaxDy = clockShiftY
            )
        }

        // LAYER 3: Foreground subject cutout (creates the true Depth illusion above the clock!)
        if (config.depthEnabled && foreground != null && !foreground.isRecycled) {
            computeCropRect(
                srcW = foreground.width,
                srcH = foreground.height,
                dstW = width,
                dstH = height,
                userScale = config.photoScale * parallaxOverscan,
                offsetX = config.photoOffsetX,
                offsetY = config.photoOffsetY,
                shiftX = fgShiftX,
                shiftY = fgShiftY,
                outRect = dstRect
            )
            canvas.drawBitmap(foreground, null, dstRect, bitmapPaint)
        }

        // Optional extra AMOLED dim on Home Screen so app icons pop cleanly
        if (isHomeScreen && config.homeScreenDimExtra > 0.005f) {
            overlayPaint.shader = null
            overlayPaint.color = Color.argb(
                (config.homeScreenDimExtra * 255f).roundToInt().coerceIn(0, 180),
                0, 0, 0
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
        }
    }

    private fun computeCropRect(
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
        userScale: Float,
        offsetX: Float,
        offsetY: Float,
        shiftX: Float,
        shiftY: Float,
        outRect: RectF
    ) {
        val baseScale = max(dstW.toFloat() / srcW.toFloat(), dstH.toFloat() / srcH.toFloat())
        val finalScale = baseScale * userScale
        val drawW = srcW * finalScale
        val drawH = srcH * finalScale

        val extraW = max(0f, drawW - dstW)
        val extraH = max(0f, drawH - dstH)

        // Allow panning cleanly within bounds plus slight room for depth positioning
        val panX = offsetX * max(extraW * 0.5f, dstW * 0.35f)
        val panY = offsetY * max(extraH * 0.5f, dstH * 0.35f)

        val left = (dstW - drawW) / 2f + panX + shiftX
        val top = (dstH - drawH) / 2f + panY + shiftY
        outRect.set(left, top, left + drawW, top + drawH)
    }
}
