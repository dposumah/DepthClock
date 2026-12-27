package com.depthclock.wallpaper

import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.model.ClockFillStyle
import com.depthclock.wallpaper.model.ClockPreset
import com.depthclock.wallpaper.model.DateFormatMode
import com.depthclock.wallpaper.model.WallpaperConfig
import com.depthclock.wallpaper.model.WallpaperSource
import com.depthclock.wallpaper.model.ZoomOutFillMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperConfigTest {

    @Test
    fun roundTripSerializationPreservesAllSettings() {
        val original = WallpaperConfig(
            source = WallpaperSource.DEMO_NEON_CITY,
            depthEnabled = false,
            maskThreshold = 0.68f,
            maskFeather = 0.40f,
            photoScale = 0.58f,
            photoOffsetX = -0.75f,
            photoOffsetY = 0.82f,
            zoomOutFillMode = ZoomOutFillMode.GRADIENT_MATCH,
            backgroundDim = 0.30f,
            vignetteStrength = 0.50f,
            clockPreset = ClockPreset.HYPEROS_MAGAZINE,
            clockFillStyle = ClockFillStyle.GRADIENT,
            clockSizeScale = 1.20f,
            clockWeight = 800,
            clockPosX = 0.48f,
            clockPosY = 0.29f,
            clockLetterSpacing = 0.04f,
            clockColorArgb = 0xFFFDE68A.toInt(),
            clockSecondaryColorArgb = 0xFFFB923C.toInt(),
            useAdaptiveColor = true,
            clockOpacity = 0.85f,
            clockShadowStrength = 0.60f,
            use24HourFormat = false,
            leadingZero = false,
            dateFormatMode = DateFormatMode.FULL_EN,
            showDateAboveClock = false,
            parallaxEnabled = true,
            parallaxIntensity = 0.70f,
            ultraBatterySaver = false,
            lockScreenOnlyClock = false,
            homeScreenDimExtra = 0.25f,
            useCustomHomeWallpaper = true,
            homePhotoScale = 0.62f,
            homePhotoOffsetX = -0.30f,
            homePhotoOffsetY = 0.45f,
            homeZoomOutFillMode = ZoomOutFillMode.AMOLED_BLACK,
            homeBlurAmount = 0.35f,
            homeImageRevision = 987654321L,
            imageRevision = 123456789L
        )

        val restored = WallpaperConfig.fromJsonString(original.toJsonString())

        assertEquals(original.source, restored.source)
        assertEquals(original.depthEnabled, restored.depthEnabled)
        assertEquals(original.maskThreshold, restored.maskThreshold, 0.001f)
        assertEquals(original.maskFeather, restored.maskFeather, 0.001f)
        assertEquals(original.photoScale, restored.photoScale, 0.001f)
        assertEquals(original.photoOffsetX, restored.photoOffsetX, 0.001f)
        assertEquals(original.photoOffsetY, restored.photoOffsetY, 0.001f)
        assertEquals(original.zoomOutFillMode, restored.zoomOutFillMode)
        assertEquals(original.clockPreset, restored.clockPreset)
        assertEquals(original.clockFillStyle, restored.clockFillStyle)
        assertEquals(original.clockWeight, restored.clockWeight)
        assertEquals(original.clockColorArgb, restored.clockColorArgb)
        assertEquals(original.clockSecondaryColorArgb, restored.clockSecondaryColorArgb)
        assertEquals(original.useAdaptiveColor, restored.useAdaptiveColor)
        assertEquals(original.use24HourFormat, restored.use24HourFormat)
        assertEquals(original.leadingZero, restored.leadingZero)
        assertEquals(original.dateFormatMode, restored.dateFormatMode)
        assertEquals(original.parallaxEnabled, restored.parallaxEnabled)
        assertEquals(original.lockScreenOnlyClock, restored.lockScreenOnlyClock)
        assertEquals(original.useCustomHomeWallpaper, restored.useCustomHomeWallpaper)
        assertEquals(original.homePhotoScale, restored.homePhotoScale, 0.001f)
        assertEquals(original.homePhotoOffsetX, restored.homePhotoOffsetX, 0.001f)
        assertEquals(original.homePhotoOffsetY, restored.homePhotoOffsetY, 0.001f)
        assertEquals(original.homeZoomOutFillMode, restored.homeZoomOutFillMode)
        assertEquals(original.homeBlurAmount, restored.homeBlurAmount, 0.001f)
        assertEquals(original.homeImageRevision, restored.homeImageRevision)
        assertEquals(original.imageRevision, restored.imageRevision)
    }

    @Test
    fun malformedJsonFallsBackToDefaultsSafely() {
        val cfg = WallpaperConfig.fromJsonString("{not valid json")
        assertEquals(WallpaperConfig(), cfg)
    }

    @Test
    fun outOfRangeValuesAreClamped() {
        val raw = """{"clockWeight":9999,"photoScale":0.10,"maskThreshold":-5.0,"homeBlurAmount":4.0,"clockPreset":"UNKNOWN"}"""
        val cfg = WallpaperConfig.fromJsonString(raw)
        assertEquals(900, cfg.clockWeight)
        assertEquals(0.40f, cfg.photoScale, 0.001f)
        assertEquals(0.05f, cfg.maskThreshold, 0.001f)
        assertEquals(1.0f, cfg.homeBlurAmount, 0.001f)
        assertEquals(ClockPreset.IOS_CLASSIC, cfg.clockPreset)
    }

    @Test
    fun fitWidthScaleZoomsOutWidePhotoForGalaxyS23() {
        // 3:4 portrait photo on Galaxy S23 (1080x2340) should zoom out cleanly (~61.5%)
        val scale = DepthRenderer.computeFitWidthScale(srcW = 1200, srcH = 1600, dstW = 1080, dstH = 2340)
        assertTrue("Expected scale < 0.70, got $scale", scale in 0.55f..0.70f)
    }
}
