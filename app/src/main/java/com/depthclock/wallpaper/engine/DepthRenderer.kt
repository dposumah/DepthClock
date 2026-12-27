package com.depthclock.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.depthclock.wallpaper.model.DecorDepthLayer
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.WallpaperConfig
import com.depthclock.wallpaper.model.ZoomOutFillMode
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared 4-layer compositing engine used by BOTH the Live Wallpaper Service and the
 * in-app interactive Preview, guaranteeing exact 1:1 visual parity.
 *
 * Layer 0 (Ambient): Blur Extend / Photo Gradient / AMOLED Black fill when zoomed out (< 100%)
 * Layer 1 (Back):    Sharp background photo + dim + radial vignette (parallax -0.45x)
 * Layer 2 (Mid):     iOS/HyperOS/Pixel/Nothing/Retro Clock, Date & Behind-Subject Decorations (parallax +0.20x/+0.32x)
 * Layer 3 (Front):   Foreground cutout subject (parallax +1.0x when depthEnabled)
 * Layer 4 (Top):     In-Front Decorations (parallax +1.28x) & Date (if not behind subject)
 */
object DepthRenderer {

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dstRect = RectF()
    private val ambientRect = RectF()

    data class EdgeColors(
        val topColor: Int,
        val bottomColor: Int
    )

