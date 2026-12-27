package com.depthclock.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.depthclock.wallpaper.model.DecorDepthLayer
import com.depthclock.wallpaper.model.DecorIconPreset
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.DecorationType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ultra-lightweight procedural renderer for lock/home screen decorations (20 vector icons,
 * imported transparent PNG stickers, and crisp system text/emoji badges).
 */
object DecorationRenderer {

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun drawLayer(
        canvas: Canvas,
        width: Int,
        height: Int,
        decorations: List<DecorationItem>,
        stickerBitmaps: Map<String, Bitmap>,
        layer: DecorDepthLayer,
        isHomeScreen: Boolean,
        parallaxShiftX: Float = 0f,
        parallaxShiftY: Float = 0f
    ) {
        if (decorations.isEmpty()) return
        for (item in decorations) {
            if (item.depthLayer != layer || !item.appliesTo(isHomeScreen)) continue
            drawItem(
                canvas = canvas,
                width = width,
                height = height,
                item = item,
                stickerBitmap = if (item.imageFileName.isNotEmpty()) stickerBitmaps[item.imageFileName] else null,
                parallaxDx = parallaxShiftX,
                parallaxDy = parallaxShiftY
            )
        }
    }

    fun drawItem(
        canvas: Canvas,
        width: Int,
        height: Int,
        item: DecorationItem,
        stickerBitmap: Bitmap?,
        parallaxDx: Float = 0f,
        parallaxDy: Float = 0f
    ) {
        val cx = width * item.posX + parallaxDx
        val cy = height * item.posY + parallaxDy
        val baseSize = width * 0.145f * item.sizeScale
        val alphaInt = (item.opacity * 255f).roundToInt().coerceIn(20, 255)

        canvas.save()
        canvas.translate(cx, cy)
        if (item.rotationDeg != 0f) {
            canvas.rotate(item.rotationDeg)
        }

        when (item.type) {
            DecorationType.ICON -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(item.colorArgb, alphaInt)
                    style = Paint.Style.FILL
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    if (item.shadowStrength > 0.01f) {
                        val sa = (item.shadowStrength * 165f).roundToInt()
                        setShadowLayer(baseSize * 0.16f * item.shadowStrength, 0f, baseSize * 0.06f, Color.argb(sa, 0, 0, 0))
                    }
                }
                drawPresetIcon(canvas, item.iconPreset, baseSize * 0.5f, paint)
            }

            DecorationType.PNG_STICKER -> {
                if (stickerBitmap != null && !stickerBitmap.isRecycled) {
                    val bmpW = stickerBitmap.width.toFloat().coerceAtLeast(1f)
                    val bmpH = stickerBitmap.height.toFloat().coerceAtLeast(1f)
                    val maxDim = maxOf(bmpW, bmpH)
                    val drawSize = width * 0.24f * item.sizeScale
                    val drawW = (bmpW / maxDim) * drawSize
                    val drawH = (bmpH / maxDim) * drawSize
                    val rect = RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
                    bitmapPaint.alpha = alphaInt
                    canvas.drawBitmap(stickerBitmap, null, rect, bitmapPaint)
                    bitmapPaint.alpha = 255
                }
            }

