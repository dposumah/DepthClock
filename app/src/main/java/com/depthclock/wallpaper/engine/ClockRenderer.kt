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
import com.depthclock.wallpaper.model.ClockPreset
import com.depthclock.wallpaper.model.DateFormatMode
import com.depthclock.wallpaper.model.WallpaperConfig
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Renders authentic iOS & HyperOS inspired Lock Screen clocks onto a Canvas.
 * Uses hardware-friendly Paint configurations with zero allocations in hot loops where possible.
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
        mode: DateFormatMode
    ): String {
        val dowIdx = (dayOfWeek - 1).coerceIn(0, 6)
        val monIdx = monthZeroBased.coerceIn(0, 11)
        return when (mode) {
            DateFormatMode.FULL_ID -> "${DAYS_ID[dowIdx]}, $dayOfMonth ${MONTHS_SHORT_ID[monIdx]}"
            DateFormatMode.SHORT_ID -> "${DAYS_SHORT_ID[dowIdx]} $dayOfMonth/${monIdx + 1}"
            DateFormatMode.FULL_EN -> "${DAYS_SHORT_EN[dowIdx]}, ${MONTHS_SHORT_EN[monIdx]} $dayOfMonth"
            DateFormatMode.HIDDEN -> ""
        }
    }

    fun formatEditorialDate(
        dayOfWeek: Int,
        dayOfMonth: Int,
        monthZeroBased: Int,
        mode: DateFormatMode
    ): String {
        if (mode == DateFormatMode.HIDDEN) return ""
        val dowIdx = (dayOfWeek - 1).coerceIn(0, 6)
        val monIdx = monthZeroBased.coerceIn(0, 11)
        return when (mode) {
            DateFormatMode.FULL_ID -> "${DAYS_ID[dowIdx].uppercase()} · $dayOfMonth ${MONTHS_FULL_ID[monIdx].uppercase()}"
            DateFormatMode.SHORT_ID -> "${DAYS_SHORT_ID[dowIdx].uppercase()} · $dayOfMonth/${monIdx + 1}"
            DateFormatMode.FULL_EN -> "${DAYS_SHORT_EN[dowIdx].uppercase()} · ${MONTHS_SHORT_EN[monIdx].uppercase()} $dayOfMonth"
            DateFormatMode.HIDDEN -> ""
        }
    }

    fun drawClock(
        canvas: Canvas,
        width: Int,
        height: Int,
        config: WallpaperConfig,
        calendar: Calendar,
        primaryColor: Int,
        secondaryColor: Int,
        parallaxDx: Float = 0f,
        parallaxDy: Float = 0f
    ) {
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val dow = calendar.get(Calendar.DAY_OF_WEEK)
        val dom = calendar.get(Calendar.DAY_OF_MONTH)
        val mon = calendar.get(Calendar.MONTH)

        val timeParts = formatTimeParts(hour24, minute, config.use24HourFormat, config.leadingZero)
        val dateStr = if (config.clockPreset == ClockPreset.IOS_EDITORIAL) {
            formatEditorialDate(dow, dom, mon, config.dateFormatMode)
        } else {
            formatDate(dow, dom, mon, config.dateFormatMode)
        }

        val cx = width * config.clockPosX + parallaxDx
        val cy = height * config.clockPosY + parallaxDy

        canvas.save()
        when (config.clockPreset) {
            ClockPreset.IOS_CLASSIC -> drawIosClassic(
                canvas, width, cx, cy, timeParts, dateStr, config, primaryColor, secondaryColor
            )
            ClockPreset.IOS_EDITORIAL -> drawIosEditorial(
                canvas, width, cx, cy, timeParts, dateStr, config, primaryColor, secondaryColor
            )
            ClockPreset.IOS_GLASS -> drawIosGlass(
                canvas, width, cx, cy, timeParts, dateStr, config, primaryColor, secondaryColor
            )
            ClockPreset.HYPEROS_MAGAZINE -> drawHyperOsMagazine(
                canvas, width, cx, cy, timeParts, dateStr, config, primaryColor, secondaryColor
            )
            ClockPreset.HYPEROS_CLASSIC -> drawHyperOsWide(
                canvas, width, cx, cy, timeParts, dateStr, config, primaryColor, secondaryColor
            )
            ClockPreset.HYPEROS_MINIMAL -> drawHyperOsMinimal(
                canvas, width, cx, cy, timeParts, dateStr, config, primaryColor, secondaryColor
            )
        }
        canvas.restore()
    }

    private fun buildTypeface(family: String?, weight: Int): Typeface {
        val base = if (family == null) Typeface.SANS_SERIF else Typeface.create(family, Typeface.NORMAL)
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

    /**
     * Draws HH:mm with optical iOS colon elevation (colon centered between digit cap-height).
     */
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

    private fun drawDateLine(
        canvas: Canvas,
        cx: Float,
        y: Float,
        dateStr: String,
        sizePx: Float,
        typeface: Typeface,
        letterSpacing: Float,
        primaryColor: Int,
        config: WallpaperConfig,
        align: Paint.Align = Paint.Align.CENTER,
        pillBackdrop: Boolean = false
    ) {
        if (dateStr.isEmpty()) return
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = sizePx
            this.typeface = typeface
            this.letterSpacing = letterSpacing
            textAlign = align
            color = applyAlpha(primaryColor, (config.clockOpacity * 235f).roundToInt().coerceIn(60, 255))
            if (config.clockShadowStrength > 0.01f) {
                val sa = (config.clockShadowStrength * 130f).roundToInt()
                setShadowLayer(sizePx * 0.18f, 0f, sizePx * 0.06f, Color.argb(sa, 0, 0, 0))
            }
        }

        if (pillBackdrop) {
            val textW = datePaint.measureText(dateStr)
            val fm = datePaint.fontMetrics
            val padX = sizePx * 0.72f
            val padY = sizePx * 0.32f
            val rect = RectF(
                cx - textW / 2f - padX,
                y + fm.ascent - padY,
                cx + textW / 2f + padX,
                y + fm.descent + padY
            )
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(65, 15, 23, 42)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(primaryColor, 70)
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
            val corner = rect.height() / 2f
            canvas.drawRoundRect(rect, corner, corner, pillPaint)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)
        }

        canvas.drawText(dateStr, cx, y, datePaint)
    }

    private fun drawIosClassic(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        timeParts: TimeParts,
        dateStr: String,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ) {
        val clockSize = width * 0.275f * config.clockSizeScale
        val dateSize = clockSize * 0.195f
        val tf = buildTypeface("sans-serif", config.clockWeight)
        val dateTf = buildTypeface("sans-serif", 500)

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

        val dateY = if (config.showDateAboveClock) {
            baselineY - clockSize * 0.86f
        } else {
            baselineY + clockSize * 0.28f
        }
        drawDateLine(canvas, cx, dateY, dateStr, dateSize, dateTf, 0.01f, primaryColor, config)
    }

    private fun drawIosEditorial(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        timeParts: TimeParts,
        dateStr: String,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ) {
        val clockSize = width * 0.305f * config.clockSizeScale
        val dateSize = clockSize * 0.145f
        val tf = buildTypeface("serif", config.clockWeight)
        val dateTf = buildTypeface("sans-serif", 600)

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

        val dateY = if (config.showDateAboveClock) {
            baselineY - clockSize * 0.88f
        } else {
            baselineY + clockSize * 0.26f
        }
        drawDateLine(canvas, cx, dateY, dateStr, dateSize, dateTf, 0.14f, primaryColor, config)
    }

    private fun drawIosGlass(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        timeParts: TimeParts,
        dateStr: String,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ) {
        val clockSize = width * 0.295f * config.clockSizeScale
        val dateSize = clockSize * 0.185f
        val tf = buildTypeface("sans-serif", config.clockWeight.coerceAtLeast(600))
        val dateTf = buildTypeface("sans-serif", 500)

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

        val dateY = if (config.showDateAboveClock) {
            baselineY - clockSize * 0.88f
        } else {
            baselineY + clockSize * 0.28f
        }
        drawDateLine(canvas, cx, dateY, dateStr, dateSize, dateTf, 0.03f, primaryColor, config, pillBackdrop = true)
    }

    private fun drawHyperOsMagazine(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        timeParts: TimeParts,
        dateStr: String,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ) {
        // Iconic HyperOS Giant Stacked 2-line clock!
        val clockSize = width * 0.37f * config.clockSizeScale
        val dateSize = clockSize * 0.145f
        val tf = buildTypeface("sans-serif-condensed", config.clockWeight.coerceAtLeast(600))
        val dateTf = buildTypeface("sans-serif", 600)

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

        val dateY = if (config.showDateAboveClock) {
            topBaseline - clockSize * 0.88f
        } else {
            botBaseline + clockSize * 0.24f
        }
        drawDateLine(canvas, cx, dateY, dateStr, dateSize, dateTf, 0.08f, primaryColor, config, pillBackdrop = true)
    }

    private fun drawHyperOsWide(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        timeParts: TimeParts,
        dateStr: String,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ) {
        val clockSize = width * 0.265f * config.clockSizeScale
        val dateSize = clockSize * 0.20f
        val tf = buildTypeface("sans-serif", config.clockWeight)
        val dateTf = buildTypeface("sans-serif", 500)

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

        val formattedDate = if (timeParts.amPm.isNotEmpty() && dateStr.isNotEmpty()) {
            "$dateStr  ·  ${timeParts.amPm}"
        } else {
            dateStr
        }
        val dateY = if (config.showDateAboveClock) {
            baselineY - clockSize * 0.85f
        } else {
            baselineY + clockSize * 0.28f
        }
        drawDateLine(canvas, cx, dateY, formattedDate, dateSize, dateTf, 0.05f, primaryColor, config)
    }

    private fun drawHyperOsMinimal(
        canvas: Canvas,
        width: Int,
        cx: Float,
        cy: Float,
        timeParts: TimeParts,
        dateStr: String,
        config: WallpaperConfig,
        primaryColor: Int,
        secondaryColor: Int
    ) {
        val clockSize = width * 0.25f * config.clockSizeScale
        val dateSize = clockSize * 0.21f
        val tf = buildTypeface("sans-serif-condensed", config.clockWeight)
        val dateTf = buildTypeface("sans-serif", 600)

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

        // Vertical accent bar ala HyperOS Editorial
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

        if (dateStr.isNotEmpty()) {
            val dateY = if (config.showDateAboveClock) {
                baselineY - clockSize * 0.88f
            } else {
                baselineY + clockSize * 0.28f
            }
            drawDateLine(
                canvas, textLeft, dateY, dateStr.uppercase(),
                dateSize, dateTf, 0.10f, primaryColor, config,
                align = Paint.Align.LEFT
            )
        }
    }

    private fun applyAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }
}
