package com.depthclock.wallpaper.model

import org.json.JSONObject

enum class ClockPreset(
    val displayName: String,
    val badge: String,
    val description: String
) {
    IOS_CLASSIC("iOS Classic", "iOS", "Bulat bersih & tebal khas iOS"),
    IOS_TALL("iOS 26 Tall", "iOS 26", "Angka tinggi ramping memanjang vertikal"),
    IOS_EDITORIAL("iOS Serif", "iOS", "Serif elegan tinggi ala majalah"),
    IOS_GLASS("iOS Glass", "iOS", "Efek kaca bening & garis halus"),
    HYPEROS_MAGAZINE("HyperOS Stack", "HyperOS", "Jam 2 baris raksasa di belakang objek"),
    HYPEROS_CLASSIC("HyperOS Wide", "HyperOS", "Geometris lebar modern & tegas"),
    HYPEROS_MINIMAL("HyperOS Side", "HyperOS", "Tata letak editorial dengan aksen"),
    PIXEL_DUO("Pixel Duo", "Pixel", "2 baris tebal dengan 2 warna kontras"),
    NOTHING_DOT("Nothing Dot", "Nothing", "Gaya titik-titik LED dot-matrix retro"),
    FLIP_RETRO("Retro Flip", "Retro", "Kartu jam mekanis klasik split-flip")
}

enum class ClockFontFamily(
    val displayName: String,
    val androidFamily: String?
) {
    AUTO("Bawaan", null),
    SANS_CLEAN("Sans", "sans-serif"),
    SANS_CONDENSED("Ramping", "sans-serif-condensed"),
    SANS_LIGHT("Tipis", "sans-serif-light"),
    SANS_MEDIUM("Medium", "sans-serif-medium"),
    SERIF_EDITORIAL("Serif", "serif"),
    MONOSPACE("Mono", "monospace"),
    CURSIVE("Skrip", "cursive"),
    CUSTOM_FILE("File Font", null)
}

enum class ClockFillStyle(val displayName: String) {
    SOLID("Solid"),
    FROSTED_GLASS("Kaca"),
    GRADIENT("Gradien"),
    OUTLINE("Outline")
}

enum class DateFormatMode(val displayName: String) {
    FULL_ID("Minggu, 27 Des"),
    FULL_MONTH_ID("Minggu, 27 Desember"),
    DAY_ONLY_ID("Minggu"),
    DATE_ONLY_ID("27 Des 2026"),
    SHORT_ID("Min 27/12"),
    FULL_EN("Sun, Dec 27"),
    HIDDEN("Sembunyikan")
}

enum class DateTextAlign(val displayName: String) {
    LEFT("Kiri"),
    CENTER("Tengah"),
    RIGHT("Kanan")
}

enum class DateBackdropMode(val displayName: String) {
    AUTO("Otomatis"),
    NONE("Polos"),
    GLASS_PILL("Kapsul Kaca")
}

enum class WallpaperSource(val displayName: String) {
    DEMO_MOUNTAIN("Puncak Senja"),
    DEMO_SUNSET_ARCH("Kubah Emas"),
    DEMO_NEON_CITY("Menara AMOLED"),
    USER_PHOTO("Foto Galeri")
}

enum class ZoomOutFillMode(val displayName: String) {
    BLUR_EXTEND("Blur Halus"),
    GRADIENT_MATCH("Gradien Foto"),
    AMOLED_BLACK("Hitam AMOLED")
}

