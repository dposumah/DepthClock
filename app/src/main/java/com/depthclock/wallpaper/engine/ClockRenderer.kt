package com.depthclock.wallpaper.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.depthclock.wallpaper.model.ClockFillStyle
import com.depthclock.wallpaper.model.ClockFontFamily
import com.depthclock.wallpaper.model.ClockPreset
import com.depthclock.wallpaper.model.DateBackdropMode
import com.depthclock.wallpaper.model.DateFormatMode
import com.depthclock.wallpaper.model.DateTextAlign
import com.depthclock.wallpaper.model.WallpaperConfig
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Renders iOS & HyperOS inspired Lock/Home Screen clocks and completely independent
 * Day & Date overlays onto a Canvas. Supports system font families and imported .ttf/.otf fonts.
 */
object ClockRenderer {

    private val DAYS_ID = arrayOf(
        "Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"
    )
    private val DAYS_SHORT_ID = arrayOf(
        "Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"
    )
    private val MONTHS_SHORT_ID = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val MONTHS_FULL_ID = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )
    private val DAYS_SHORT_EN = arrayOf(
        "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"
    )
    private val MONTHS_SHORT_EN = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    data class TimeParts(
        val hourStr: String,
        val minuteStr: String,
        val amPm: String
    )

    data class DateAnchor(
        val x: Float,
        val y: Float,
        val sizePx: Float,
        val defaultAlign: Paint.Align,
        val defaultPill: Boolean
    )

    fun formatTimeParts(
        hour24: Int,
        minute: Int,
        use24HourFormat: Boolean,
        leadingZero: Boolean
    ): TimeParts {
        val displayHour = if (use24HourFormat) {
            hour24
        } else {
            val h = hour24 % 12
            if (h == 0) 12 else h
        }
        val hourStr = if (leadingZero) {
            displayHour.toString().padStart(2, '0')
        } else {
            displayHour.toString()
        }
        val minuteStr = minute.toString().padStart(2, '0')
        val amPm = if (use24HourFormat) "" else if (hour24 < 12) "AM" else "PM"
        return TimeParts(hourStr, minuteStr, amPm)
    }

    fun formatDate(
        dayOfWeek: Int, // Calendar.SUNDAY (1) .. Calendar.SATURDAY (7)
        dayOfMonth: Int,
        monthZeroBased: Int, // 0..11
        mode: DateFormatMode,
        year: Int = 2026
    ): String {
        val dowIdx = (dayOfWeek - 1).coerceIn(0, 6)
        val monIdx = monthZeroBased.coerceIn(0, 11)
        return when (mode) {
            DateFormatMode.FULL_ID -> "${DAYS_ID[dowIdx]}, $dayOfMonth ${MONTHS_SHORT_ID[monIdx]}"
            DateFormatMode.FULL_MONTH_ID -> "${DAYS_ID[dowIdx]}, $dayOfMonth ${MONTHS_FULL_ID[monIdx]}"
            DateFormatMode.DAY_ONLY_ID -> DAYS_ID[dowIdx]
            DateFormatMode.DATE_ONLY_ID -> "$dayOfMonth ${MONTHS_SHORT_ID[monIdx]} $year"
            DateFormatMode.SHORT_ID -> "${DAYS_SHORT_ID[dowIdx]} $dayOfMonth/${monIdx + 1}"
            DateFormatMode.FULL_EN -> "${DAYS_SHORT_EN[dowIdx]}, ${MONTHS_SHORT_EN[monIdx]} $dayOfMonth"
            DateFormatMode.HIDDEN -> ""
        }
    }

    fun formatEditorialDate(
        dayOfWeek: Int,
        dayOfMonth: Int,
        monthZeroBased: Int,
        mode: DateFormatMode,
        year: Int = 2026
    ): String {
        if (mode == DateFormatMode.HIDDEN) return ""
        val dowIdx = (dayOfWeek - 1).coerceIn(0, 6)
        val monIdx = monthZeroBased.coerceIn(0, 11)
        return when (mode) {
            DateFormatMode.FULL_ID, DateFormatMode.FULL_MONTH_ID ->
                "${DAYS_ID[dowIdx].uppercase()} · $dayOfMonth ${MONTHS_FULL_ID[monIdx].uppercase()}"
            DateFormatMode.DAY_ONLY_ID -> DAYS_ID[dowIdx].uppercase()
            DateFormatMode.DATE_ONLY_ID -> "$dayOfMonth ${MONTHS_FULL_ID[monIdx].uppercase()} $year"
            DateFormatMode.SHORT_ID -> "${DAYS_SHORT_ID[dowIdx].uppercase()} · $dayOfMonth/${monIdx + 1}"
            DateFormatMode.FULL_EN -> "${DAYS_SHORT_EN[dowIdx].uppercase()} · ${MONTHS_SHORT_EN[monIdx].uppercase()} $dayOfMonth"
            DateFormatMode.HIDDEN -> ""
        }
    }

    /**
     * Draws the clock digits and returns the computed anchor where Day/Date would sit
     * if anchored to the clock (when dateFreePosition == false).
     */
    fun drawClockOnly(
        canvas: Canvas,
        width: Int,
        height: Int,
        config: WallpaperConfig,
        calendar: Calendar,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface? = null,
        posXFraction: Float = config.clockPosX,
        posYFraction: Float = config.clockPosY,
        sizeScale: Float = config.clockSizeScale,
        parallaxDx: Float = 0f,
        parallaxDy: Float = 0f
    ): DateAnchor {
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val timeParts = formatTimeParts(hour24, minute, config.use24HourFormat, config.leadingZero)

        val cx = width * posXFraction + parallaxDx
        val cy = height * posYFraction + parallaxDy

        canvas.save()
        val anchor = when (config.clockPreset) {
            ClockPreset.IOS_CLASSIC -> drawIosClassic(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.IOS_TALL -> drawIosTall(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.IOS_EDITORIAL -> drawIosEditorial(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.IOS_GLASS -> drawIosGlass(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.HYPEROS_MAGAZINE -> drawHyperOsMagazine(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.HYPEROS_CLASSIC -> drawHyperOsWide(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.HYPEROS_MINIMAL -> drawHyperOsMinimal(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.PIXEL_DUO -> drawPixelDuo(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
            ClockPreset.NOTHING_DOT -> drawNothingDot(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor
            )
            ClockPreset.FLIP_RETRO -> drawFlipRetro(
                canvas, width, cx, cy, sizeScale, timeParts, config, primaryColor, secondaryColor, customClockTypeface
            )
        }
        canvas.restore()
        return anchor
    }

    /**
     * Draws Day & Date independently with its own font, weight, spacing, color, alignment,
     * backdrop pill, opacity, shadow, and optional free position.
     */
    fun drawDateOnly(
        canvas: Canvas,
        width: Int,
        height: Int,
        config: WallpaperConfig,
        calendar: Calendar,
        anchor: DateAnchor,
        clockPrimaryColor: Int,
        customDateTypeface: Typeface? = null,
        parallaxDx: Float = 0f,
        parallaxDy: Float = 0f
    ) {
        if (config.dateFormatMode == DateFormatMode.HIDDEN) return

        val dow = calendar.get(Calendar.DAY_OF_WEEK)
        val dom = calendar.get(Calendar.DAY_OF_MONTH)
        val mon = calendar.get(Calendar.MONTH)
        val year = calendar.get(Calendar.YEAR)

        val rawDate = if (config.clockPreset == ClockPreset.IOS_EDITORIAL && !config.dateFreePosition) {
            formatEditorialDate(dow, dom, mon, config.dateFormatMode, year)
        } else {
            formatDate(dow, dom, mon, config.dateFormatMode, year)
        }
        if (rawDate.isEmpty()) return

        val amPmSuffix = if (!config.use24HourFormat && config.clockPreset == ClockPreset.HYPEROS_CLASSIC) {
            val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
            val ap = if (hour24 < 12) "AM" else "PM"
            "  ·  $ap"
        } else {
            ""
        }

        val finalDate = (rawDate + amPmSuffix).let {
            if (config.dateUppercase) it.uppercase() else it
        }

        val useFree = config.dateFreePosition
        val drawX = if (useFree) width * config.datePosX + parallaxDx else anchor.x
        val drawY = if (useFree) height * config.datePosY + parallaxDy else anchor.y
        val baseSize = if (useFree) width * 0.052f else anchor.sizePx
        val sizePx = (baseSize * config.dateSizeScale).coerceIn(10f, width * 0.14f)

        val align = when {
            !useFree && config.dateTextAlign == DateTextAlign.CENTER && anchor.defaultAlign == Paint.Align.LEFT -> Paint.Align.LEFT
            else -> when (config.dateTextAlign) {
                DateTextAlign.LEFT -> Paint.Align.LEFT
                DateTextAlign.CENTER -> Paint.Align.CENTER
                DateTextAlign.RIGHT -> Paint.Align.RIGHT
            }
        }

        val usePill = when (config.dateBackdropMode) {
            DateBackdropMode.AUTO -> anchor.defaultPill
            DateBackdropMode.NONE -> false
            DateBackdropMode.GLASS_PILL -> true
        }

        val resolvedColor = if (config.dateUseCustomColor) config.dateColorArgb else clockPrimaryColor
        val dateTf = resolveTypeface(
            choice = config.dateFontFamily,
            presetDefaultFamily = "sans-serif",
            weight = config.dateWeight,
            customFileTypeface = customDateTypeface
        )

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = sizePx
            typeface = dateTf
            letterSpacing = config.dateLetterSpacing
            textAlign = align
            color = applyAlpha(resolvedColor, (config.dateOpacity * 255f).roundToInt().coerceIn(40, 255))
            if (config.dateShadowStrength > 0.01f) {
                val sa = (config.dateShadowStrength * 160f).roundToInt().coerceIn(0, 220)
                setShadowLayer(sizePx * 0.22f * config.dateShadowStrength, 0f, sizePx * 0.07f, Color.argb(sa, 0, 0, 0))
            }
        }

        if (usePill) {
            val textW = datePaint.measureText(finalDate)
            val fm = datePaint.fontMetrics
            val padX = sizePx * 0.72f
            val padY = sizePx * 0.34f
            val pillLeft = when (align) {
                Paint.Align.LEFT -> drawX - padX
                Paint.Align.RIGHT -> drawX - textW - padX
                else -> drawX - textW / 2f - padX
            }
            val pillRight = pillLeft + textW + padX * 2f
            val rect = RectF(
                pillLeft,
                drawY + fm.ascent - padY,
                pillRight,
                drawY + fm.descent + padY
            )
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((config.dateOpacity * 90f).roundToInt().coerceIn(30, 140), 15, 23, 42)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(resolvedColor, (config.dateOpacity * 95f).roundToInt().coerceIn(30, 140))
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
            val corner = rect.height() / 2f
            canvas.drawRoundRect(rect, corner, corner, pillPaint)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)
        }

        canvas.drawText(finalDate, drawX, drawY, datePaint)
    }

    private fun resolveTypeface(
        choice: ClockFontFamily,
        presetDefaultFamily: String,
        weight: Int,
        customFileTypeface: Typeface?
    ): Typeface {
        if (choice == ClockFontFamily.CUSTOM_FILE && customFileTypeface != null) {
            return Typeface.create(customFileTypeface, weight.coerceIn(100, 900), false)
        }
        val family = if (choice == ClockFontFamily.AUTO || choice == ClockFontFamily.CUSTOM_FILE) {
            presetDefaultFamily
        } else {
            choice.androidFamily ?: presetDefaultFamily
        }
        val base = Typeface.create(family, Typeface.NORMAL)
        return Typeface.create(base, weight.coerceIn(100, 900), false)
    }

    private fun configureTextPaint(
        paint: Paint,
        textSizePx: Float,
        typeface: Typeface,
        letterSpacing: Float,
        scaleX: Float,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        topY: Float,
        bottomY: Float,
        forceGlass: Boolean = false
    ) {
        paint.reset()
        paint.isAntiAlias = true
        paint.isSubpixelText = true
        paint.textSize = textSizePx
        paint.typeface = typeface
        paint.letterSpacing = letterSpacing
        paint.textScaleX = scaleX
        paint.textAlign = Paint.Align.CENTER

        val effectiveStyle = if (forceGlass && config.clockFillStyle == ClockFillStyle.SOLID) {
            ClockFillStyle.FROSTED_GLASS
        } else {
            config.clockFillStyle
        }

        val alphaInt = (config.clockOpacity * 255f).roundToInt().coerceIn(40, 255)

        if (config.clockShadowStrength > 0.01f) {
            val shadowAlpha = (config.clockShadowStrength * 145f).roundToInt().coerceIn(0, 200)
            val shadowRadius = textSizePx * 0.08f * config.clockShadowStrength
            val shadowDy = textSizePx * 0.025f
            paint.setShadowLayer(shadowRadius, 0f, shadowDy, Color.argb(shadowAlpha, 0, 0, 0))
        }

        when (effectiveStyle) {
            ClockFillStyle.SOLID -> {
                paint.style = Paint.Style.FILL
                paint.color = applyAlpha(primaryColor, alphaInt)
            }
            ClockFillStyle.FROSTED_GLASS -> {
                paint.style = Paint.Style.FILL
                val topColor = applyAlpha(primaryColor, (alphaInt * 0.86f).roundToInt())
                val botColor = applyAlpha(primaryColor, (alphaInt * 0.50f).roundToInt())
                paint.shader = LinearGradient(
                    0f, topY, 0f, bottomY,
                    topColor, botColor,
                    Shader.TileMode.CLAMP
                )
            }
            ClockFillStyle.GRADIENT -> {
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(
                    0f, topY, 0f, bottomY,
                    applyAlpha(primaryColor, alphaInt),
                    applyAlpha(secondaryColor, alphaInt),
                    Shader.TileMode.CLAMP
                )
            }
            ClockFillStyle.OUTLINE -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (textSizePx * 0.032f).coerceIn(2.5f, 10f)
                paint.strokeJoin = Paint.Join.ROUND
                paint.color = applyAlpha(primaryColor, alphaInt)
            }
        }
    }

    private fun drawGlassSpecularOverlay(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        basePaint: Paint,
        primaryColor: Int,
        topY: Float,
        bottomY: Float,
        opacity: Float
    ) {
        val strokePaint = Paint(basePaint).apply {
            shader = LinearGradient(
                0f, topY, 0f, bottomY,
                applyAlpha(Color.WHITE, (opacity * 155f).roundToInt()),
                applyAlpha(primaryColor, (opacity * 45f).roundToInt()),
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.STROKE
            strokeWidth = (basePaint.textSize * 0.014f).coerceIn(1.5f, 4.5f)
            clearShadowLayer()
        }
        canvas.drawText(text, x, baselineY, strokePaint)
    }

    private fun drawOpticalTimeLine(
        canvas: Canvas,
        cx: Float,
        baselineY: Float,
        timeParts: TimeParts,
        paint: Paint,
        withGlassRim: Boolean,
        primaryColor: Int,
        topY: Float,
        bottomY: Float,
        opacity: Float
    ) {
        val hStr = timeParts.hourStr
        val mStr = timeParts.minuteStr
        val colon = ":"

        val hW = paint.measureText(hStr)
        val cW = paint.measureText(colon)
        val mW = paint.measureText(mStr)
        val totalW = hW + cW + mW

        val startX = cx - totalW / 2f
        val prevAlign = paint.textAlign
        paint.textAlign = Paint.Align.LEFT

        val bounds = Rect()
        paint.getTextBounds("0", 0, 1, bounds)
        val colonLift = bounds.height() * 0.095f

        val hx = startX
        val colX = startX + hW
        val mx = startX + hW + cW

        canvas.drawText(hStr, hx, baselineY, paint)
        canvas.drawText(colon, colX, baselineY - colonLift, paint)
        canvas.drawText(mStr, mx, baselineY, paint)

        if (withGlassRim) {
            drawGlassSpecularOverlay(canvas, hStr, hx, baselineY, paint, primaryColor, topY, bottomY, opacity)
            drawGlassSpecularOverlay(canvas, colon, colX, baselineY - colonLift, paint, primaryColor, topY, bottomY, opacity)
            drawGlassSpecularOverlay(canvas, mStr, mx, baselineY, paint, primaryColor, topY, bottomY, opacity)
        }

        paint.textAlign = prevAlign
    }

    private fun drawIosClassic(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.275f * sizeScale
        val dateSize = clockSize * 0.195f
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif", config.clockWeight, customClockTypeface)

        val topY = cy - clockSize * 0.55f
        val bottomY = cy + clockSize * 0.45f
        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing - 0.025f, 0.96f,
            config, primaryColor, secondaryColor, topY, bottomY
        )

        val baselineY = cy + clockSize * 0.34f
        val glassRim = config.clockFillStyle == ClockFillStyle.FROSTED_GLASS
        drawOpticalTimeLine(canvas, cx, baselineY, timeParts, paint, glassRim, primaryColor, topY, bottomY, config.clockOpacity)

        val dateY = if (config.showDateAboveClock) baselineY - clockSize * 0.86f else baselineY + clockSize * 0.28f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    private fun drawIosEditorial(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.305f * sizeScale
        val dateSize = clockSize * 0.145f
        val tf = resolveTypeface(config.clockFontFamily, "serif", config.clockWeight, customClockTypeface)

        val topY = cy - clockSize * 0.58f
        val bottomY = cy + clockSize * 0.42f
        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing - 0.015f, 0.86f,
            config, primaryColor, secondaryColor, topY, bottomY
        )

        val baselineY = cy + clockSize * 0.34f
        val glassRim = config.clockFillStyle == ClockFillStyle.FROSTED_GLASS
        drawOpticalTimeLine(canvas, cx, baselineY, timeParts, paint, glassRim, primaryColor, topY, bottomY, config.clockOpacity)

        val dateY = if (config.showDateAboveClock) baselineY - clockSize * 0.88f else baselineY + clockSize * 0.26f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    private fun drawIosGlass(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.295f * sizeScale
        val dateSize = clockSize * 0.185f
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif", config.clockWeight.coerceAtLeast(600), customClockTypeface)

        val topY = cy - clockSize * 0.55f
        val bottomY = cy + clockSize * 0.45f
        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing - 0.02f, 0.95f,
            config, primaryColor, secondaryColor, topY, bottomY,
            forceGlass = true
        )

        val baselineY = cy + clockSize * 0.34f
        drawOpticalTimeLine(canvas, cx, baselineY, timeParts, paint, true, primaryColor, topY, bottomY, config.clockOpacity)

        val dateY = if (config.showDateAboveClock) baselineY - clockSize * 0.88f else baselineY + clockSize * 0.28f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = true)
    }

    private fun drawHyperOsMagazine(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.37f * sizeScale
        val dateSize = clockSize * 0.145f
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif-condensed", config.clockWeight.coerceAtLeast(600), customClockTypeface)

        val lineGap = clockSize * 0.83f
        val topBaseline = cy - lineGap * 0.12f
        val botBaseline = topBaseline + lineGap

        val topY = topBaseline - clockSize * 0.78f
        val bottomY = botBaseline + clockSize * 0.12f

        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing - 0.01f, 0.94f,
            config, primaryColor, secondaryColor, topY, bottomY
        )

        canvas.drawText(timeParts.hourStr, cx, topBaseline, paint)
        canvas.drawText(timeParts.minuteStr, cx, botBaseline, paint)

        if (config.clockFillStyle == ClockFillStyle.FROSTED_GLASS) {
            drawGlassSpecularOverlay(canvas, timeParts.hourStr, cx, topBaseline, paint, primaryColor, topY, bottomY, config.clockOpacity)
            drawGlassSpecularOverlay(canvas, timeParts.minuteStr, cx, botBaseline, paint, primaryColor, topY, bottomY, config.clockOpacity)
        }

        val dateY = if (config.showDateAboveClock) topBaseline - clockSize * 0.88f else botBaseline + clockSize * 0.24f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = true)
    }

    private fun drawHyperOsWide(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.265f * sizeScale
        val dateSize = clockSize * 0.20f
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif", config.clockWeight, customClockTypeface)

        val topY = cy - clockSize * 0.55f
        val bottomY = cy + clockSize * 0.45f
        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing + 0.02f, 1.07f,
            config, primaryColor, secondaryColor, topY, bottomY
        )

        val baselineY = cy + clockSize * 0.34f
        val glassRim = config.clockFillStyle == ClockFillStyle.FROSTED_GLASS
        drawOpticalTimeLine(canvas, cx, baselineY, timeParts, paint, glassRim, primaryColor, topY, bottomY, config.clockOpacity)

        val dateY = if (config.showDateAboveClock) baselineY - clockSize * 0.85f else baselineY + clockSize * 0.28f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    private fun drawHyperOsMinimal(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.25f * sizeScale
        val dateSize = clockSize * 0.21f
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif-condensed", config.clockWeight, customClockTypeface)

        val timeText = "${timeParts.hourStr}:${timeParts.minuteStr}"
        val topY = cy - clockSize * 0.50f
        val bottomY = cy + clockSize * 0.45f

        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing + 0.01f, 0.96f,
            config, primaryColor, secondaryColor, topY, bottomY
        )
        paint.textAlign = Paint.Align.LEFT

        val textW = paint.measureText(timeText)
        val barWidth = (clockSize * 0.055f).coerceIn(5f, 14f)
        val gap = clockSize * 0.14f
        val blockW = barWidth + gap + textW
        val blockLeft = cx - blockW / 2f
        val textLeft = blockLeft + barWidth + gap

        val baselineY = cy + clockSize * 0.30f

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, topY, 0f, bottomY,
                applyAlpha(primaryColor, (config.clockOpacity * 240f).roundToInt()),
                applyAlpha(secondaryColor, (config.clockOpacity * 200f).roundToInt()),
                Shader.TileMode.CLAMP
            )
        }
        val barRect = RectF(
            blockLeft,
            baselineY - clockSize * 0.80f,
            blockLeft + barWidth,
            baselineY + clockSize * 0.08f
        )
        canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, barPaint)

        canvas.drawText(timeText, textLeft, baselineY, paint)
        if (config.clockFillStyle == ClockFillStyle.FROSTED_GLASS) {
            drawGlassSpecularOverlay(canvas, timeText, textLeft, baselineY, paint, primaryColor, topY, bottomY, config.clockOpacity)
        }

        val dateY = if (config.showDateAboveClock) baselineY - clockSize * 0.88f else baselineY + clockSize * 0.28f
        return DateAnchor(textLeft, dateY, dateSize, Paint.Align.LEFT, defaultPill = false)
    }

    /**
     * iOS 26 style tall & narrow stretched digits — maximizes dramatic Depth overlap behind hair/subjects.
     */
    private fun drawIosTall(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.44f * sizeScale
        val dateSize = width * 0.052f * sizeScale
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif-condensed", config.clockWeight, customClockTypeface)

        val topY = cy - clockSize * 0.62f
        val bottomY = cy + clockSize * 0.42f
        val paint = Paint()
        configureTextPaint(
            paint, clockSize, tf,
            config.clockLetterSpacing - 0.03f, 0.56f,
            config, primaryColor, secondaryColor, topY, bottomY
        )

        val baselineY = cy + clockSize * 0.34f
        val glassRim = config.clockFillStyle == ClockFillStyle.FROSTED_GLASS
        drawOpticalTimeLine(canvas, cx, baselineY, timeParts, paint, glassRim, primaryColor, topY, bottomY, config.clockOpacity)

        val dateY = if (config.showDateAboveClock) baselineY - clockSize * 0.82f else baselineY + width * 0.075f * sizeScale
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    /**
     * Google Pixel / Android 15-16 inspired two-tone stacked clock (HH in primary, mm in secondary).
     */
    private fun drawPixelDuo(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val clockSize = width * 0.365f * sizeScale
        val dateSize = width * 0.052f * sizeScale
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif", config.clockWeight.coerceAtLeast(700), customClockTypeface)

        val lineGap = clockSize * 0.84f
        val topBaseline = cy - lineGap * 0.14f
        val botBaseline = topBaseline + lineGap

        val hourTop = topBaseline - clockSize * 0.78f
        val hourBot = topBaseline + clockSize * 0.08f
        val minTop = botBaseline - clockSize * 0.78f
        val minBot = botBaseline + clockSize * 0.08f

        val hourPaint = Paint()
        configureTextPaint(
            hourPaint, clockSize, tf,
            config.clockLetterSpacing - 0.02f, 0.98f,
            config, primaryColor, secondaryColor, hourTop, hourBot
        )
        val minPaint = Paint()
        configureTextPaint(
            minPaint, clockSize, tf,
            config.clockLetterSpacing - 0.02f, 0.98f,
            config, secondaryColor, primaryColor, minTop, minBot
        )

        canvas.drawText(timeParts.hourStr, cx, topBaseline, hourPaint)
        canvas.drawText(timeParts.minuteStr, cx, botBaseline, minPaint)

        if (config.clockFillStyle == ClockFillStyle.FROSTED_GLASS) {
            drawGlassSpecularOverlay(canvas, timeParts.hourStr, cx, topBaseline, hourPaint, primaryColor, hourTop, hourBot, config.clockOpacity)
            drawGlassSpecularOverlay(canvas, timeParts.minuteStr, cx, botBaseline, minPaint, secondaryColor, minTop, minBot, config.clockOpacity)
        }

        val dateY = if (config.showDateAboveClock) topBaseline - clockSize * 0.88f else botBaseline + clockSize * 0.24f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    /**
     * Nothing OS inspired procedural 5x7 LED dot-matrix clock (zero extra font bloat, razor-sharp on AMOLED).
     */
    private fun drawNothingDot(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ): DateAnchor {
        val text = "${timeParts.hourStr}:${timeParts.minuteStr}"
        val dotSpacing = (width * 0.032f * sizeScale).coerceIn(5f, 44f)
        val dotRadius = dotSpacing * 0.39f
        val charGap = dotSpacing * 1.15f
        val colonCols = 1
        val digitCols = 5

        val totalColsWidth = text.fold(0f) { acc, ch ->
            val cols = if (ch == ':') colonCols else digitCols
            acc + cols * dotSpacing
        } + (text.length - 1).coerceAtLeast(0) * charGap

        val totalHeight = 7 * dotSpacing
        val startX = cx - totalColsWidth / 2f + dotSpacing / 2f
        val startY = cy - totalHeight / 2f + dotSpacing / 2f

        val alphaInt = (config.clockOpacity * 255f).roundToInt().coerceIn(45, 255)
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (config.clockFillStyle == ClockFillStyle.OUTLINE) {
                style = Paint.Style.STROKE
                strokeWidth = (dotRadius * 0.45f).coerceIn(1.2f, 4f)
            } else {
                style = Paint.Style.FILL
            }
            if (config.clockFillStyle == ClockFillStyle.GRADIENT) {
                shader = LinearGradient(
                    0f, startY - dotRadius, 0f, startY + totalHeight,
                    applyAlpha(primaryColor, alphaInt),
                    applyAlpha(secondaryColor, alphaInt),
                    Shader.TileMode.CLAMP
                )
            } else {
                color = applyAlpha(primaryColor, alphaInt)
            }
            if (config.clockShadowStrength > 0.01f) {
                val sa = (config.clockShadowStrength * 150f).roundToInt().coerceIn(0, 200)
                setShadowLayer(dotSpacing * 0.45f * config.clockShadowStrength, 0f, dotSpacing * 0.12f, Color.argb(sa, 0, 0, 0))
            }
        }
        val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(primaryColor, (alphaInt * 0.11f).roundToInt())
            style = Paint.Style.FILL
        }

        var cursorX = startX
        for (ch in text) {
            val pattern = DOT_MATRIX_5X7[ch] ?: DOT_MATRIX_5X7['0']!!
            val cols = pattern[0].length
            for (r in 0 until 7) {
                val rowStr = pattern[r]
                val dy = startY + r * dotSpacing
                for (c in 0 until cols) {
                    val dx = cursorX + c * dotSpacing
                    if (rowStr[c] == '#') {
                        canvas.drawCircle(dx, dy, dotRadius, activePaint)
                    } else if (config.clockFillStyle != ClockFillStyle.OUTLINE) {
                        canvas.drawCircle(dx, dy, dotRadius * 0.55f, ghostPaint)
                    }
                }
            }
            cursorX += cols * dotSpacing + charGap
        }

        val dateSize = width * 0.048f * sizeScale
        val dateY = if (config.showDateAboveClock) startY - dotSpacing * 1.45f else startY + totalHeight + dotSpacing * 0.65f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    /**
     * Retro mechanical split-flip clock cards for hours and minutes.
     */
    private fun drawFlipRetro(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        sizeScale: Float,
        timeParts: TimeParts,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int,
        customClockTypeface: Typeface?
    ): DateAnchor {
        val cardW = width * 0.36f * sizeScale
        val cardH = cardW * 0.96f
        val gap = width * 0.036f * sizeScale
        val corner = cardW * 0.14f

        val leftRect = RectF(cx - gap / 2f - cardW, cy - cardH / 2f, cx - gap / 2f, cy + cardH / 2f)
        val rightRect = RectF(cx + gap / 2f, cy - cardH / 2f, cx + gap / 2f + cardW, cy + cardH / 2f)

        val cardAlpha = (config.clockOpacity * 215f).roundToInt().coerceIn(70, 235)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, leftRect.top, 0f, leftRect.bottom,
                Color.argb(cardAlpha, 30, 38, 54),
                Color.argb(cardAlpha, 12, 16, 24),
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
            if (config.clockShadowStrength > 0.01f) {
                val sa = (config.clockShadowStrength * 165f).roundToInt().coerceIn(0, 220)
                setShadowLayer(cardW * 0.08f * config.clockShadowStrength, 0f, cardH * 0.04f, Color.argb(sa, 0, 0, 0))
            }
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(primaryColor, (config.clockOpacity * 90f).roundToInt().coerceIn(24, 120))
            style = Paint.Style.STROKE
            strokeWidth = (cardW * 0.012f).coerceIn(1.5f, 3.5f)
        }
        val hingePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((config.clockOpacity * 215f).roundToInt(), 2, 4, 8)
            style = Paint.Style.STROKE
            strokeWidth = (cardH * 0.022f).coerceIn(2.5f, 7f)
        }

        val clockSize = cardH * 0.68f
        val tf = resolveTypeface(config.clockFontFamily, "sans-serif-condensed", config.clockWeight.coerceAtLeast(700), customClockTypeface)
        val textPaint = Paint()
        configureTextPaint(
            textPaint, clockSize, tf,
            config.clockLetterSpacing - 0.01f, 0.96f,
            config, primaryColor, secondaryColor, leftRect.top, leftRect.bottom
        )
        val fm = textPaint.fontMetrics
        val baselineY = cy - (fm.ascent + fm.descent) / 2f

        listOf(leftRect to timeParts.hourStr, rightRect to timeParts.minuteStr).forEach { (rect, digits) ->
            canvas.drawRoundRect(rect, corner, corner, bgPaint)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)
            canvas.drawText(digits, rect.centerX(), baselineY, textPaint)
            canvas.drawLine(rect.left + 2f, cy, rect.right - 2f, cy, hingePaint)
        }

        val dateSize = width * 0.048f * sizeScale
        val dateY = if (config.showDateAboveClock) leftRect.top - cardH * 0.16f else leftRect.bottom + cardH * 0.24f
        return DateAnchor(cx, dateY, dateSize, Paint.Align.CENTER, defaultPill = false)
    }

    private val DOT_MATRIX_5X7: Map<Char, Array<String>> = mapOf(
        '0' to arrayOf(".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."),
        '1' to arrayOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to arrayOf(".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####"),
        '3' to arrayOf("####.", "....#", "....#", ".###.", "....#", "....#", "####."),
        '4' to arrayOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
        '5' to arrayOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to arrayOf(".###.", "#....", "####.", "#...#", "#...#", "#...#", ".###."),
        '7' to arrayOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
        '8' to arrayOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to arrayOf(".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."),
        ':' to arrayOf(".", ".", "#", ".", "#", ".", ".")
    )

    private fun applyAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }
}
