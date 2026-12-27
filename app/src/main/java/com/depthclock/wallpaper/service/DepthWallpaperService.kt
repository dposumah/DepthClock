package com.depthclock.wallpaper.service

import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.depthclock.wallpaper.data.WallpaperRepository
import com.depthclock.wallpaper.engine.ColorPaletteExtractor
import com.depthclock.wallpaper.engine.DemoWallpaperGenerator
import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.WallpaperConfig
import com.depthclock.wallpaper.model.WallpaperSource
import java.util.Calendar
import kotlin.math.abs

/**
 * Ultra battery-efficient Live Wallpaper Service tailored for Samsung Galaxy S23.
 *
 * Power-saving architecture:
 * - Zero background render loop when Parallax is off (draws strictly 1x per minute via ACTION_TIME_TICK).
 * - Hardware-accelerated Canvas compositing (lockHardwareCanvas).
 * - Optional 3D gyro parallax automatically unregisters when invisible, pauses in Power Saver mode,
 *   caps redraw rate (~24fps), and sleeps immediately when the phone is held still.
 * - Pre-scaled RGB_565 background caching cuts memory usage in half.
 */
class DepthWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DepthEngine()

    inner class DepthEngine : Engine(), SensorEventListener {

        private val mainHandler = Handler(Looper.getMainLooper())
        private val repository by lazy { WallpaperRepository(applicationContext) }
        private val sensorManager by lazy {
            getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        }
        private val powerManager by lazy {
            getSystemService(Context.POWER_SERVICE) as? PowerManager
        }
        private val keyguardManager by lazy {
            getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }

        private var config: WallpaperConfig = WallpaperConfig()
        private var loadedSource: WallpaperSource? = null
        private var loadedRevision: Long = -1L
        private var loadedHomeRevision: Long = -1L
        private var loadedUseCustomHome: Boolean = false
        private var loadedFontRevision: Long = -1L
        private var loadedDecorRevision: Long = -1L

        private var bgBitmap: Bitmap? = null
        private var fgBitmap: Bitmap? = null
        private var blurredBackdrop: Bitmap? = null
        private var edgeColors: DepthRenderer.EdgeColors? = null
        private var homeBgBitmap: Bitmap? = null
        private var homeFgBitmap: Bitmap? = null
        private var homeBlurredBackdrop: Bitmap? = null
        private var homeEdgeColors: DepthRenderer.EdgeColors? = null
        private var homeAdaptivePrimary: Int? = null
        private var homeAdaptiveSecondary: Int? = null
        private var adaptivePrimary: Int? = null
        private var adaptiveSecondary: Int? = null
        private var customClockTypeface: android.graphics.Typeface? = null
        private var customDateTypeface: android.graphics.Typeface? = null
        private var decorations: List<DecorationItem> = emptyList()
        private var stickerBitmaps: Map<String, Bitmap> = emptyMap()

        private var surfaceWidth: Int = 1080
        private var surfaceHeight: Int = 2340
        private var isSurfaceVisible: Boolean = false
        private var receiversRegistered: Boolean = false
        private var sensorRegistered: Boolean = false

        // Parallax smoothing state
        private var baselinePitch: Float? = null
        private var baselineRoll: Float? = null
        private var smoothTiltX: Float = 0f
        private var smoothTiltY: Float = 0f
        private var lastRenderedTiltX: Float = 0f
        private var lastRenderedTiltY: Float = 0f
        private var lastParallaxFrameMs: Long = 0L

        private val rotationMatrix = FloatArray(9)
        private val orientationAngles = FloatArray(3)

        private val systemReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_TIME_TICK,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_SCREEN_ON -> {
                        if (isSurfaceVisible) {
                            drawFrame()
                        }
                    }
                    Intent.ACTION_USER_PRESENT -> {
                        if (isSurfaceVisible) {
                            drawFrame()
                            // One UI keyguard unlock transition check for snappy Lock -> Home switch
                            mainHandler.postDelayed({
                                if (isSurfaceVisible) drawFrame()
                            }, 120L)
                        }
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        unregisterSensor()
                    }
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        updateSensorRegistration()
                        if (isSurfaceVisible) {
                            drawFrame()
                        }
                    }
                }
            }
        }

        private val configReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == WallpaperRepository.ACTION_CONFIG_UPDATED) {
                    reloadConfigAndAssets()
                    updateSensorRegistration()
                    if (isSurfaceVisible) {
                        drawFrame()
                    }
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            reloadConfigAndAssets()
            registerReceivers()
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder?,
            format: Int,
            width: Int,
            height: Int
        ) {
            super.onSurfaceChanged(holder, format, width, height)
            val sizeChanged = (width != surfaceWidth || height != surfaceHeight)
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            if (sizeChanged && config.source != WallpaperSource.USER_PHOTO) {
                loadedSource = null // regenerate procedural demo at exact surface resolution
                reloadAssetsIfNeeded()
            }
            drawFrame()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isSurfaceVisible = visible
            if (visible) {
                // Re-sync config in case user edited settings while wallpaper was hidden
                reloadConfigAndAssets()
                baselinePitch = null
                baselineRoll = null
                updateSensorRegistration()
                drawFrame()
            } else {
                unregisterSensor()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            super.onSurfaceDestroyed(holder)
            isSurfaceVisible = false
            unregisterSensor()
        }

        override fun onDestroy() {
            super.onDestroy()
            isSurfaceVisible = false
            unregisterSensor()
            unregisterReceivers()
            mainHandler.removeCallbacksAndMessages(null)
            releaseBitmaps()
        }

        private fun registerReceivers() {
            if (receiversRegistered) return
            val sysFilter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
            ContextCompat.registerReceiver(
                applicationContext,
                systemReceiver,
                sysFilter,
                ContextCompat.RECEIVER_EXPORTED
            )

            val cfgFilter = IntentFilter(WallpaperRepository.ACTION_CONFIG_UPDATED)
            ContextCompat.registerReceiver(
                applicationContext,
                configReceiver,
                cfgFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiversRegistered = true
        }

        private fun unregisterReceivers() {
            if (!receiversRegistered) return
            try {
                applicationContext.unregisterReceiver(systemReceiver)
            } catch (_: Exception) {
            }
            try {
                applicationContext.unregisterReceiver(configReceiver)
            } catch (_: Exception) {
            }
            receiversRegistered = false
        }

        private fun reloadConfigAndAssets() {
            config = repository.loadConfig()
            reloadAssetsIfNeeded()
        }

        private fun reloadAssetsIfNeeded() {
            val needLockReload = loadedSource != config.source ||
                loadedRevision != config.imageRevision ||
                bgBitmap == null

            if (needLockReload) {
                releaseLockBitmaps()
                if (config.source == WallpaperSource.USER_PHOTO && repository.hasUserPhoto()) {
                    bgBitmap = repository.loadUserBackground(preferLowMemory = true)
                    fgBitmap = repository.loadUserForeground()
                } else {
                    val pair = DemoWallpaperGenerator.generate(
                        source = config.source,
                        width = surfaceWidth.coerceIn(540, 1200),
                        height = surfaceHeight.coerceIn(960, 2600)
                    )
                    bgBitmap = pair.background
                    fgBitmap = pair.foreground
                }

                bgBitmap?.let { bmp ->
                    val palette = ColorPaletteExtractor.extract(bmp)
                    adaptivePrimary = palette.primaryColor
                    adaptiveSecondary = palette.secondaryColor
                    blurredBackdrop = DepthRenderer.createBlurredBackdrop(bmp)
                    edgeColors = DepthRenderer.extractEdgeColors(bmp)
                }

                loadedSource = config.source
                loadedRevision = config.imageRevision
            }

            val needHomeReload = loadedUseCustomHome != config.useCustomHomeWallpaper ||
                loadedHomeRevision != config.homeImageRevision

            if (needHomeReload) {
                releaseHomeBitmaps()
                if (config.useCustomHomeWallpaper && repository.hasHomePhoto()) {
                    homeBgBitmap = repository.loadHomeBackground(preferLowMemory = true)
                    homeFgBitmap = repository.loadHomeForeground()
                    homeBgBitmap?.let { hbmp ->
                        val hp = ColorPaletteExtractor.extract(hbmp)
                        homeAdaptivePrimary = hp.primaryColor
                        homeAdaptiveSecondary = hp.secondaryColor
                        homeBlurredBackdrop = DepthRenderer.createBlurredBackdrop(hbmp)
                        homeEdgeColors = DepthRenderer.extractEdgeColors(hbmp)
                    }
                }
                loadedUseCustomHome = config.useCustomHomeWallpaper
                loadedHomeRevision = config.homeImageRevision
            }

            if (loadedFontRevision != config.fontRevision) {
                customClockTypeface = repository.loadCustomClockTypeface()
                customDateTypeface = repository.loadCustomDateTypeface()
                loadedFontRevision = config.fontRevision
            }

            if (loadedDecorRevision != config.decorRevision) {
                val newDecorations = repository.loadDecorations()
                val newStickers = repository.loadStickerBitmaps(newDecorations)
                releaseStickerBitmaps()
                decorations = newDecorations
                stickerBitmaps = newStickers
                loadedDecorRevision = config.decorRevision
            }
        }

        private fun releaseStickerBitmaps() {
            stickerBitmaps.values.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            stickerBitmaps = emptyMap()
        }

        private fun releaseLockBitmaps() {
            bgBitmap?.let { if (!it.isRecycled) it.recycle() }
            fgBitmap?.let { if (!it.isRecycled) it.recycle() }
            blurredBackdrop?.let { if (!it.isRecycled) it.recycle() }
            bgBitmap = null
            fgBitmap = null
            blurredBackdrop = null
            edgeColors = null
        }

        private fun releaseHomeBitmaps() {
            homeBgBitmap?.let { if (!it.isRecycled) it.recycle() }
            homeFgBitmap?.let { if (!it.isRecycled) it.recycle() }
            homeBlurredBackdrop?.let { if (!it.isRecycled) it.recycle() }
            homeBgBitmap = null
            homeFgBitmap = null
            homeBlurredBackdrop = null
            homeEdgeColors = null
            homeAdaptivePrimary = null
            homeAdaptiveSecondary = null
        }

        private fun releaseBitmaps() {
            releaseLockBitmaps()
            releaseHomeBitmaps()
            releaseStickerBitmaps()
        }

        private fun isParallaxAllowedNow(): Boolean {
            if (!isSurfaceVisible || !config.parallaxEnabled) return false
            if (config.ultraBatterySaver && powerManager?.isPowerSaveMode == true) return false
            return true
        }

        private fun updateSensorRegistration() {
            if (isParallaxAllowedNow()) {
                registerSensor()
            } else {
                unregisterSensor()
                smoothTiltX = 0f
                smoothTiltY = 0f
                lastRenderedTiltX = 0f
                lastRenderedTiltY = 0f
            }
        }

        private fun registerSensor() {
            if (sensorRegistered) return
            val sm = sensorManager ?: return
            val sensor = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: return
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
            sensorRegistered = true
        }

        private fun unregisterSensor() {
            if (!sensorRegistered) return
            try {
                sensorManager?.unregisterListener(this)
            } catch (_: Exception) {
            }
            sensorRegistered = false
        }

        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null || !isParallaxAllowedNow()) return

            val now = SystemClock.uptimeMillis()
            if (now - lastParallaxFrameMs < 42L) return

            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            val pitch = orientationAngles[1]
            val roll = orientationAngles[2]

            if (baselinePitch == null || baselineRoll == null) {
                baselinePitch = pitch
                baselineRoll = roll
                return
            }

            val baseP = baselinePitch!!
            val baseR = baselineRoll!!
            baselinePitch = baseP + (pitch - baseP) * 0.03f
            baselineRoll = baseR + (roll - baseR) * 0.03f

            val targetX = ((roll - baseR) / 0.38f).coerceIn(-1f, 1f)
            val targetY = ((pitch - baseP) / 0.38f).coerceIn(-1f, 1f)

            smoothTiltX += (targetX - smoothTiltX) * 0.25f
            smoothTiltY += (targetY - smoothTiltY) * 0.25f

            val delta = abs(smoothTiltX - lastRenderedTiltX) + abs(smoothTiltY - lastRenderedTiltY)
            if (delta < 0.012f) return

            lastRenderedTiltX = smoothTiltX
            lastRenderedTiltY = smoothTiltY
            lastParallaxFrameMs = now
            drawFrame()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            // Not needed
        }

        private fun isCurrentlyHomeScreen(): Boolean {
            if (isPreview) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val flags = wallpaperFlags
                if (flags == WallpaperManager.FLAG_LOCK) return false
                if (flags == WallpaperManager.FLAG_SYSTEM) {
                    return true
                }
            }
            return keyguardManager?.isKeyguardLocked == false
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            if (!holder.surface.isValid) return

            var canvas: Canvas? = null
            try {
                canvas = try {
                    holder.lockHardwareCanvas()
                } catch (_: Exception) {
                    holder.lockCanvas()
                }
                if (canvas != null) {
                    val tiltX = if (isParallaxAllowedNow()) smoothTiltX else 0f
                    val tiltY = if (isParallaxAllowedNow()) smoothTiltY else 0f
                    DepthRenderer.render(
                        canvas = canvas,
                        width = canvas.width,
                        height = canvas.height,
                        background = bgBitmap,
                        foreground = fgBitmap,
                        config = config,
                        calendar = Calendar.getInstance(),
                        adaptivePrimary = adaptivePrimary,
                        adaptiveSecondary = adaptiveSecondary,
                        blurredBackdrop = blurredBackdrop,
                        edgeColors = edgeColors,
                        homeBackground = homeBgBitmap,
                        homeForeground = homeFgBitmap,
                        homeBlurredBackdrop = homeBlurredBackdrop,
                        homeEdgeColors = homeEdgeColors,
                        homeAdaptivePrimary = homeAdaptivePrimary,
                        homeAdaptiveSecondary = homeAdaptiveSecondary,
                        customClockTypeface = customClockTypeface,
                        customDateTypeface = customDateTypeface,
                        decorations = decorations,
                        stickerBitmaps = stickerBitmaps,
                        tiltX = tiltX,
                        tiltY = tiltY,
                        isHomeScreen = isCurrentlyHomeScreen()
                    )
                }
            } catch (_: Exception) {
                // Surface may have been torn down mid-frame
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }
}