data class WallpaperConfig(
    val source: WallpaperSource = WallpaperSource.DEMO_MOUNTAIN,
    val depthEnabled: Boolean = true,
    val maskThreshold: Float = 0.55f,
    val maskFeather: Float = 0.25f,
    val photoScale: Float = 1.0f,
    val photoOffsetX: Float = 0.0f,
    val photoOffsetY: Float = 0.0f,
    val zoomOutFillMode: ZoomOutFillMode = ZoomOutFillMode.BLUR_EXTEND,
    val backgroundDim: Float = 0.10f,
    val vignetteStrength: Float = 0.25f,

    // Clock styling (iOS & HyperOS inspired)
    val clockPreset: ClockPreset = ClockPreset.IOS_CLASSIC,
    val clockFontFamily: ClockFontFamily = ClockFontFamily.AUTO,
    val clockFillStyle: ClockFillStyle = ClockFillStyle.FROSTED_GLASS,
    val clockSizeScale: Float = 1.0f,
    val clockWeight: Int = 700,
    val clockPosX: Float = 0.50f,
    val clockPosY: Float = 0.23f,
    val clockLetterSpacing: Float = -0.02f,
    val clockColorArgb: Int = 0xFFF8FAFC.toInt(),
    val clockSecondaryColorArgb: Int = 0xFF7DD3FC.toInt(),
    val useAdaptiveColor: Boolean = false,
    val clockOpacity: Float = 0.94f,
    val clockShadowStrength: Float = 0.35f,
    val use24HourFormat: Boolean = true,
    val leadingZero: Boolean = true,

    // Independent Day & Date styling (v1.4.0)
    val dateFormatMode: DateFormatMode = DateFormatMode.FULL_ID,
    val showDateAboveClock: Boolean = true,
    val dateFreePosition: Boolean = false,
    val datePosX: Float = 0.50f,
    val datePosY: Float = 0.135f,
    val dateFontFamily: ClockFontFamily = ClockFontFamily.AUTO,
    val dateSizeScale: Float = 1.0f,
    val dateWeight: Int = 600,
    val dateLetterSpacing: Float = 0.04f,
    val dateUppercase: Boolean = false,
    val dateTextAlign: DateTextAlign = DateTextAlign.CENTER,
    val dateBackdropMode: DateBackdropMode = DateBackdropMode.AUTO,
    val dateUseCustomColor: Boolean = false,
    val dateColorArgb: Int = 0xFFF8FAFC.toInt(),
    val dateOpacity: Float = 0.92f,
    val dateShadowStrength: Float = 0.35f,
    val dateBehindSubject: Boolean = true,

    // 3D Parallax & Battery optimization (Galaxy S23)
    val parallaxEnabled: Boolean = false,
    val parallaxIntensity: Float = 0.45f,
    val ultraBatterySaver: Boolean = true,
    val lockScreenOnlyClock: Boolean = true,
    val homeScreenDimExtra: Float = 0.08f,

    // Dedicated Home Screen Wallpaper & Depth Clock settings (v1.2.0 / v1.4.0)
    val useCustomHomeWallpaper: Boolean = false,
    val homeDepthEnabled: Boolean = true,
    val homeMaskThreshold: Float = 0.55f,
    val homeMaskFeather: Float = 0.25f,
    val homeClockPosX: Float = 0.50f,
    val homeClockPosY: Float = 0.22f,
    val homeClockSizeScale: Float = 0.92f,
    val homePhotoScale: Float = 1.0f,
    val homePhotoOffsetX: Float = 0.0f,
    val homePhotoOffsetY: Float = 0.0f,
    val homeZoomOutFillMode: ZoomOutFillMode = ZoomOutFillMode.BLUR_EXTEND,
    val homeBlurAmount: Float = 0.0f,
    val homeImageRevision: Long = 0L,

    // Revisions to bust cached assets/fonts/decorations cleanly
    val fontRevision: Long = 0L,
    val decorRevision: Long = 0L,
    val imageRevision: Long = 0L
) {
    fun toJsonString(): String {
        return JSONObject().apply {
            put("source", source.name)
            put("depthEnabled", depthEnabled)
            put("maskThreshold", maskThreshold.toDouble())
            put("maskFeather", maskFeather.toDouble())
            put("photoScale", photoScale.toDouble())
            put("photoOffsetX", photoOffsetX.toDouble())
            put("photoOffsetY", photoOffsetY.toDouble())
            put("zoomOutFillMode", zoomOutFillMode.name)
            put("backgroundDim", backgroundDim.toDouble())
            put("vignetteStrength", vignetteStrength.toDouble())
            put("clockPreset", clockPreset.name)
            put("clockFontFamily", clockFontFamily.name)
            put("clockFillStyle", clockFillStyle.name)
            put("clockSizeScale", clockSizeScale.toDouble())
            put("clockWeight", clockWeight)
            put("clockPosX", clockPosX.toDouble())
            put("clockPosY", clockPosY.toDouble())
            put("clockLetterSpacing", clockLetterSpacing.toDouble())
            put("clockColorArgb", clockColorArgb)
            put("clockSecondaryColorArgb", clockSecondaryColorArgb)
            put("useAdaptiveColor", useAdaptiveColor)
            put("clockOpacity", clockOpacity.toDouble())
            put("clockShadowStrength", clockShadowStrength.toDouble())
            put("use24HourFormat", use24HourFormat)
            put("leadingZero", leadingZero)

            put("dateFormatMode", dateFormatMode.name)
            put("showDateAboveClock", showDateAboveClock)
            put("dateFreePosition", dateFreePosition)
            put("datePosX", datePosX.toDouble())
            put("datePosY", datePosY.toDouble())
            put("dateFontFamily", dateFontFamily.name)
            put("dateSizeScale", dateSizeScale.toDouble())
            put("dateWeight", dateWeight)
            put("dateLetterSpacing", dateLetterSpacing.toDouble())
            put("dateUppercase", dateUppercase)
            put("dateTextAlign", dateTextAlign.name)
            put("dateBackdropMode", dateBackdropMode.name)
            put("dateUseCustomColor", dateUseCustomColor)
            put("dateColorArgb", dateColorArgb)
            put("dateOpacity", dateOpacity.toDouble())
            put("dateShadowStrength", dateShadowStrength.toDouble())
            put("dateBehindSubject", dateBehindSubject)

            put("parallaxEnabled", parallaxEnabled)
            put("parallaxIntensity", parallaxIntensity.toDouble())
            put("ultraBatterySaver", ultraBatterySaver)
            put("lockScreenOnlyClock", lockScreenOnlyClock)
            put("homeScreenDimExtra", homeScreenDimExtra.toDouble())

            put("useCustomHomeWallpaper", useCustomHomeWallpaper)
            put("homeDepthEnabled", homeDepthEnabled)
            put("homeMaskThreshold", homeMaskThreshold.toDouble())
            put("homeMaskFeather", homeMaskFeather.toDouble())
            put("homeClockPosX", homeClockPosX.toDouble())
            put("homeClockPosY", homeClockPosY.toDouble())
            put("homeClockSizeScale", homeClockSizeScale.toDouble())
            put("homePhotoScale", homePhotoScale.toDouble())
            put("homePhotoOffsetX", homePhotoOffsetX.toDouble())
            put("homePhotoOffsetY", homePhotoOffsetY.toDouble())
            put("homeZoomOutFillMode", homeZoomOutFillMode.name)
            put("homeBlurAmount", homeBlurAmount.toDouble())
            put("homeImageRevision", homeImageRevision)

            put("fontRevision", fontRevision)
            put("decorRevision", decorRevision)
            put("imageRevision", imageRevision)
        }.toString()
    }

    companion object {
        fun fromJsonString(json: String?): WallpaperConfig {
            if (json.isNullOrBlank()) return WallpaperConfig()
            return try {
                val obj = JSONObject(json)
                WallpaperConfig(
                    source = enumOrDefault(obj.optString("source"), WallpaperSource.DEMO_MOUNTAIN),
                    depthEnabled = obj.optBoolean("depthEnabled", true),
                    maskThreshold = obj.optDouble("maskThreshold", 0.55).toFloat().coerceIn(0.05f, 0.90f),
                    maskFeather = obj.optDouble("maskFeather", 0.25).toFloat().coerceIn(0.0f, 1.0f),
                    photoScale = obj.optDouble("photoScale", 1.0).toFloat().coerceIn(0.40f, 1.80f),
                    photoOffsetX = obj.optDouble("photoOffsetX", 0.0).toFloat().coerceIn(-1.0f, 1.0f),
                    photoOffsetY = obj.optDouble("photoOffsetY", 0.0).toFloat().coerceIn(-1.0f, 1.0f),
                    zoomOutFillMode = enumOrDefault(obj.optString("zoomOutFillMode"), ZoomOutFillMode.BLUR_EXTEND),
                    backgroundDim = obj.optDouble("backgroundDim", 0.10).toFloat().coerceIn(0.0f, 0.65f),
                    vignetteStrength = obj.optDouble("vignetteStrength", 0.25).toFloat().coerceIn(0.0f, 0.85f),
                    clockPreset = enumOrDefault(obj.optString("clockPreset"), ClockPreset.IOS_CLASSIC),
                    clockFontFamily = enumOrDefault(obj.optString("clockFontFamily"), ClockFontFamily.AUTO),
                    clockFillStyle = enumOrDefault(obj.optString("clockFillStyle"), ClockFillStyle.FROSTED_GLASS),
                    clockSizeScale = obj.optDouble("clockSizeScale", 1.0).toFloat().coerceIn(0.60f, 1.60f),
                    clockWeight = obj.optInt("clockWeight", 700).coerceIn(200, 900),
                    clockPosX = obj.optDouble("clockPosX", 0.50).toFloat().coerceIn(0.12f, 0.88f),
                    clockPosY = obj.optDouble("clockPosY", 0.23).toFloat().coerceIn(0.08f, 0.78f),
                    clockLetterSpacing = obj.optDouble("clockLetterSpacing", -0.02).toFloat().coerceIn(-0.10f, 0.20f),
                    clockColorArgb = obj.optInt("clockColorArgb", 0xFFF8FAFC.toInt()),
                    clockSecondaryColorArgb = obj.optInt("clockSecondaryColorArgb", 0xFF7DD3FC.toInt()),
                    useAdaptiveColor = obj.optBoolean("useAdaptiveColor", false),
                    clockOpacity = obj.optDouble("clockOpacity", 0.94).toFloat().coerceIn(0.30f, 1.0f),
                    clockShadowStrength = obj.optDouble("clockShadowStrength", 0.35).toFloat().coerceIn(0.0f, 1.0f),
                    use24HourFormat = obj.optBoolean("use24HourFormat", true),
                    leadingZero = obj.optBoolean("leadingZero", true),

                    dateFormatMode = enumOrDefault(obj.optString("dateFormatMode"), DateFormatMode.FULL_ID),
                    showDateAboveClock = obj.optBoolean("showDateAboveClock", true),
                    dateFreePosition = obj.optBoolean("dateFreePosition", false),
                    datePosX = obj.optDouble("datePosX", 0.50).toFloat().coerceIn(0.08f, 0.92f),
                    datePosY = obj.optDouble("datePosY", 0.135).toFloat().coerceIn(0.06f, 0.86f),
                    dateFontFamily = enumOrDefault(obj.optString("dateFontFamily"), ClockFontFamily.AUTO),
                    dateSizeScale = obj.optDouble("dateSizeScale", 1.0).toFloat().coerceIn(0.55f, 2.20f),
                    dateWeight = obj.optInt("dateWeight", 600).coerceIn(200, 900),
                    dateLetterSpacing = obj.optDouble("dateLetterSpacing", 0.04).toFloat().coerceIn(-0.06f, 0.30f),
                    dateUppercase = obj.optBoolean("dateUppercase", false),
                    dateTextAlign = enumOrDefault(obj.optString("dateTextAlign"), DateTextAlign.CENTER),
                    dateBackdropMode = enumOrDefault(obj.optString("dateBackdropMode"), DateBackdropMode.AUTO),
                    dateUseCustomColor = obj.optBoolean("dateUseCustomColor", false),
                    dateColorArgb = obj.optInt("dateColorArgb", 0xFFF8FAFC.toInt()),
                    dateOpacity = obj.optDouble("dateOpacity", 0.92).toFloat().coerceIn(0.25f, 1.0f),
                    dateShadowStrength = obj.optDouble("dateShadowStrength", 0.35).toFloat().coerceIn(0.0f, 1.0f),
                    dateBehindSubject = obj.optBoolean("dateBehindSubject", true),

                    parallaxEnabled = obj.optBoolean("parallaxEnabled", false),
                    parallaxIntensity = obj.optDouble("parallaxIntensity", 0.45).toFloat().coerceIn(0.10f, 1.0f),
                    ultraBatterySaver = obj.optBoolean("ultraBatterySaver", true),
                    lockScreenOnlyClock = obj.optBoolean("lockScreenOnlyClock", true),
                    homeScreenDimExtra = obj.optDouble("homeScreenDimExtra", 0.08).toFloat().coerceIn(0.0f, 0.60f),

                    useCustomHomeWallpaper = obj.optBoolean("useCustomHomeWallpaper", false),
                    homeDepthEnabled = obj.optBoolean("homeDepthEnabled", true),
                    homeMaskThreshold = obj.optDouble("homeMaskThreshold", 0.55).toFloat().coerceIn(0.05f, 0.90f),
                    homeMaskFeather = obj.optDouble("homeMaskFeather", 0.25).toFloat().coerceIn(0.0f, 1.0f),
                    homeClockPosX = obj.optDouble("homeClockPosX", 0.50).toFloat().coerceIn(0.12f, 0.88f),
                    homeClockPosY = obj.optDouble("homeClockPosY", 0.22).toFloat().coerceIn(0.08f, 0.78f),
                    homeClockSizeScale = obj.optDouble("homeClockSizeScale", 0.92).toFloat().coerceIn(0.55f, 1.60f),
                    homePhotoScale = obj.optDouble("homePhotoScale", 1.0).toFloat().coerceIn(0.40f, 1.80f),
                    homePhotoOffsetX = obj.optDouble("homePhotoOffsetX", 0.0).toFloat().coerceIn(-1.0f, 1.0f),
                    homePhotoOffsetY = obj.optDouble("homePhotoOffsetY", 0.0).toFloat().coerceIn(-1.0f, 1.0f),
                    homeZoomOutFillMode = enumOrDefault(obj.optString("homeZoomOutFillMode"), ZoomOutFillMode.BLUR_EXTEND),
                    homeBlurAmount = obj.optDouble("homeBlurAmount", 0.0).toFloat().coerceIn(0.0f, 1.0f),
                    homeImageRevision = obj.optLong("homeImageRevision", 0L),

                    fontRevision = obj.optLong("fontRevision", 0L),
                    decorRevision = obj.optLong("decorRevision", 0L),
                    imageRevision = obj.optLong("imageRevision", 0L)
                )
            } catch (_: Exception) {
                WallpaperConfig()
            }
        }

        private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
            if (name.isNullOrBlank()) return default
            return try {
                enumValueOf<T>(name)
            } catch (_: Exception) {
                default
            }
        }

        val PRESET_COLORS: List<Int> = listOf(
            0xFFF8FAFC.toInt(), // Pure Crystal White
            0xFFFDE68A.toInt(), // Warm Gold
            0xFF7DD3FC.toInt(), // Ice Sky Blue
            0xFFFDA4AF.toInt(), // Soft Coral Rose
            0xFF86EFAC.toInt(), // Mint Sage
            0xFFC4B5FD.toInt(), // Soft Lavender
            0xFFFB923C.toInt(), // Sunset Amber
            0xFF1E293B.toInt()  // Deep Slate Dark
        )
    }
}
