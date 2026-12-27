package com.depthclock.wallpaper.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.depthclock.wallpaper.model.WallpaperConfig
import java.io.File
import java.io.FileOutputStream

/**
 * Stores wallpaper configuration and pre-processed background/foreground bitmaps
 * inside device-protected storage when available so Live Wallpaper works smoothly
 * even right after reboot (directBootAware).
 */
class WallpaperRepository(context: Context) {

    private val appContext = context.applicationContext
    private val storageContext: Context =
        appContext.createDeviceProtectedStorageContext()

    private val prefs = storageContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val wallpaperDir: File = File(storageContext.filesDir, "depth_assets").apply { mkdirs() }

    private val backgroundFile: File get() = File(wallpaperDir, "user_bg.jpg")
    private val foregroundFile: File get() = File(wallpaperDir, "user_fg.png")
    private val rawMaskFile: File get() = File(wallpaperDir, "user_mask_alpha.png")
    private val aiBackupMaskFile: File get() = File(wallpaperDir, "user_mask_ai_orig.png")
    private val homeBackgroundFile: File get() = File(wallpaperDir, "home_bg.jpg")

    fun loadConfig(): WallpaperConfig {
        return WallpaperConfig.fromJsonString(prefs.getString(KEY_CONFIG_JSON, null))
    }

    fun saveConfig(config: WallpaperConfig, notifyWallpaper: Boolean = true) {
        prefs.edit().putString(KEY_CONFIG_JSON, config.toJsonString()).apply()
        if (notifyWallpaper) {
            notifyWallpaperUpdated()
        }
    }

    fun notifyWallpaperUpdated() {
        val intent = Intent(ACTION_CONFIG_UPDATED).setPackage(appContext.packageName)
        appContext.sendBroadcast(intent)
    }

    fun hasUserPhoto(): Boolean = backgroundFile.exists()

    fun hasUserForeground(): Boolean = foregroundFile.exists()

    fun hasRawMask(): Boolean = rawMaskFile.exists()

    fun hasHomePhoto(): Boolean = homeBackgroundFile.exists()

    fun saveUserBackground(bitmap: Bitmap) {
        val tmp = File(wallpaperDir, "user_bg.tmp.jpg")
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        tmp.renameTo(backgroundFile)
    }

    fun saveHomeBackground(bitmap: Bitmap) {
        val tmp = File(wallpaperDir, "home_bg.tmp.jpg")
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        tmp.renameTo(homeBackgroundFile)
    }

    fun saveUserForeground(bitmap: Bitmap) {
        val tmp = File(wallpaperDir, "user_fg.tmp.png")
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        tmp.renameTo(foregroundFile)
    }

    fun saveRawConfidenceMask(alphaBitmap: Bitmap, alsoSaveAiBackup: Boolean = true) {
        val tmp = File(wallpaperDir, "user_mask_alpha.tmp.png")
        FileOutputStream(tmp).use { out ->
            alphaBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        tmp.renameTo(rawMaskFile)
        if (alsoSaveAiBackup) {
            val tmpBak = File(wallpaperDir, "user_mask_ai_orig.tmp.png")
            FileOutputStream(tmpBak).use { out ->
                alphaBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            tmpBak.renameTo(aiBackupMaskFile)
        }
    }

    fun loadAiBackupMask(): Bitmap? {
        val target = if (aiBackupMaskFile.exists()) aiBackupMaskFile else rawMaskFile
        if (!target.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(target.absolutePath, opts)
    }

    fun clearRawMask() {
        if (rawMaskFile.exists()) rawMaskFile.delete()
        if (aiBackupMaskFile.exists()) aiBackupMaskFile.delete()
    }

    /**
     * Loads the user's background using RGB_565 when opaque to halve RAM usage on Galaxy S23.
     */
    fun loadUserBackground(preferLowMemory: Boolean = true): Bitmap? {
        if (!backgroundFile.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = if (preferLowMemory) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(backgroundFile.absolutePath, opts)
    }

    fun loadHomeBackground(preferLowMemory: Boolean = true): Bitmap? {
        if (!homeBackgroundFile.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = if (preferLowMemory) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(homeBackgroundFile.absolutePath, opts)
    }

    fun loadUserForeground(): Bitmap? {
        if (!foregroundFile.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(foregroundFile.absolutePath, opts)
    }

    fun loadRawConfidenceMask(): Bitmap? {
        if (!rawMaskFile.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(rawMaskFile.absolutePath, opts)
    }

    /**
     * Extracts a grayscale alpha mask (0..255 in RGB channels) directly from the current foreground cutout,
     * used as the starting canvas for the interactive Mask Refine Brush editor!
     */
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

    /**
     * Applies an edited grayscale mask (from the interactive brush editor) directly onto the
     * background bitmap to produce a crisp foreground cutout and persists both to disk.
     */
    fun applyDirectAlphaMaskAndSave(editedMask: Bitmap): Bitmap? {
        val bg = loadUserBackground(preferLowMemory = false) ?: return null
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

        saveRawConfidenceMask(mask, alsoSaveAiBackup = false)
        saveUserForeground(result)

        bg.recycle()
        if (mask !== editedMask) mask.recycle()
        return result
    }

    /**
     * Rebuilds foreground cutout PNG from stored background + raw confidence mask
     * whenever the user tunes maskThreshold or maskFeather sliders in real time.
     */
    fun rebuildForegroundFromRawMask(threshold: Float, feather: Float): Bitmap? {
        val bg = loadUserBackground(preferLowMemory = false) ?: return null
        val mask = loadRawConfidenceMask() ?: run {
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
            // Raw mask stores confidence in red channel (0..255)
            val conf = ((maskPixels[i] ushr 16) and 0xFF) / 255f
            val alpha = when {
                conf <= low -> 0
                conf >= high -> 255
                else -> {
                    val t = (conf - low) / range
                    // Smoothstep for clean anti-aliased edges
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

        saveUserForeground(result)
        return result
    }

    /**
     * Composes a manual transparent PNG cutout directly into the exact dimensions of the background.
     */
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

    companion object {
        private const val PREFS_NAME = "depthclock_prefs"
        private const val KEY_CONFIG_JSON = "config_json"
        const val ACTION_CONFIG_UPDATED = "com.depthclock.wallpaper.ACTION_CONFIG_UPDATED"
    }
}