            DecorationType.TEXT_EMOJI -> {
                val label = item.text.trim()
                if (label.isNotEmpty()) {
                    val textSizePx = (width * 0.12f * item.sizeScale).coerceIn(14f, width * 0.45f)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        textSize = textSizePx
                        typeface = Typeface.create(Typeface.SANS_SERIF, 700, false)
                        textAlign = Paint.Align.CENTER
                        color = applyAlpha(item.colorArgb, alphaInt)
                        if (item.shadowStrength > 0.01f) {
                            val sa = (item.shadowStrength * 165f).roundToInt()
                            setShadowLayer(textSizePx * 0.16f * item.shadowStrength, 0f, textSizePx * 0.06f, Color.argb(sa, 0, 0, 0))
                        }
                    }
                    val fm = paint.fontMetrics
                    val baselineY = -(fm.ascent + fm.descent) / 2f
                    canvas.drawText(label, 0f, baselineY, paint)
                }
            }
        }

        canvas.restore()
    }

    /**
     * Renders any preset icon centered at (0,0) within radius `r`.
     * Shared identically between the Canvas live wallpaper and thumbnail chips in Compose!
     */
    fun drawPresetIcon(canvas: Canvas, preset: DecorIconPreset, r: Float, paint: Paint) {
        when (preset) {
            DecorIconPreset.SPARKLE -> {
                // Classic 4-point iOS/AI sparkle star + tiny twin glint
                val main = Path().apply {
                    moveTo(0f, -r)
                    quadTo(0f, 0f, r * 0.85f, 0f)
                    quadTo(0f, 0f, 0f, r)
                    quadTo(0f, 0f, -r * 0.85f, 0f)
                    quadTo(0f, 0f, 0f, -r)
                    close()
                }
                canvas.drawPath(main, paint)
                val miniR = r * 0.30f
                val mini = Path().apply {
                    val ox = r * 0.68f
                    val oy = -r * 0.62f
                    moveTo(ox, oy - miniR)
                    quadTo(ox, oy, ox + miniR, oy)
                    quadTo(ox, oy, ox, oy + miniR)
                    quadTo(ox, oy, ox - miniR, oy)
                    quadTo(ox, oy, ox, oy - miniR)
                    close()
                }
                canvas.drawPath(mini, paint)
            }

            DecorIconPreset.MOON -> {
                // Clean crescent moon using Bezier curves (works cleanly with hardware canvas)
                val moon = Path().apply {
                    moveTo(r * 0.25f, -r * 0.90f)
                    cubicTo(-r * 0.95f, -r * 0.80f, -r * 0.95f, r * 0.80f, r * 0.25f, r * 0.90f)
                    cubicTo(-r * 0.25f, r * 0.55f, -r * 0.25f, -r * 0.55f, r * 0.25f, -r * 0.90f)
                    close()
                }
                canvas.drawPath(moon, paint)
            }

            DecorIconPreset.STAR_FIVE -> {
                val p = Path()
                val inner = r * 0.43f
                for (i in 0 until 10) {
                    val angle = -PI / 2.0 + i * PI / 5.0
                    val rad = if (i % 2 == 0) r else inner
                    val x = (cos(angle) * rad).toFloat()
                    val y = (sin(angle) * rad).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                canvas.drawPath(p, paint)
            }

            DecorIconPreset.CLOUD -> {
                val cloud = Path().apply {
                    addRoundRect(RectF(-r * 0.85f, -r * 0.05f, r * 0.85f, r * 0.52f), r * 0.30f, r * 0.30f, Path.Direction.CW)
                }
                canvas.drawPath(cloud, paint)
                canvas.drawCircle(-r * 0.32f, -r * 0.06f, r * 0.42f, paint)
                canvas.drawCircle(r * 0.14f, -r * 0.22f, r * 0.48f, paint)
                canvas.drawCircle(r * 0.52f, r * 0.04f, r * 0.34f, paint)
            }

            DecorIconPreset.SUN -> {
                canvas.drawCircle(0f, 0f, r * 0.46f, paint)
                val rayPaint = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.13f
                }
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    canvas.drawLine(
                        (cos(a) * r * 0.68f).toFloat(),
                        (sin(a) * r * 0.68f).toFloat(),
                        (cos(a) * r * 0.96f).toFloat(),
                        (sin(a) * r * 0.96f).toFloat(),
                        rayPaint
                    )
                }
            }

            DecorIconPreset.SNOWFLAKE -> {
                val sp = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.11f
                }
                for (i in 0 until 6) {
                    val a = i * (PI / 3.0)
                    val ex = (cos(a) * r * 0.92f).toFloat()
                    val ey = (sin(a) * r * 0.92f).toFloat()
                    canvas.drawLine(0f, 0f, ex, ey, sp)
                    val mx = (cos(a) * r * 0.55f).toFloat()
                    val my = (sin(a) * r * 0.55f).toFloat()
                    val bLen = r * 0.28f
                    canvas.drawLine(mx, my, mx + (cos(a + 0.7) * bLen).toFloat(), my + (sin(a + 0.7) * bLen).toFloat(), sp)
                    canvas.drawLine(mx, my, mx + (cos(a - 0.7) * bLen).toFloat(), my + (sin(a - 0.7) * bLen).toFloat(), sp)
                }
            }

            DecorIconPreset.LEAF -> {
                val leaf = Path().apply {
                    moveTo(-r * 0.78f, r * 0.78f)
                    cubicTo(-r * 0.85f, -r * 0.25f, -r * 0.10f, -r * 0.90f, r * 0.82f, -r * 0.82f)
                    cubicTo(r * 0.90f, r * 0.10f, r * 0.25f, r * 0.85f, -r * 0.78f, r * 0.78f)
                    close()
                }
                canvas.drawPath(leaf, paint)
            }

            DecorIconPreset.FLOWER -> {
                for (i in 0 until 5) {
                    val a = -PI / 2.0 + i * (2.0 * PI / 5.0)
                    val px = (cos(a) * r * 0.48f).toFloat()
                    val py = (sin(a) * r * 0.48f).toFloat()
                    canvas.drawCircle(px, py, r * 0.34f, paint)
                }
                val centerPaint = Paint(paint).apply {
                    color = Color.argb(190, 255, 255, 255)
                    clearShadowLayer()
                }
                canvas.drawCircle(0f, 0f, r * 0.22f, centerPaint)
            }

            DecorIconPreset.BOLT -> {
                val bolt = Path().apply {
                    moveTo(r * 0.14f, -r * 0.95f)
                    lineTo(-r * 0.62f, r * 0.10f)
                    lineTo(-r * 0.04f, r * 0.10f)
                    lineTo(-r * 0.18f, r * 0.95f)
                    lineTo(r * 0.62f, -r * 0.14f)
                    lineTo(r * 0.02f, -r * 0.14f)
                    close()
                }
                canvas.drawPath(bolt, paint)
            }

            DecorIconPreset.HEART -> {
                val heart = Path().apply {
                    moveTo(0f, r * 0.86f)
                    cubicTo(-r * 1.15f, r * 0.20f, -r * 0.95f, -r * 0.92f, 0f, -r * 0.32f)
                    cubicTo(r * 0.95f, -r * 0.92f, r * 1.15f, r * 0.20f, 0f, r * 0.86f)
                    close()
                }
                canvas.drawPath(heart, paint)
            }

            DecorIconPreset.CROWN -> {
                val crown = Path().apply {
                    moveTo(-r * 0.86f, r * 0.62f)
                    lineTo(-r * 0.92f, -r * 0.42f)
                    lineTo(-r * 0.38f, r * 0.06f)
                    lineTo(0f, -r * 0.64f)
                    lineTo(r * 0.38f, r * 0.06f)
                    lineTo(r * 0.92f, -r * 0.42f)
                    lineTo(r * 0.86f, r * 0.62f)
                    close()
                }
                canvas.drawPath(crown, paint)
                canvas.drawRoundRect(RectF(-r * 0.86f, r * 0.48f, r * 0.86f, r * 0.68f), r * 0.08f, r * 0.08f, paint)
            }

            DecorIconPreset.BUTTERFLY -> {
                val leftTop = Path().apply {
                    moveTo(0f, -r * 0.05f)
                    cubicTo(-r * 0.30f, -r * 0.92f, -r * 1.05f, -r * 0.72f, -r * 0.88f, -r * 0.06f)
                    cubicTo(-r * 0.75f, r * 0.20f, -r * 0.28f, r * 0.14f, 0f, r * 0.06f)
                    close()
                }
                val rightTop = Path().apply {
                    moveTo(0f, -r * 0.05f)
                    cubicTo(r * 0.30f, -r * 0.92f, r * 1.05f, -r * 0.72f, r * 0.88f, -r * 0.06f)
                    cubicTo(r * 0.75f, r * 0.20f, r * 0.28f, r * 0.14f, 0f, r * 0.06f)
                    close()
                }
                canvas.drawPath(leftTop, paint)
                canvas.drawPath(rightTop, paint)
                canvas.drawCircle(-r * 0.42f, r * 0.36f, r * 0.34f, paint)
                canvas.drawCircle(r * 0.42f, r * 0.36f, r * 0.34f, paint)
            }

            DecorIconPreset.RIBBON -> {
                val leftBow = Path().apply {
                    moveTo(0f, 0f)
                    cubicTo(-r * 0.35f, -r * 0.68f, -r * 1.02f, -r * 0.42f, -r * 0.88f, r * 0.14f)
                    cubicTo(-r * 0.72f, r * 0.45f, -r * 0.24f, r * 0.28f, 0f, r * 0.06f)
                    close()
                }
                val rightBow = Path().apply {
                    moveTo(0f, 0f)
                    cubicTo(r * 0.35f, -r * 0.68f, r * 1.02f, -r * 0.42f, r * 0.88f, r * 0.14f)
                    cubicTo(r * 0.72f, r * 0.45f, r * 0.24f, r * 0.28f, 0f, r * 0.06f)
                    close()
                }
                val tails = Path().apply {
                    moveTo(-r * 0.12f, r * 0.06f)
                    lineTo(-r * 0.56f, r * 0.88f)
                    lineTo(-r * 0.22f, r * 0.72f)
                    lineTo(0f, r * 0.28f)
                    lineTo(r * 0.22f, r * 0.72f)
                    lineTo(r * 0.56f, r * 0.88f)
                    lineTo(r * 0.12f, r * 0.06f)
                    close()
                }
                canvas.drawPath(leftBow, paint)
                canvas.drawPath(rightBow, paint)
                canvas.drawPath(tails, paint)
                canvas.drawCircle(0f, r * 0.02f, r * 0.20f, paint)
            }

            DecorIconPreset.MUSIC_NOTE -> {
                val p = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.18f
                }
                canvas.drawLine(-r * 0.28f, r * 0.45f, -r * 0.28f, -r * 0.62f, p)
                canvas.drawLine(r * 0.52f, r * 0.25f, r * 0.52f, -r * 0.80f, p)
                canvas.drawLine(-r * 0.28f, -r * 0.62f, r * 0.52f, -r * 0.80f, p)
                canvas.drawOval(RectF(-r * 0.72f, r * 0.22f, -r * 0.18f, r * 0.68f), paint)
                canvas.drawOval(RectF(r * 0.08f, r * 0.02f, r * 0.62f, r * 0.48f), paint)
            }

            DecorIconPreset.TREE -> {
                // Stylized pine / Christmas tree silhouette!
                val t1 = Path().apply {
                    moveTo(0f, -r * 0.94f)
                    lineTo(-r * 0.50f, -r * 0.22f)
                    lineTo(r * 0.50f, -r * 0.22f)
                    close()
                }
                val t2 = Path().apply {
                    moveTo(0f, -r * 0.50f)
                    lineTo(-r * 0.68f, r * 0.22f)
                    lineTo(r * 0.68f, r * 0.22f)
                    close()
                }
                val t3 = Path().apply {
                    moveTo(0f, -r * 0.06f)
                    lineTo(-r * 0.84f, r * 0.66f)
                    lineTo(r * 0.84f, r * 0.66f)
                    close()
                }
                canvas.drawPath(t1, paint)
                canvas.drawPath(t2, paint)
                canvas.drawPath(t3, paint)
                canvas.drawRect(-r * 0.15f, r * 0.62f, r * 0.15f, r * 0.92f, paint)
            }

            DecorIconPreset.HALO_RING -> {
                val ring = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.12f
                }
                canvas.drawCircle(0f, 0f, r * 0.84f, ring)
            }

            DecorIconPreset.PAPER_PLANE -> {
                val plane = Path().apply {
                    moveTo(r * 0.90f, -r * 0.72f)
                    lineTo(-r * 0.90f, -r * 0.05f)
                    lineTo(-r * 0.12f, r * 0.22f)
                    lineTo(r * 0.20f, r * 0.86f)
                    close()
                }
                canvas.drawPath(plane, paint)
            }

            DecorIconPreset.CAMERA -> {
                val body = RectF(-r * 0.88f, -r * 0.42f, r * 0.88f, r * 0.64f)
                canvas.drawRoundRect(body, r * 0.22f, r * 0.22f, paint)
                val hump = Path().apply {
                    moveTo(-r * 0.38f, -r * 0.42f)
                    lineTo(-r * 0.22f, -r * 0.68f)
                    lineTo(r * 0.22f, -r * 0.68f)
                    lineTo(r * 0.38f, -r * 0.42f)
                    close()
                }
                canvas.drawPath(hump, paint)
                val lens = Paint(paint).apply {
                    color = Color.argb(190, 15, 23, 42)
                    clearShadowLayer()
                }
                canvas.drawCircle(0f, r * 0.12f, r * 0.34f, lens)
                val glass = Paint(paint).apply {
                    color = Color.argb(120, 255, 255, 255)
                    clearShadowLayer()
                }
                canvas.drawCircle(0f, r * 0.12f, r * 0.16f, glass)
            }

            DecorIconPreset.DIAMOND -> {
                val d = Path().apply {
                    moveTo(-r * 0.56f, -r * 0.62f)
                    lineTo(r * 0.56f, -r * 0.62f)
                    lineTo(r * 0.92f, -r * 0.14f)
                    lineTo(0f, r * 0.84f)
                    lineTo(-r * 0.92f, -r * 0.14f)
                    close()
                }
                canvas.drawPath(d, paint)
            }

            DecorIconPreset.COMPASS -> {
                val ring = Paint(paint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = r * 0.10f
                }
                canvas.drawCircle(0f, 0f, r * 0.84f, ring)
                val needle = Path().apply {
                    moveTo(r * 0.38f, -r * 0.38f)
                    lineTo(-r * 0.12f, -r * 0.12f)
                    lineTo(-r * 0.38f, r * 0.38f)
                    lineTo(r * 0.12f, r * 0.12f)
                    close()
                }
                canvas.drawPath(needle, paint)
            }
        }
    }

    private fun applyAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            min(255, maxOf(0, alpha)),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }
}
