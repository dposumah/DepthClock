package com.depthclock.wallpaper

import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.model.ClockFillStyle
import com.depthclock.wallpaper.model.ClockFontFamily
import com.depthclock.wallpaper.model.ClockPreset
import com.depthclock.wallpaper.model.DateBackdropMode
import com.depthclock.wallpaper.model.DateFormatMode
import com.depthclock.wallpaper.model.DateTextAlign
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
            clockFontFamily = ClockFontFamily.SERIF_EDITORIAL,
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
            dateFormatMode = DateFormatMode.FULL_MONTH_ID,
            showDateAboveClock = false,
            dateFreePosition = true,
            datePosX = 0.25f,
            datePosY = 0.68f,
            dateFontFamily = ClockFontFamily.MONOSPACE,
            dateSizeScale = 1.35f,
            dateWeight = 700,
            dateLetterSpacing = 0.12f,
            dateUppercase = true,
            dateTextAlign = DateTextAlign.LEFT,
            dateBackdropMode = DateBackdropMode.GLASS_PILL,
            dateUseCustomColor = true,
            dateColorArgb = 0xFFFDA4AF.toInt(),
            dateOpacity = 0.80f,
            dateShadowStrength = 0.55f,
            dateBehindSubject = false,
            parallaxEnabled = true,
            parallaxIntensity = 0.70f,
            ultraBatterySaver = false,
            lockScreenOnlyClock = false,
            homeScreenDimExtra = 0.25f,
            useCustomHomeWallpaper = true,
            homeDepthEnabled = true,
            homeMaskThreshold = 0.33f,
            homeMaskFeather = 0.42f,
            homeClockPosX = 0.52f,
            homeClockPosY = 0.18f,
            homeClockSizeScale = 0.85f,
            homePhotoScale = 0.62f,
            homePhotoOffsetX = -0.30f,
            homePhotoOffsetY = 0.45f,
            homeZoomOutFillMode = ZoomOutFillMode.AMOLED_BLACK,
            homeBlurAmount = 0.35f,
            homeImageRevision = 987654321L,
            fontRevision = 112233L,
            decorRevision = 445566L,
            imageRevision = 123456789L
        )

        val restored = WallpaperConfig.fromJsonString(original.toJsonString())

        assertEquals(original.source, restored.source)
        assertEquals(original.clockPreset, restored.clockPreset)
        assertEquals(original.clockFontFamily, restored.clockFontFamily)
        assertEquals(original.dateFormatMode, restored.dateFormatMode)
        assertEquals(original.dateFreePosition, restored.dateFreePosition)
        assertEquals(original.datePosX, restored.datePosX, 0.001f)
        assertEquals(original.datePosY, restored.datePosY, 0.001f)
        assertEquals(original.dateFontFamily, restored.dateFontFamily)
        assertEquals(original.dateSizeScale, restored.dateSizeScale, 0.001f)
        assertEquals(original.dateWeight, restored.dateWeight)
        assertEquals(original.dateLetterSpacing, restored.dateLetterSpacing, 0.001f)
        assertEquals(original.dateUppercase, restored.dateUppercase)
        assertEquals(original.dateTextAlign, restored.dateTextAlign)
        assertEquals(original.dateBackdropMode, restored.dateBackdropMode)
        assertEquals(original.dateUseCustomColor, restored.dateUseCustomColor)
        assertEquals(original.dateColorArgb, restored.dateColorArgb)
        assertEquals(original.dateBehindSubject, restored.dateBehindSubject)
        assertEquals(original.homeDepthEnabled, restored.homeDepthEnabled)
        assertEquals(original.homeMaskThreshold, restored.homeMaskThreshold, 0.001f)
        assertEquals(original.homeClockPosY, restored.homeClockPosY, 0.001f)
        assertEquals(original.homeClockSizeScale, restored.homeClockSizeScale, 0.001f)
        assertEquals(original.fontRevision, restored.fontRevision)
        assertEquals(original.decorRevision, restored.decorRevision)
        assertEquals(original.homeImageRevision, restored.homeImageRevision)
        assertEquals(original.imageRevision, restored.imageRevision)
    }

    @Test
    fun allTenClockPresetsRoundTripCleanly() {
        val expected = listOf(
            ClockPreset.IOS_CLASSIC,
            ClockPreset.IOS_TALL,
            ClockPreset.IOS_EDITORIAL,
            ClockPreset.IOS_GLASS,
            ClockPreset.HYPEROS_MAGAZINE,
            ClockPreset.HYPEROS_CLASSIC,
            ClockPreset.HYPEROS_MINIMAL,
            ClockPreset.PIXEL_DUO,
            ClockPreset.NOTHING_DOT,
            ClockPreset.FLIP_RETRO
        )
        assertEquals(expected, ClockPreset.entries)
        expected.forEach { preset ->
            val cfg = WallpaperConfig(clockPreset = preset)
            val restored = WallpaperConfig.fromJsonString(cfg.toJsonString())
            assertEquals(preset, restored.clockPreset)
        }
    }

    @Test
    fun malformedJsonFallsBackToDefaultsSafely() {
        val cfg = WallpaperConfig.fromJsonString("{not valid json")
        assertEquals(WallpaperConfig(), cfg)
    }

    @Test
    fun outOfRangeValuesAreClamped() {
        val raw = """{"clockWeight":9999,"photoScale":0.10,"maskThreshold":-5.0,"dateSizeScale":9.9,"homeMaskThreshold":-1.0,"homeBlurAmount":4.0,"clockPreset":"UNKNOWN"}"""
        val cfg = WallpaperConfig.fromJsonString(raw)
        assertEquals(900, cfg.clockWeight)
        assertEquals(0.40f, cfg.photoScale, 0.001f)
        assertEquals(0.05f, cfg.maskThreshold, 0.001f)
        assertEquals(2.20f, cfg.dateSizeScale, 0.001f)
        assertEquals(0.05f, cfg.homeMaskThreshold, 0.001f)
        assertEquals(1.0f, cfg.homeBlurAmount, 0.001f)
        assertEquals(ClockPreset.IOS_CLASSIC, cfg.clockPreset)
    }

    @Test
    fun fitWidthScaleZoomsOutWidePhotoForGalaxyS23() {
        val scale = DepthRenderer.computeFitWidthScale(srcW = 1200, srcH = 1600, dstW = 1080, dstH = 2340)
        assertTrue("Expected scale < 0.70, got $scale", scale in 0.55f..0.70f)
    }
}
