package com.depthclock.wallpaper.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import com.depthclock.wallpaper.model.WallpaperConfig
import java.io.File
import java.io.FileOutputStream

/**
 * Stores wallpaper configuration, pre-processed Lock/Home depth bitmaps, and optional
 * imported custom font files (.ttf/.otf) inside device-protected storage.
 */
class WallpaperRepository(context: Context) {

    private val appContext = context.applicationContext
    private val storageContext: Context =
        appContext.createDeviceProtectedStorageContext()

    private val prefs = storageContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val wallpaperDir: File = File(storageContext.filesDir, "depth_assets").apply { mkdirs() }
    private val fontDir: File = File(storageContext.filesDir, "depth_fonts").apply { mkdirs() }
    private val stickerDir: File = File(storageContext.filesDir, "depth_stickers").apply { mkdirs() }

    private val backgroundFile: File get() = File(wallpaperDir, "user_bg.jpg")
    private val foregroundFile: File get() = File(wallpaperDir, "user_fg.png")
    private val rawMaskFile: File get() = File(wallpaperDir, "user_mask_alpha.png")
    private val aiBackupMaskFile: File get() = File(wallpaperDir, "user_mask_ai_orig.png")

    private val homeBackgroundFile: File get() = File(wallpaperDir, "home_bg.jpg")
    private val homeForegroundFile: File get() = File(wallpaperDir, "home_fg.png")
    private val homeRawMaskFile: File get() = File(wallpaperDir, "home_mask_alpha.png")
    private val homeAiBackupMaskFile: File get() = File(wallpaperDir, "home_mask_ai_orig.png")

    private val customClockFontFile: File get() = File(fontDir, "custom_clock_font.ttf")
    private val customDateFontFile: File get() = File(fontDir, "custom_date_font.ttf")

    fun loadConfig(): WallpaperConfig {
        return WallpaperConfig.fromJsonString(prefs.getString(KEY_CONFIG_JSON, null))
    }

    fun saveConfig(config: WallpaperConfig, notifyWallpaper: Boolean = true) {
        prefs.edit().putString(KEY_CONFIG_JSON, config.toJsonString()).apply()
        if (notifyWallpaper) {
            notifyWallpaperUpdated()
        }
    }

    fun loadDecorations(): List<com.depthclock.wallpaper.model.DecorationItem> {
        return com.depthclock.wallpaper.model.DecorationItem.listFromJsonString(
            prefs.getString(KEY_DECORATIONS_JSON, null)
        )
    }

    fun saveDecorations(items: List<com.depthclock.wallpaper.model.DecorationItem>, notifyWallpaper: Boolean = true) {
        prefs.edit().putString(
            KEY_DECORATIONS_JSON,
            com.depthclock.wallpaper.model.DecorationItem.listToJsonString(items)
        ).apply()
        if (notifyWallpaper) {
            notifyWallpaperUpdated()
        }
    }