    /**
     * Computes the exact photoScale (< 1.0) needed to fit the entire width of a wider photo
     * cleanly inside the target screen width without cropping left/right subjects.
     */
    fun computeFitWidthScale(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Float {
        if (srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) return 1.0f
        val coverScale = max(dstW.toFloat() / srcW.toFloat(), dstH.toFloat() / srcH.toFloat())
        val widthScale = dstW.toFloat() / srcW.toFloat()
        return (widthScale / coverScale).coerceIn(0.40f, 1.0f)
    }

    /**
     * Extracts average top & bottom edge colors of a photo for seamless zoom-out blending.
     */
    fun extractEdgeColors(source: Bitmap): EdgeColors {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return EdgeColors(Color.BLACK, Color.BLACK)
        val topColor = averageBandColor(source, 0, max(1, h / 12))
        val bottomColor = averageBandColor(source, max(0, h - max(1, h / 12)), h)
        return EdgeColors(topColor, bottomColor)
    }

    private fun averageBandColor(bmp: Bitmap, yStart: Int, yEnd: Int): Int {
        val w = bmp.width
        val stepX = max(1, w / 24)
        val stepY = max(1, (yEnd - yStart) / 6)
        var r = 0L
        var g = 0L
        var b = 0L
        var count = 0L
        var y = yStart
        while (y < yEnd) {
            var x = 0
            while (x < w) {
                val p = bmp.getPixel(x, y)
                r += Color.red(p)
                g += Color.green(p)
                b += Color.blue(p)
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0L) return Color.BLACK
        return Color.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
    }

    /**
     * Generates a tiny, ultra-lightweight (~25 KB RAM) blurred ambient backdrop bitmap
     * used for seamless iOS-style wallpaper extension when the user zooms out below 100%.
     */
    fun createBlurredBackdrop(source: Bitmap): Bitmap {
        val smallW = 54
        val smallH = max(54, (smallW.toFloat() * source.height / max(1, source.width)).roundToInt().coerceIn(54, 128))
        val scaled = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val pixels = IntArray(smallW * smallH)
        val tmp = IntArray(smallW * smallH)
        scaled.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)

        // 3-pass separable box blur (radius 4) -> smooth gaussian-like bokeh in < 2ms
        val radius = 4
        repeat(3) {
            // Horizontal pass
            for (y in 0 until smallH) {
                val row = y * smallW
                for (x in 0 until smallW) {
                    var sr = 0
                    var sg = 0
                    var sb = 0
                    var cnt = 0
                    val x0 = max(0, x - radius)
                    val x1 = min(smallW - 1, x + radius)
                    for (kx in x0..x1) {
                        val p = pixels[row + kx]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        cnt++
                    }
                    tmp[row + x] = (0xFF shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                }
            }
            // Vertical pass
            for (x in 0 until smallW) {
                for (y in 0 until smallH) {
                    var sr = 0
                    var sg = 0
                    var sb = 0
                    var cnt = 0
                    val y0 = max(0, y - radius)
                    val y1 = min(smallH - 1, y + radius)
                    for (ky in y0..y1) {
                        val p = tmp[ky * smallW + x]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        cnt++
                    }
                    pixels[y * smallW + x] = (0xFF shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                }
            }
        }

        val out = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.RGB_565)
        out.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        if (scaled !== source && !scaled.isRecycled) {
            scaled.recycle()
        }
        return out
    }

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
        blurredBackdrop: Bitmap? = null,
        edgeColors: EdgeColors? = null,
        homeBackground: Bitmap? = null,
        homeForeground: Bitmap? = null,
        homeBlurredBackdrop: Bitmap? = null,
        homeEdgeColors: EdgeColors? = null,
        homeAdaptivePrimary: Int? = null,
        homeAdaptiveSecondary: Int? = null,
        customClockTypeface: android.graphics.Typeface? = null,
        customDateTypeface: android.graphics.Typeface? = null,
        decorations: List<DecorationItem> = emptyList(),
        stickerBitmaps: Map<String, Bitmap> = emptyMap(),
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

        // Decide whether we are rendering a dedicated custom Home Screen wallpaper
        val usingCustomHome = isHomeScreen &&
            config.useCustomHomeWallpaper &&
            homeBackground != null &&
            !homeBackground.isRecycled

        val activeBg = if (usingCustomHome) homeBackground else background
        val activeFg = if (usingCustomHome) homeForeground else foreground
        val activeDepthOn = if (usingCustomHome) config.homeDepthEnabled else config.depthEnabled
        val activeBlur = if (usingCustomHome) homeBlurredBackdrop else blurredBackdrop
        val activeEdges = if (usingCustomHome) homeEdgeColors else edgeColors
        val activeScale = if (usingCustomHome) config.homePhotoScale else config.photoScale
        val activeOffX = if (usingCustomHome) config.homePhotoOffsetX else config.photoOffsetX
        val activeOffY = if (usingCustomHome) config.homePhotoOffsetY else config.photoOffsetY
        val activeFillMode = if (usingCustomHome) config.homeZoomOutFillMode else config.zoomOutFillMode
        val activeClockPosX = if (usingCustomHome) config.homeClockPosX else config.clockPosX
        val activeClockPosY = if (usingCustomHome) config.homeClockPosY else config.clockPosY
        val activeClockScale = if (usingCustomHome) config.homeClockSizeScale else config.clockSizeScale
        val activeAdapPrimary = if (usingCustomHome) (homeAdaptivePrimary ?: adaptivePrimary) else adaptivePrimary
        val activeAdapSecondary = if (usingCustomHome) (homeAdaptiveSecondary ?: adaptiveSecondary) else adaptiveSecondary

        // Extra zoom margin when parallax is enabled so full-screen photos never expose black edges
        val parallaxOverscan = if (config.parallaxEnabled && activeScale >= 0.99f) {
            1f + 0.09f * config.parallaxIntensity
        } else {
            1f
        }

        // LAYER 1: Background image (with seamless zoom-out ambient fill when needed)
        if (activeBg != null && !activeBg.isRecycled) {
            computePhotoRect(
                srcW = activeBg.width,
                srcH = activeBg.height,
                dstW = width,
                dstH = height,
                userScale = activeScale * parallaxOverscan,
                offsetX = activeOffX,
                offsetY = activeOffY,
                shiftX = bgShiftX,
                shiftY = bgShiftY,
                outRect = dstRect
            )

            val hasExposedEdge = dstRect.left > 0.5f ||
                dstRect.top > 0.5f ||
                dstRect.right < width - 0.5f ||
                dstRect.bottom < height - 0.5f

            if (hasExposedEdge) {
                drawZoomOutAmbientFill(
                    canvas = canvas,
                    width = width,
                    height = height,
                    fillMode = activeFillMode,
                    blurredBackdrop = activeBlur,
                    edgeColors = activeEdges,
                    shiftX = bgShiftX * 0.6f,
                    shiftY = bgShiftY * 0.6f
                )
            }

            canvas.drawBitmap(activeBg, null, dstRect, bitmapPaint)

            // Smooth feather blend over exposed top/bottom edges for iOS-like seamless extension
            if (hasExposedEdge && activeFillMode != ZoomOutFillMode.AMOLED_BLACK && activeEdges != null) {
                drawEdgeFeathers(canvas, width, height, dstRect, activeEdges)
            }

            // Optional Home Screen soft blur (makes app icons pop cleanly at zero GPU loop cost!)
            if (isHomeScreen && config.homeBlurAmount > 0.01f && activeBlur != null && !activeBlur.isRecycled) {
                val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (config.homeBlurAmount * 255f).roundToInt().coerceIn(0, 255)
                }
                canvas.drawBitmap(activeBlur, null, dstRect, blurPaint)
            }
        }

        // Background dim & vignette (applied on Lock Screen, or shared Home Screen)
        if (!usingCustomHome && config.backgroundDim > 0.005f) {
            overlayPaint.shader = null
            overlayPaint.color = Color.argb(
                (config.backgroundDim * 255f).roundToInt().coerceIn(0, 220),
                0, 0, 0
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
        }

        if (!usingCustomHome && config.vignetteStrength > 0.01f) {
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

        // LAYER 2: Clock (and Day/Date if dateBehindSubject == true)
        val shouldDrawClock = !(isHomeScreen && config.lockScreenOnlyClock)
        val primaryColor = if (config.useAdaptiveColor && activeAdapPrimary != null) {
            activeAdapPrimary
        } else {
            config.clockColorArgb
        }
        val secondaryColor = if (config.useAdaptiveColor && activeAdapSecondary != null) {
            activeAdapSecondary
        } else {
            config.clockSecondaryColorArgb
        }

        var dateAnchor: ClockRenderer.DateAnchor? = null
        if (shouldDrawClock) {
            dateAnchor = ClockRenderer.drawClockOnly(
                canvas = canvas,
                width = width,
                height = height,
                config = config,
                calendar = calendar,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                customClockTypeface = customClockTypeface,
                posXFraction = activeClockPosX,
                posYFraction = activeClockPosY,
                sizeScale = activeClockScale,
                parallaxDx = clockShiftX,
                parallaxDy = clockShiftY
            )

            if (config.dateBehindSubject) {
                ClockRenderer.drawDateOnly(
                    canvas = canvas,
                    width = width,
                    height = height,
                    config = config,
                    calendar = calendar,
                    anchor = dateAnchor,
                    clockPrimaryColor = primaryColor,
                    customDateTypeface = customDateTypeface,
                    parallaxDx = clockShiftX,
                    parallaxDy = clockShiftY
                )
            }
        }

        // LAYER 2.5: Decorations placed BEHIND the subject cutout (depth parallax +0.32x)
        if (decorations.isNotEmpty()) {
            DecorationRenderer.drawLayer(
                canvas = canvas,
                width = width,
                height = height,
                decorations = decorations,
                stickerBitmaps = stickerBitmaps,
                layer = DecorDepthLayer.BEHIND_SUBJECT,
                isHomeScreen = isHomeScreen,
                parallaxShiftX = tiltX * maxShiftPx * 0.32f,
                parallaxShiftY = tiltY * maxShiftPx * 0.32f
            )
        }

        // LAYER 3: Foreground subject cutout (works on BOTH Lock Screen & custom Home Screen!)
        if (activeDepthOn && activeFg != null && !activeFg.isRecycled) {
            if (!(isHomeScreen && config.homeBlurAmount > 0.15f)) {
                computePhotoRect(
                    srcW = activeFg.width,
                    srcH = activeFg.height,
                    dstW = width,
                    dstH = height,
                    userScale = activeScale * parallaxOverscan,
                    offsetX = activeOffX,
                    offsetY = activeOffY,
                    shiftX = fgShiftX,
                    shiftY = fgShiftY,
                    outRect = dstRect
                )
                canvas.drawBitmap(activeFg, null, dstRect, bitmapPaint)
            }
        }

        // LAYER 4: Decorations placed IN FRONT of the subject cutout (depth parallax +1.28x)
        if (decorations.isNotEmpty()) {
            DecorationRenderer.drawLayer(
                canvas = canvas,
                width = width,
                height = height,
                decorations = decorations,
                stickerBitmaps = stickerBitmaps,
                layer = DecorDepthLayer.IN_FRONT,
                isHomeScreen = isHomeScreen,
                parallaxShiftX = tiltX * maxShiftPx * 1.28f,
                parallaxShiftY = tiltY * maxShiftPx * 1.28f
            )
        }

        // Optional Day/Date drawn IN FRONT OF subject cutout for crisp legibility over hair/accessories
        if (shouldDrawClock && !config.dateBehindSubject && dateAnchor != null) {
            ClockRenderer.drawDateOnly(
                canvas = canvas,
                width = width,
                height = height,
                config = config,
                calendar = calendar,
                anchor = dateAnchor,
                clockPrimaryColor = primaryColor,
                customDateTypeface = customDateTypeface,
                parallaxDx = clockShiftX,
                parallaxDy = clockShiftY
            )
        }

        // Optional extra AMOLED dim on Home Screen so app icons pop cleanly
        if (isHomeScreen && config.homeScreenDimExtra > 0.005f) {
            overlayPaint.shader = null
            overlayPaint.color = Color.argb(
                (config.homeScreenDimExtra * 255f).roundToInt().coerceIn(0, 210),
                0, 0, 0
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
        }
    }

    private fun drawZoomOutAmbientFill(
        canvas: Canvas,
        width: Int,
        height: Int,
        fillMode: ZoomOutFillMode,
        blurredBackdrop: Bitmap?,
        edgeColors: EdgeColors?,
        shiftX: Float,
        shiftY: Float
    ) {
        when (fillMode) {
            ZoomOutFillMode.AMOLED_BLACK -> {
                canvas.drawColor(Color.BLACK)
            }
            ZoomOutFillMode.GRADIENT_MATCH -> {
                val top = edgeColors?.topColor ?: Color.parseColor("#111827")
                val bot = edgeColors?.bottomColor ?: Color.parseColor("#020617")
                overlayPaint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    top, bot,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
                overlayPaint.shader = null
            }
            ZoomOutFillMode.BLUR_EXTEND -> {
                if (blurredBackdrop != null && !blurredBackdrop.isRecycled) {
                    computePhotoRect(
                        srcW = blurredBackdrop.width,
                        srcH = blurredBackdrop.height,
                        dstW = width,
                        dstH = height,
                        userScale = 1.12f,
                        offsetX = 0f,
                        offsetY = 0f,
                        shiftX = shiftX,
                        shiftY = shiftY,
                        outRect = ambientRect
                    )
                    canvas.drawBitmap(blurredBackdrop, null, ambientRect, bitmapPaint)
                    // Subtle tint so blurred ambient sits softly behind the sharp photo
                    overlayPaint.shader = null
                    overlayPaint.color = Color.argb(48, 0, 0, 0)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
                } else if (edgeColors != null) {
                    overlayPaint.shader = LinearGradient(
                        0f, 0f, 0f, height.toFloat(),
                        edgeColors.topColor, edgeColors.bottomColor,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)
                    overlayPaint.shader = null
                }
            }
        }
    }

    private fun drawEdgeFeathers(
        canvas: Canvas,
        width: Int,
        height: Int,
        photoRect: RectF,
        edgeColors: EdgeColors
    ) {
        val featherH = (height * 0.055f).coerceAtMost(photoRect.height() * 0.22f)
        if (featherH <= 2f) return

        // Top seam blend
        if (photoRect.top > 0.5f) {
            val topSolid = Color.argb(
                215,
                Color.red(edgeColors.topColor),
                Color.green(edgeColors.topColor),
                Color.blue(edgeColors.topColor)
            )
            overlayPaint.shader = LinearGradient(
                0f, photoRect.top - featherH * 0.35f,
                0f, photoRect.top + featherH,
                intArrayOf(Color.TRANSPARENT, topSolid, Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                0f,
                photoRect.top - featherH * 0.35f,
                width.toFloat(),
                photoRect.top + featherH,
                overlayPaint
            )
            overlayPaint.shader = null
        }

        // Bottom seam blend
        if (photoRect.bottom < height - 0.5f) {
            val botSolid = Color.argb(
                215,
                Color.red(edgeColors.bottomColor),
                Color.green(edgeColors.bottomColor),
                Color.blue(edgeColors.bottomColor)
            )
            overlayPaint.shader = LinearGradient(
                0f, photoRect.bottom - featherH,
                0f, photoRect.bottom + featherH * 0.35f,
                intArrayOf(Color.TRANSPARENT, botSolid, Color.TRANSPARENT),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                0f,
                photoRect.bottom - featherH,
                width.toFloat(),
                photoRect.bottom + featherH * 0.35f,
                overlayPaint
            )
            overlayPaint.shader = null
        }
    }

    fun computePhotoRect(
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
        userScale: Float,
        offsetX: Float,
        offsetY: Float,
        shiftX: Float = 0f,
        shiftY: Float = 0f,
        outRect: RectF
    ) {
        val baseScale = max(dstW.toFloat() / srcW.toFloat(), dstH.toFloat() / srcH.toFloat())
        val finalScale = baseScale * userScale
        val drawW = srcW * finalScale
        val drawH = srcH * finalScale

        val extraW = max(0f, drawW - dstW)
        val extraH = max(0f, drawH - dstH)

        // Full reach to image edges when cropped, plus generous repositioning when zoomed out
        val panRangeX = max(extraW * 0.5f, dstW * 0.45f)
        val panRangeY = max(extraH * 0.5f, dstH * 0.45f)

        val panX = offsetX * panRangeX
        val panY = offsetY * panRangeY

        val left = (dstW - drawW) / 2f + panX + shiftX
        val top = (dstH - drawH) / 2f + panY + shiftY
        outRect.set(left, top, left + drawW, top + drawH)
    }
}
