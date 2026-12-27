package com.depthclock.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.depthclock.wallpaper.model.WallpaperSource
import kotlin.random.Random

/**
 * Procedurally renders crisp, AMOLED-optimized depth wallpaper pairs (background + foreground cutout)
 * at zero APK asset bloat so users can test Depth Mode immediately upon opening the app.
 */
object DemoWallpaperGenerator {

    data class DemoWallpaperPair(
        val background: Bitmap,
        val foreground: Bitmap
    )

    fun generate(
        source: WallpaperSource,
        width: Int = 1080,
        height: Int = 2340
    ): DemoWallpaperPair {
        val w = width.coerceIn(540, 1200)
        val h = height.coerceIn(960, 2600)
        return when (source) {
            WallpaperSource.DEMO_MOUNTAIN -> generateAlpineTwilight(w, h)
            WallpaperSource.DEMO_SUNSET_ARCH -> generateGoldenDuneArch(w, h)
            WallpaperSource.DEMO_NEON_CITY -> generateAmoledMidnightSpire(w, h)
            WallpaperSource.USER_PHOTO -> generateAlpineTwilight(w, h)
        }
    }

    private fun generateAlpineTwilight(w: Int, h: Int): DemoWallpaperPair {
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val fg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bgCanvas = Canvas(bg)
        val fgCanvas = Canvas(fg)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Deep twilight sky gradient
        paint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.72f,
            intArrayOf(
                Color.parseColor("#070B19"),
                Color.parseColor("#112240"),
                Color.parseColor("#243B6B"),
                Color.parseColor("#6D597A"),
                Color.parseColor("#D48C70")
            ),
            floatArrayOf(0f, 0.28f, 0.56f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        // Subtle atmospheric horizon glow
        paint.shader = RadialGradient(
            w * 0.52f, h * 0.42f, w * 0.72f,
            intArrayOf(
                Color.argb(120, 125, 211, 252),
                Color.argb(40, 167, 139, 250),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawCircle(w * 0.52f, h * 0.42f, w * 0.72f, paint)
        paint.shader = null

        // Crisp starfield in upper sky
        val rng = Random(2323)
        for (i in 0 until 85) {
            val sx = rng.nextFloat() * w
            val sy = rng.nextFloat() * h * 0.36f
            val r = 0.8f + rng.nextFloat() * 1.9f
            paint.color = Color.argb((90 + rng.nextInt(150)), 240, 248, 255)
            bgCanvas.drawCircle(sx, sy, r, paint)
        }

        // Distant mountain range (behind the clock)
        val farRange = Path().apply {
            moveTo(0f, h * 0.58f)
            lineTo(w * 0.18f, h * 0.43f)
            lineTo(w * 0.37f, h * 0.52f)
            lineTo(w * 0.68f, h * 0.41f)
            lineTo(w * 0.88f, h * 0.49f)
            lineTo(w.toFloat(), h * 0.44f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(0f, h.toFloat())
            close()
        }
        paint.shader = LinearGradient(
            0f, h * 0.41f, 0f, h * 0.85f,
            Color.parseColor("#1B2A4A"),
            Color.parseColor("#0B1120"),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawPath(farRange, paint)
        paint.shader = null

        // Foreground Hero Peak (drawn on BOTH bg and fg cutout so it cleanly overlaps the clock!)
        val drawHeroPeak: (Canvas) -> Unit = { c ->
            val heroPath = Path().apply {
                moveTo(-w * 0.08f, h.toFloat())
                lineTo(w * 0.16f, h * 0.56f)
                lineTo(w * 0.28f, h * 0.50f)
                lineTo(w * 0.42f, h * 0.36f)
                lineTo(w * 0.51f, h * 0.268f) // Sharp apex overlapping clock bottom!
                lineTo(w * 0.61f, h * 0.38f)
                lineTo(w * 0.74f, h * 0.46f)
                lineTo(w * 0.89f, h * 0.58f)
                lineTo(w * 1.08f, h.toFloat())
                close()
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = LinearGradient(
                w * 0.51f, h * 0.26f, w * 0.51f, h.toFloat(),
                intArrayOf(
                    Color.parseColor("#1E293B"),
                    Color.parseColor("#0F172A"),
                    Color.parseColor("#050811")
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(heroPath, p)
            p.shader = null

            // Moonlit snow/ice right ridge highlight
            val litFacet = Path().apply {
                moveTo(w * 0.51f, h * 0.268f)
                lineTo(w * 0.61f, h * 0.38f)
                lineTo(w * 0.74f, h * 0.46f)
                lineTo(w * 0.62f, h * 0.56f)
                lineTo(w * 0.54f, h * 0.43f)
                lineTo(w * 0.48f, h * 0.46f)
                close()
            }
            p.shader = LinearGradient(
                w * 0.51f, h * 0.27f, w * 0.68f, h * 0.55f,
                Color.argb(190, 186, 230, 253),
                Color.argb(15, 56, 189, 248),
                Shader.TileMode.CLAMP
            )
            c.drawPath(litFacet, p)
            p.shader = null

            // Left crisp rim light
            val leftRim = Path().apply {
                moveTo(w * 0.51f, h * 0.268f)
                lineTo(w * 0.42f, h * 0.36f)
                lineTo(w * 0.465f, h * 0.38f)
                close()
            }
            p.color = Color.argb(115, 248, 250, 252)
            c.drawPath(leftRim, p)
        }

        drawHeroPeak(bgCanvas)
        drawHeroPeak(fgCanvas)

        return DemoWallpaperPair(bg, fg)
    }

    private fun generateGoldenDuneArch(w: Int, h: Int): DemoWallpaperPair {
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val fg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bgCanvas = Canvas(bg)
        val fgCanvas = Canvas(fg)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Warm sunset desert sky
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.parseColor("#1A132F"),
                Color.parseColor("#4A2545"),
                Color.parseColor("#B5485D"),
                Color.parseColor("#E88D67"),
                Color.parseColor("#F5C396")
            ),
            floatArrayOf(0f, 0.22f, 0.46f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        // Warm glowing sun behind the rock spire
        paint.shader = RadialGradient(
            w * 0.5f, h * 0.44f, w * 0.42f,
            intArrayOf(
                Color.argb(230, 255, 241, 208),
                Color.argb(110, 251, 146, 60),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawCircle(w * 0.5f, h * 0.44f, w * 0.42f, paint)
        paint.shader = null

        // Background dunes
        val backDune = Path().apply {
            moveTo(0f, h * 0.62f)
            quadTo(w * 0.28f, h * 0.54f, w * 0.58f, h * 0.60f)
            quadTo(w * 0.82f, h * 0.64f, w.toFloat(), h * 0.56f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(0f, h.toFloat())
            close()
        }
        paint.color = Color.parseColor("#6E2C3E")
        bgCanvas.drawPath(backDune, paint)

        // Hero desert monolith / dome foreground overlapping clock
        val drawMonolith: (Canvas) -> Unit = { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val spire = Path().apply {
                moveTo(0f, h.toFloat())
                lineTo(0f, h * 0.70f)
                quadTo(w * 0.25f, h * 0.64f, w * 0.36f, h * 0.48f)
                quadTo(w * 0.44f, h * 0.30f, w * 0.50f, h * 0.272f)
                quadTo(w * 0.58f, h * 0.31f, w * 0.65f, h * 0.49f)
                quadTo(w * 0.78f, h * 0.64f, w.toFloat(), h * 0.68f)
                lineTo(w.toFloat(), h.toFloat())
                close()
            }
            p.shader = LinearGradient(
                0f, h * 0.27f, 0f, h.toFloat(),
                intArrayOf(
                    Color.parseColor("#3B1929"),
                    Color.parseColor("#210E18"),
                    Color.parseColor("#0D060A")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(spire, p)
            p.shader = null

            // Golden rim highlight along top crest
            val rim = Path().apply {
                moveTo(w * 0.41f, h * 0.38f)
                quadTo(w * 0.47f, h * 0.285f, w * 0.50f, h * 0.272f)
                quadTo(w * 0.54f, h * 0.295f, w * 0.58f, h * 0.38f)
                quadTo(w * 0.52f, h * 0.32f, w * 0.50f, h * 0.30f)
                quadTo(w * 0.46f, h * 0.32f, w * 0.41f, h * 0.38f)
                close()
            }
            p.color = Color.argb(145, 253, 186, 116)
            c.drawPath(rim, p)
        }

        drawMonolith(bgCanvas)
        drawMonolith(fgCanvas)

        return DemoWallpaperPair(bg, fg)
    }

    private fun generateAmoledMidnightSpire(w: Int, h: Int): DemoWallpaperPair {
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val fg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val bgCanvas = Canvas(bg)
        val fgCanvas = Canvas(fg)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // True AMOLED deep black top for S23 battery efficiency!
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.parseColor("#000000"),
                Color.parseColor("#030712"),
                Color.parseColor("#0F172A"),
                Color.parseColor("#1E1B4B"),
                Color.parseColor("#020617")
            ),
            floatArrayOf(0f, 0.22f, 0.48f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        // Cyan/indigo cyber aura
        paint.shader = RadialGradient(
            w * 0.5f, h * 0.48f, w * 0.65f,
            intArrayOf(
                Color.argb(110, 56, 189, 248),
                Color.argb(55, 129, 140, 248),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        bgCanvas.drawCircle(w * 0.5f, h * 0.48f, w * 0.65f, paint)
        paint.shader = null

        // Futuristic central tower + flanking skyscrapers (foreground overlaps clock!)
        val drawSpire: (Canvas) -> Unit = { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)

            // Center slender tower rising into clock zone
            val centerTower = Path().apply {
                moveTo(w * 0.39f, h.toFloat())
                lineTo(w * 0.43f, h * 0.39f)
                lineTo(w * 0.485f, h * 0.33f)
                lineTo(w * 0.495f, h * 0.258f) // Spire tip overlapping clock
                lineTo(w * 0.505f, h * 0.258f)
                lineTo(w * 0.515f, h * 0.33f)
                lineTo(w * 0.57f, h * 0.39f)
                lineTo(w * 0.61f, h.toFloat())
                close()
            }
            p.shader = LinearGradient(
                w * 0.39f, h * 0.26f, w * 0.61f, h.toFloat(),
                intArrayOf(
                    Color.parseColor("#111827"),
                    Color.parseColor("#020617"),
                    Color.parseColor("#000000")
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(centerTower, p)
            p.shader = null

            // Left & right secondary silhouettes
            p.color = Color.parseColor("#030712")
            c.drawRect(0f, h * 0.62f, w * 0.26f, h.toFloat(), p)
            c.drawRect(w * 0.74f, h * 0.58f, w.toFloat(), h.toFloat(), p)

            // Subtle cyan architectural edge accent
            p.color = Color.argb(170, 56, 189, 248)
            p.strokeWidth = 3f
            p.style = Paint.Style.STROKE
            c.drawLine(w * 0.50f, h * 0.26f, w * 0.50f, h * 0.68f, p)
            p.style = Paint.Style.FILL
        }

        drawSpire(bgCanvas)
        drawSpire(fgCanvas)

        return DemoWallpaperPair(bg, fg)
    }
}