    /**
     * Saves an imported sticker PNG downscaled cleanly to max 512px for ultra-low RAM usage on S23.
     */
    fun saveStickerBitmap(bitmap: Bitmap, id: String): String {
        val maxDim = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scaled = if (maxDim > 512) {
            val ratio = 512f / maxDim
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val fileName = "sticker_$id.png"
        val dest = File(stickerDir, fileName)
        savePng(scaled, dest, "$fileName.tmp")
        if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        return fileName
    }

    fun loadStickerBitmaps(items: List<com.depthclock.wallpaper.model.DecorationItem>): Map<String, Bitmap> {
        val map = mutableMapOf<String, Bitmap>()
        for (item in items) {
            val name = item.imageFileName
            if (name.isEmpty() || map.containsKey(name)) continue
            val f = File(stickerDir, name)
            loadBitmap(f, preferLowMemory = false)?.let { bmp ->
                map[name] = bmp
            }
        }
        return map
    }

    fun deleteStickerFile(fileName: String) {
        if (fileName.isBlank()) return
        val f = File(stickerDir, fileName)
        if (f.exists()) f.delete()
    }

    fun notifyWallpaperUpdated() {
        val intent = Intent(ACTION_CONFIG_UPDATED).setPackage(appContext.packageName)
        appContext.sendBroadcast(intent)
    }

    // ---- Lock & Home presence checks ----
    fun hasUserPhoto(): Boolean = backgroundFile.exists()
    fun hasUserForeground(): Boolean = foregroundFile.exists()
    fun hasRawMask(): Boolean = rawMaskFile.exists()

    fun hasHomePhoto(): Boolean = homeBackgroundFile.exists()
    fun hasHomeForeground(): Boolean = homeForegroundFile.exists()
    fun hasHomeRawMask(): Boolean = homeRawMaskFile.exists()

    fun hasCustomClockFont(): Boolean = customClockFontFile.exists()
    fun hasCustomDateFont(): Boolean = customDateFontFile.exists()

    // ---- Custom Font import & loading ----
    fun importFontFromUri(uri: Uri, forDate: Boolean): Boolean {
        val target = if (forDate) customDateFontFile else customClockFontFile
        val tmp = File(fontDir, if (forDate) "date_font.tmp" else "clock_font.tmp")
        return try {
            val resolver = appContext.contentResolver
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        // Guard against huge accidentally picked files (12 MB cap)
                        if (total > 12L * 1024L * 1024L) {
                            tmp.delete()
                            return false
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return false

            // Verify Android can actually parse the font file before committing
            val parsed = Typeface.createFromFile(tmp)
            if (parsed == null) {
                tmp.delete()
                return false
            }
            tmp.renameTo(target)
            true
        } catch (_: Exception) {
            if (tmp.exists()) tmp.delete()
            false
        }
    }

    fun loadCustomClockTypeface(): Typeface? {
        if (!customClockFontFile.exists()) return null
        return try {
            Typeface.createFromFile(customClockFontFile)
        } catch (_: Exception) {
            null
        }
    }

    fun loadCustomDateTypeface(): Typeface? {
        if (!customDateFontFile.exists()) return null
        return try {
            Typeface.createFromFile(customDateFontFile)
        } catch (_: Exception) {
            null
        }
    }

    // ---- Lock Screen Bitmap storage ----
    fun saveUserBackground(bitmap: Bitmap) = saveJpeg(bitmap, backgroundFile, "user_bg.tmp.jpg")
    fun saveUserForeground(bitmap: Bitmap) = savePng(bitmap, foregroundFile, "user_fg.tmp.png")
    fun saveRawConfidenceMask(alphaBitmap: Bitmap, alsoSaveAiBackup: Boolean = true) {
        savePng(alphaBitmap, rawMaskFile, "user_mask_alpha.tmp.png")
        if (alsoSaveAiBackup) {
            savePng(alphaBitmap, aiBackupMaskFile, "user_mask_ai_orig.tmp.png")
        }
    }

    fun loadUserBackground(preferLowMemory: Boolean = true): Bitmap? =
        loadBitmap(backgroundFile, preferLowMemory)

    fun loadUserForeground(): Bitmap? = loadBitmap(foregroundFile, preferLowMemory = false)
    fun loadRawConfidenceMask(): Bitmap? = loadBitmap(rawMaskFile, preferLowMemory = false)
    fun loadAiBackupMask(): Bitmap? {
        val target = if (aiBackupMaskFile.exists()) aiBackupMaskFile else rawMaskFile
        return loadBitmap(target, preferLowMemory = false)
    }

    fun clearRawMask() {
        if (rawMaskFile.exists()) rawMaskFile.delete()
        if (aiBackupMaskFile.exists()) aiBackupMaskFile.delete()
    }

    // ---- Dedicated Home Screen Bitmap storage (v1.4.0 Depth enabled!) ----
    fun saveHomeBackground(bitmap: Bitmap) = saveJpeg(bitmap, homeBackgroundFile, "home_bg.tmp.jpg")
    fun saveHomeForeground(bitmap: Bitmap) = savePng(bitmap, homeForegroundFile, "home_fg.tmp.png")
    fun saveHomeRawConfidenceMask(alphaBitmap: Bitmap, alsoSaveAiBackup: Boolean = true) {
        savePng(alphaBitmap, homeRawMaskFile, "home_mask_alpha.tmp.png")
        if (alsoSaveAiBackup) {
            savePng(alphaBitmap, homeAiBackupMaskFile, "home_mask_ai_orig.tmp.png")
        }
    }

    fun loadHomeBackground(preferLowMemory: Boolean = true): Bitmap? =
        loadBitmap(homeBackgroundFile, preferLowMemory)

    fun loadHomeForeground(): Bitmap? = loadBitmap(homeForegroundFile, preferLowMemory = false)
    fun loadHomeRawConfidenceMask(): Bitmap? = loadBitmap(homeRawMaskFile, preferLowMemory = false)
    fun loadHomeAiBackupMask(): Bitmap? {
        val target = if (homeAiBackupMaskFile.exists()) homeAiBackupMaskFile else homeRawMaskFile
        return loadBitmap(target, preferLowMemory = false)
    }

    // ---- Mask extraction & editing (shared by both Lock & Home) ----
    fun extractAlphaMaskFromForeground(foreground: Bitmap): Bitmap {
        val w = foreground.width
        val h = foreground.height
        val src = IntArray(w * h)
        val out = IntArray(w * h)
        foreground.getPixels(src, 0, w, 0, 0, w, h)
        for (i in src.indices) {
            val a = (src[i] ushr 24) and 0xFF
            out[i] = (0xFF shl 24) or (a shl 16) or (a shl 8) or a
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    fun applyDirectAlphaMaskAndSave(editedMask: Bitmap, isHome: Boolean = false): Bitmap? {
        val bg = if (isHome) loadHomeBackground(preferLowMemory = false)
        else loadUserBackground(preferLowMemory = false)
        if (bg == null) return null

        val w = bg.width
        val h = bg.height
        val mask = if (editedMask.width != w || editedMask.height != h) {
            Bitmap.createScaledBitmap(editedMask, w, h, true)
        } else {
            editedMask
        }

        val bgPixels = IntArray(w * h)
        val maskPixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        bg.getPixels(bgPixels, 0, w, 0, 0, w, h)
        mask.getPixels(maskPixels, 0, w, 0, 0, w, h)

        for (i in bgPixels.indices) {
            val alpha = (maskPixels[i] ushr 16) and 0xFF
            outPixels[i] = (alpha shl 24) or (bgPixels[i] and 0x00FFFFFF)
        }

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(outPixels, 0, w, 0, 0, w, h)

        if (isHome) {
            saveHomeRawConfidenceMask(mask, alsoSaveAiBackup = false)
            saveHomeForeground(result)
        } else {
            saveRawConfidenceMask(mask, alsoSaveAiBackup = false)
            saveUserForeground(result)
        }

        bg.recycle()
        if (mask !== editedMask) mask.recycle()
        return result
    }

    fun rebuildForegroundFromRawMask(
        threshold: Float,
        feather: Float,
        isHome: Boolean = false
    ): Bitmap? {
        val bg = if (isHome) loadHomeBackground(preferLowMemory = false)
        else loadUserBackground(preferLowMemory = false)
        if (bg == null) return null

        val mask = if (isHome) loadHomeRawConfidenceMask() else loadRawConfidenceMask()
        if (mask == null) {
            bg.recycle()
            return null
        }

        val w = bg.width
        val h = bg.height
        val scaledMask = if (mask.width != w || mask.height != h) {
            Bitmap.createScaledBitmap(mask, w, h, true).also { mask.recycle() }
        } else {
            mask
        }

        val bgPixels = IntArray(w * h)
        val maskPixels = IntArray(w * h)
        bg.getPixels(bgPixels, 0, w, 0, 0, w, h)
        scaledMask.getPixels(maskPixels, 0, w, 0, 0, w, h)

        val halfFeather = (feather * 0.25f).coerceAtLeast(0.01f)
        val low = (threshold - halfFeather).coerceIn(0.0f, 0.99f)
        val high = (threshold + halfFeather).coerceIn(low + 0.01f, 1.0f)
        val range = high - low

        val outPixels = IntArray(w * h)
        for (i in bgPixels.indices) {
            val conf = ((maskPixels[i] ushr 16) and 0xFF) / 255f
            val alpha = when {
                conf <= low -> 0
                conf >= high -> 255
                else -> {
                    val t = (conf - low) / range
                    val smooth = t * t * (3f - 2f * t)
                    (smooth * 255f).toInt().coerceIn(0, 255)
                }
            }
            outPixels[i] = (alpha shl 24) or (bgPixels[i] and 0x00FFFFFF)
        }

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(outPixels, 0, w, 0, 0, w, h)

        bg.recycle()
        scaledMask.recycle()

        if (isHome) saveHomeForeground(result) else saveUserForeground(result)
        return result
    }

    fun applyManualCutout(cutoutBitmap: Bitmap): Bitmap {
        val bg = loadUserBackground(preferLowMemory = false)
        val targetW = bg?.width ?: cutoutBitmap.width
        val targetH = bg?.height ?: cutoutBitmap.height
        bg?.recycle()

        val result = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val scale = maxOf(
            targetW.toFloat() / cutoutBitmap.width.toFloat(),
            targetH.toFloat() / cutoutBitmap.height.toFloat()
        )
        val drawW = cutoutBitmap.width * scale
        val drawH = cutoutBitmap.height * scale
        val left = (targetW - drawW) / 2f
        val top = (targetH - drawH) / 2f
        canvas.drawBitmap(
            cutoutBitmap,
            null,
            android.graphics.RectF(left, top, left + drawW, top + drawH),
            paint
        )
        clearRawMask()
        saveUserForeground(result)
        return result
    }

    private fun saveJpeg(bitmap: Bitmap, dest: File, tmpName: String) {
        val tmp = File(wallpaperDir, tmpName)
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        tmp.renameTo(dest)
    }

    private fun savePng(bitmap: Bitmap, dest: File, tmpName: String) {
        val tmp = File(wallpaperDir, tmpName)
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        tmp.renameTo(dest)
    }

    private fun loadBitmap(file: File, preferLowMemory: Boolean): Bitmap? {
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = if (preferLowMemory) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    companion object {
        private const val PREFS_NAME = "depthclock_prefs"
        private const val KEY_CONFIG_JSON = "config_json"
        private const val KEY_DECORATIONS_JSON = "decorations_json"
        const val ACTION_CONFIG_UPDATED = "com.depthclock.wallpaper.ACTION_CONFIG_UPDATED"
    }
}
