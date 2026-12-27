package com.depthclock.wallpaper.ui

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.depthclock.wallpaper.data.WallpaperRepository
import com.depthclock.wallpaper.engine.ColorPaletteExtractor
import com.depthclock.wallpaper.engine.DemoWallpaperGenerator
import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.engine.SubjectSegmenterHelper
import com.depthclock.wallpaper.model.ClockFontFamily
import com.depthclock.wallpaper.model.DecorDepthLayer
import com.depthclock.wallpaper.model.DecorTargetScreen
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.DecorationType
import com.depthclock.wallpaper.model.WallpaperConfig
import com.depthclock.wallpaper.model.WallpaperSource
import com.depthclock.wallpaper.service.DepthWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private enum class EditorTab(val label: String, val icon: ImageVector) {
    PHOTO("Lock", Icons.Rounded.Layers),
    CLOCK("Jam", Icons.Rounded.Schedule),
    DECOR("Hias", Icons.Rounded.AutoAwesome),
    HOME("Home", Icons.Rounded.Home),
    BATTERY("S23", Icons.Rounded.BatterySaver)
}

@Composable
fun DepthClockApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { WallpaperRepository(context) }

    var config by remember { mutableStateOf(repository.loadConfig()) }

    // Lock Screen state
    var bgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blurredBackdrop by remember { mutableStateOf<Bitmap?>(null) }
    var edgeColors by remember { mutableStateOf<DepthRenderer.EdgeColors?>(null) }
    var adaptivePrimary by remember { mutableStateOf<Int?>(null) }
    var adaptiveSecondary by remember { mutableStateOf<Int?>(null) }
    var hasUserPhoto by remember { mutableStateOf(repository.hasUserPhoto()) }
    var hasRawMask by remember { mutableStateOf(repository.hasRawMask()) }

    // Dedicated Home Screen Depth state
    var homeBgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var homeFgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var homeBlurredBackdrop by remember { mutableStateOf<Bitmap?>(null) }
    var homeEdgeColors by remember { mutableStateOf<DepthRenderer.EdgeColors?>(null) }
    var homeAdaptivePrimary by remember { mutableStateOf<Int?>(null) }
    var homeAdaptiveSecondary by remember { mutableStateOf<Int?>(null) }
    var hasHomePhoto by remember { mutableStateOf(repository.hasHomePhoto()) }
    var hasHomeRawMask by remember { mutableStateOf(repository.hasHomeRawMask()) }

    // Optional imported .ttf/.otf font state
    var customClockTypeface by remember { mutableStateOf<Typeface?>(null) }
    var customDateTypeface by remember { mutableStateOf<Typeface?>(null) }
    var hasCustomClockFont by remember { mutableStateOf(repository.hasCustomClockFont()) }
    var hasCustomDateFont by remember { mutableStateOf(repository.hasCustomDateFont()) }

    // Free-placement Depth Decorations (icons, PNG stickers, text/emoji)
    var decorations by remember { mutableStateOf<List<DecorationItem>>(emptyList()) }
    var stickerBitmaps by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    var selectedDecorId by remember { mutableStateOf<String?>(null) }

    var isProcessing by remember { mutableStateOf(false) }
    var processingMessage by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var clockSubTab by remember { mutableIntStateOf(0) }
    var previewHomeScreen by remember { mutableStateOf(false) }
    var showSamsungGuide by remember { mutableStateOf(false) }

    // Interactive Mask Brush Editor state (shared for BOTH Lock Screen & Home Screen!)
    var showMaskBrushEditor by remember { mutableStateOf(false) }
    var maskBrushIsForHome by remember { mutableStateOf(false) }
    var brushInitialMask by remember { mutableStateOf<Bitmap?>(null) }
    var brushAiResetMask by remember { mutableStateOf<Bitmap?>(null) }

    fun updateConfig(newConfig: WallpaperConfig) {
        config = newConfig
        repository.saveConfig(newConfig, notifyWallpaper = true)
    }

    fun updateDecorations(newList: List<DecorationItem>) {
        decorations = newList
        repository.saveDecorations(newList, notifyWallpaper = false)
        val bumped = config.copy(decorRevision = System.currentTimeMillis())
        config = bumped
        repository.saveConfig(bumped, notifyWallpaper = true)
    }

    // Load Lock Screen preview bitmaps whenever source changes
    LaunchedEffect(config.source) {
        val loaded = withContext(Dispatchers.IO) {
            if (config.source == WallpaperSource.USER_PHOTO && repository.hasUserPhoto()) {
                val bg = repository.loadUserBackground(preferLowMemory = false)
                val fg = repository.loadUserForeground()
                Pair(bg, fg)
            } else {
                val demo = DemoWallpaperGenerator.generate(config.source, width = 720, height = 1560)
                Pair(demo.background, demo.foreground)
            }
        }
        bgBitmap = loaded.first
        fgBitmap = loaded.second
        loaded.first?.let { bmp ->
            val derived = withContext(Dispatchers.Default) {
                Triple(
                    ColorPaletteExtractor.extract(bmp),
                    DepthRenderer.createBlurredBackdrop(bmp),
                    DepthRenderer.extractEdgeColors(bmp)
                )
            }
            adaptivePrimary = derived.first.primaryColor
            adaptiveSecondary = derived.first.secondaryColor
            blurredBackdrop = derived.second
            edgeColors = derived.third
        }
    }

    // Load dedicated Home Screen photo + depth cutout + custom fonts + decorations on startup
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val ctf = repository.loadCustomClockTypeface()
            val dtf = repository.loadCustomDateTypeface()
            val savedDecor = repository.loadDecorations()
            val loadedStickers = repository.loadStickerBitmaps(savedDecor)
            withContext(Dispatchers.Main) {
                customClockTypeface = ctf
                customDateTypeface = dtf
                hasCustomClockFont = ctf != null
                hasCustomDateFont = dtf != null
                decorations = savedDecor
                stickerBitmaps = loadedStickers
                selectedDecorId = savedDecor.firstOrNull()?.id
            }

            if (repository.hasHomePhoto()) {
                val hbmp = repository.loadHomeBackground(preferLowMemory = false)
                val hfg = repository.loadHomeForeground()
                if (hbmp != null) {
                    val derived = Triple(
                        ColorPaletteExtractor.extract(hbmp),
                        DepthRenderer.createBlurredBackdrop(hbmp),
                        DepthRenderer.extractEdgeColors(hbmp)
                    )
                    withContext(Dispatchers.Main) {
                        homeBgBitmap = hbmp
                        homeFgBitmap = hfg
                        homeAdaptivePrimary = derived.first.primaryColor
                        homeAdaptiveSecondary = derived.first.secondaryColor
                        homeBlurredBackdrop = derived.second
                        homeEdgeColors = derived.third
                        hasHomePhoto = true
                        hasHomeRawMask = repository.hasHomeRawMask()
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {}
    }

    // Lock Screen Photo Picker (with automatic AI subject segmentation)
    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            processingMessage = "Memuat foto Lock..."
            statusBanner = null
            try {
                val loaded = SubjectSegmenterHelper.loadScaledBitmapFromUri(context, uri)
                val seg = SubjectSegmenterHelper.segmentSubject(
                    context = context,
                    sourceBitmap = loaded,
                    threshold = config.maskThreshold,
                    feather = config.maskFeather,
                    onStatus = { msg -> processingMessage = msg }
                )
                withContext(Dispatchers.IO) {
                    repository.saveUserBackground(seg.background)
                    repository.saveRawConfidenceMask(seg.rawConfidenceMask, alsoSaveAiBackup = true)
                    repository.saveUserForeground(seg.foregroundCutout)
                }
                val derived = withContext(Dispatchers.Default) {
                    Triple(
                        ColorPaletteExtractor.extract(seg.background),
                        DepthRenderer.createBlurredBackdrop(seg.background),
                        DepthRenderer.extractEdgeColors(seg.background)
                    )
                }
                bgBitmap = seg.background
                fgBitmap = seg.foregroundCutout
                adaptivePrimary = derived.first.primaryColor
                adaptiveSecondary = derived.first.secondaryColor
                blurredBackdrop = derived.second
                edgeColors = derived.third
                hasUserPhoto = true
                hasRawMask = true
                statusBanner = seg.message
                previewHomeScreen = false
                updateConfig(
                    config.copy(
                        source = WallpaperSource.USER_PHOTO,
                        depthEnabled = true,
                        photoScale = 1.0f,
                        photoOffsetX = 0.0f,
                        photoOffsetY = 0.0f,
                        imageRevision = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                statusBanner = "Gagal memproses foto: ${e.localizedMessage ?: "format tidak didukung"}"
            } finally {
                isProcessing = false
            }
        }
    }

    // Home Screen Photo Picker (with automatic AI subject segmentation for FULL Home Depth Clock!)
    val pickHomePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            processingMessage = "Memuat foto Home..."
            try {
                val loaded = SubjectSegmenterHelper.loadScaledBitmapFromUri(context, uri)
                val seg = SubjectSegmenterHelper.segmentSubject(
                    context = context,
                    sourceBitmap = loaded,
                    threshold = config.homeMaskThreshold,
                    feather = config.homeMaskFeather,
                    onStatus = { msg -> processingMessage = msg }
                )
                withContext(Dispatchers.IO) {
                    repository.saveHomeBackground(seg.background)
                    repository.saveHomeRawConfidenceMask(seg.rawConfidenceMask, alsoSaveAiBackup = true)
                    repository.saveHomeForeground(seg.foregroundCutout)
                }
                val derived = withContext(Dispatchers.Default) {
                    Triple(
                        ColorPaletteExtractor.extract(seg.background),
                        DepthRenderer.createBlurredBackdrop(seg.background),
                        DepthRenderer.extractEdgeColors(seg.background)
                    )
                }
                homeBgBitmap = seg.background
                homeFgBitmap = seg.foregroundCutout
                homeAdaptivePrimary = derived.first.primaryColor
                homeAdaptiveSecondary = derived.first.secondaryColor
                homeBlurredBackdrop = derived.second
                homeEdgeColors = derived.third
                hasHomePhoto = true
                hasHomeRawMask = true
                previewHomeScreen = true
                Toast.makeText(context, "Foto Home & efek Depth siap!", Toast.LENGTH_SHORT).show()
                updateConfig(
                    config.copy(
                        useCustomHomeWallpaper = true,
                        homeDepthEnabled = true,
                        lockScreenOnlyClock = false,
                        homeBlurAmount = 0f,
                        homePhotoScale = 1.0f,
                        homePhotoOffsetX = 0.0f,
                        homePhotoOffsetY = 0.0f,
                        homeImageRevision = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Gagal memuat foto Home: ${e.localizedMessage ?: "format tidak didukung"}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                isProcessing = false
            }
        }
    }

    // Manual transparent PNG cutout picker for Lock Screen
    val pickCutoutLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            processingMessage = "Memasang cutout PNG..."
            try {
                val cutout = SubjectSegmenterHelper.loadScaledBitmapFromUri(context, uri)
                val applied = withContext(Dispatchers.IO) {
                    repository.applyManualCutout(cutout)
                }
                fgBitmap = applied
                hasRawMask = false
                statusBanner = "Cutout PNG manual berhasil diterapkan!"
                updateConfig(
                    config.copy(
                        source = WallpaperSource.USER_PHOTO,
                        depthEnabled = true,
                        imageRevision = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                statusBanner = "Gagal memuat cutout PNG: ${e.localizedMessage ?: "error"}"
            } finally {
                isProcessing = false
            }
        }
    }

    // Custom .ttf / .otf Font importers
    val pickClockFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) { repository.importFontFromUri(uri, forDate = false) }
            if (ok) {
                val tf = withContext(Dispatchers.IO) { repository.loadCustomClockTypeface() }
                customClockTypeface = tf
                hasCustomClockFont = tf != null
                Toast.makeText(context, "Font jam berhasil diimpor!", Toast.LENGTH_SHORT).show()
                updateConfig(
                    config.copy(
                        clockFontFamily = ClockFontFamily.CUSTOM_FILE,
                        fontRevision = System.currentTimeMillis()
                    )
                )
            } else {
                Toast.makeText(context, "File font tidak valid. Pilih file .ttf atau .otf.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val pickDateFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) { repository.importFontFromUri(uri, forDate = true) }
            if (ok) {
                val tf = withContext(Dispatchers.IO) { repository.loadCustomDateTypeface() }
                customDateTypeface = tf
                hasCustomDateFont = tf != null
                Toast.makeText(context, "Font tanggal berhasil diimpor!", Toast.LENGTH_SHORT).show()
                updateConfig(
                    config.copy(
                        dateFontFamily = ClockFontFamily.CUSTOM_FILE,
                        fontRevision = System.currentTimeMillis()
                    )
                )
            } else {
                Toast.makeText(context, "File font tidak valid. Pilih file .ttf atau .otf.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // PNG / transparent sticker importer for Hias tab (auto-downscaled to 512px for ultra-low RAM)
    val pickStickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            processingMessage = "Menambahkan stiker PNG..."
            try {
                val rawBmp = SubjectSegmenterHelper.loadScaledBitmapFromUri(context, uri)
                val newId = UUID.randomUUID().toString().take(8)
                val fileName = withContext(Dispatchers.IO) {
                    repository.saveStickerBitmap(rawBmp, newId)
                }
                if (!rawBmp.isRecycled) rawBmp.recycle()
                val newItem = DecorationItem(
                    id = newId,
                    type = DecorationType.PNG_STICKER,
                    imageFileName = fileName,
                    posX = 0.50f,
                    posY = 0.30f,
                    sizeScale = 1.0f,
                    depthLayer = DecorDepthLayer.BEHIND_SUBJECT,
                    targetScreen = if (previewHomeScreen) DecorTargetScreen.HOME_ONLY else DecorTargetScreen.LOCK_ONLY
                )
                val savedMap = withContext(Dispatchers.IO) {
                    repository.loadStickerBitmaps(listOf(newItem))
                }
                stickerBitmaps = stickerBitmaps + savedMap
                selectedDecorId = newItem.id
                updateDecorations(decorations + newItem)
                Toast.makeText(context, "Stiker PNG ditambahkan! Seret untuk mengatur posisi.", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Gagal memuat stiker: ${e.localizedMessage ?: "format tidak didukung"}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                isProcessing = false
            }
        }
    }

    fun openMaskBrushEditor(isForHome: Boolean) {
        val currentBg = if (isForHome) homeBgBitmap else bgBitmap
        if (currentBg == null) return
        val currentFg = if (isForHome) homeFgBitmap else fgBitmap

        scope.launch {
            isProcessing = true
            processingMessage = if (isForHome) "Membuka Kuas Home..." else "Membuka Kuas Depth..."
            val masks = withContext(Dispatchers.Default) {
                val startMask = if (currentFg != null && !currentFg.isRecycled) {
                    repository.extractAlphaMaskFromForeground(currentFg)
                } else {
                    val raw = if (isForHome) repository.loadHomeRawConfidenceMask() else repository.loadRawConfidenceMask()
                    raw ?: Bitmap.createBitmap(currentBg.width, currentBg.height, Bitmap.Config.ARGB_8888)
                }
                val aiBackup = if (isForHome) repository.loadHomeAiBackupMask() else repository.loadAiBackupMask()
                Pair(startMask, aiBackup)
            }
            maskBrushIsForHome = isForHome
            brushInitialMask = masks.first
            brushAiResetMask = masks.second
            isProcessing = false
            showMaskBrushEditor = true
        }
    }

    fun launchLiveWallpaperPicker() {
        repository.saveConfig(config, notifyWallpaper = true)
        val component = ComponentName(context, DepthWallpaperService::class.java)
        val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        try {
            context.startActivity(directIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "Buka Pengaturan → Wallpaper & gaya → Wallpaper Live → DepthClock",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Decide what dragging directly on the preview moves (Decoration, Day/Date, Home Clock, or Lock Clock!)
    val selectedDecor = decorations.firstOrNull { it.id == selectedDecorId }
    val isDraggingDecor = EditorTab.entries[selectedTab] == EditorTab.DECOR && selectedDecor != null
    val isDraggingDate = !isDraggingDecor &&
        !previewHomeScreen &&
        EditorTab.entries[selectedTab] == EditorTab.CLOCK &&
        clockSubTab == 1 &&
        config.dateFreePosition
    val isDraggingHomeClock = !isDraggingDecor &&
        previewHomeScreen &&
        config.useCustomHomeWallpaper &&
        homeBgBitmap != null

    val dragLabel = when {
        isDraggingDecor -> "Seret hias"
        isDraggingDate -> "Seret tgl"
        isDraggingHomeClock -> "Seret jam"
        else -> "Seret jam"
    }
    val dragPosX = when {
        isDraggingDecor -> selectedDecor?.posX ?: 0.50f
        isDraggingDate -> config.datePosX
        isDraggingHomeClock -> config.homeClockPosX
        else -> config.clockPosX
    }
    val dragPosY = when {
        isDraggingDecor -> selectedDecor?.posY ?: 0.28f
        isDraggingDate -> config.datePosY
        isDraggingHomeClock -> config.homeClockPosY
        else -> config.clockPosY
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "DepthClock",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "iOS & HyperOS Depth · Galaxy S23",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { showSamsungGuide = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "Panduan Samsung S23",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                    Button(
                        onClick = { launchLiveWallpaperPicker() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Terapkan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Upper Live Interactive S23 Preview
            LivePreviewCanvas(
                config = config,
                background = bgBitmap,
                foreground = fgBitmap,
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
                isProcessing = isProcessing,
                processingMessage = processingMessage,
                previewHomeScreen = previewHomeScreen,
                dragLabel = dragLabel,
                dragPosX = dragPosX,
                dragPosY = dragPosY,
                onTogglePreviewMode = { previewHomeScreen = !previewHomeScreen },
                onTargetDragged = { nx, ny ->
                    when {
                        isDraggingDecor && selectedDecor != null -> {
                            val updated = decorations.map { item ->
                                if (item.id == selectedDecor.id) {
                                    item.copy(
                                        posX = nx.coerceIn(0.05f, 0.95f),
                                        posY = ny.coerceIn(0.05f, 0.95f)
                                    )
                                } else {
                                    item
                                }
                            }
                            updateDecorations(updated)
                        }
                        isDraggingDate -> updateConfig(config.copy(datePosX = nx, datePosY = ny))
                        isDraggingHomeClock -> updateConfig(
                            config.copy(
                                homeClockPosX = nx.coerceIn(0.12f, 0.88f),
                                homeClockPosY = ny.coerceIn(0.08f, 0.78f)
                            )
                        )
                        else -> updateConfig(
                            config.copy(
                                clockPosX = nx.coerceIn(0.12f, 0.88f),
                                clockPosY = ny.coerceIn(0.08f, 0.78f)
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.47f)
                    .padding(vertical = 6.dp)
            )

            // Lower Studio Control Sheet
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.53f)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        EditorTab.entries.forEachIndexed { idx, tab ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = {
                                    selectedTab = idx
                                    when (tab) {
                                        EditorTab.HOME -> previewHomeScreen = true
                                        EditorTab.PHOTO, EditorTab.CLOCK -> previewHomeScreen = false
                                        EditorTab.DECOR, EditorTab.BATTERY -> Unit
                                    }
                                },
                                text = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        when (EditorTab.entries[selectedTab]) {
                            EditorTab.PHOTO -> PhotoAndDepthPanel(
                                config = config,
                                hasUserPhoto = hasUserPhoto,
                                hasRawMask = hasRawMask,
                                statusBanner = statusBanner,
                                onPickPhoto = {
                                    pickPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onImportCutout = { pickCutoutLauncher.launch("image/png") },
                                onSelectDemo = { src ->
                                    statusBanner = null
                                    updateConfig(config.copy(source = src))
                                },
                                onFitWidth = {
                                    val bmp = bgBitmap
                                    if (bmp != null) {
                                        val fitScale = DepthRenderer.computeFitWidthScale(
                                            srcW = bmp.width,
                                            srcH = bmp.height,
                                            dstW = 1080,
                                            dstH = 2340
                                        )
                                        updateConfig(
                                            config.copy(
                                                photoScale = fitScale,
                                                photoOffsetX = 0f
                                            )
                                        )
                                    }
                                },
                                onOpenMaskBrush = { openMaskBrushEditor(isForHome = false) },
                                onConfigChange = { updateConfig(it) },
                                onRebuildMask = { threshold, feather ->
                                    scope.launch {
                                        isProcessing = true
                                        processingMessage = "Menyesuaikan tepi objek..."
                                        val rebuilt = withContext(Dispatchers.Default) {
                                            repository.rebuildForegroundFromRawMask(threshold, feather, isHome = false)
                                        }
                                        if (rebuilt != null) {
                                            fgBitmap = rebuilt
                                            updateConfig(
                                                config.copy(
                                                    maskThreshold = threshold,
                                                    maskFeather = feather,
                                                    imageRevision = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                        isProcessing = false
                                    }
                                }
                            )

                            EditorTab.CLOCK -> ClockStylePanel(
                                config = config,
                                clockSubTab = clockSubTab,
                                hasCustomClockFont = hasCustomClockFont,
                                hasCustomDateFont = hasCustomDateFont,
                                onSelectClockSubTab = { clockSubTab = it },
                                onImportClockFont = { pickClockFontLauncher.launch("*/*") },
                                onImportDateFont = { pickDateFontLauncher.launch("*/*") },
                                onConfigChange = { updateConfig(it) }
                            )

                            EditorTab.DECOR -> DecorationsPanel(
                                decorations = decorations,
                                stickerBitmaps = stickerBitmaps,
                                selectedId = selectedDecorId,
                                previewHomeScreen = previewHomeScreen,
                                onSelect = { selectedDecorId = it },
                                onAddIcon = { preset ->
                                    val offsetIdx = decorations.size % 5
                                    val item = DecorationItem(
                                        id = UUID.randomUUID().toString().take(8),
                                        type = DecorationType.ICON,
                                        iconPreset = preset,
                                        posX = (0.32f + offsetIdx * 0.09f).coerceIn(0.15f, 0.85f),
                                        posY = (0.20f + (offsetIdx % 3) * 0.08f).coerceIn(0.12f, 0.72f),
                                        depthLayer = DecorDepthLayer.BEHIND_SUBJECT,
                                        targetScreen = if (previewHomeScreen) DecorTargetScreen.HOME_ONLY else DecorTargetScreen.LOCK_ONLY
                                    )
                                    selectedDecorId = item.id
                                    updateDecorations(decorations + item)
                                },
                                onAddTextEmoji = { text ->
                                    val item = DecorationItem(
                                        id = UUID.randomUUID().toString().take(8),
                                        type = DecorationType.TEXT_EMOJI,
                                        text = text,
                                        posX = 0.50f,
                                        posY = 0.24f,
                                        sizeScale = 1.0f,
                                        depthLayer = DecorDepthLayer.BEHIND_SUBJECT,
                                        targetScreen = if (previewHomeScreen) DecorTargetScreen.HOME_ONLY else DecorTargetScreen.LOCK_ONLY
                                    )
                                    selectedDecorId = item.id
                                    updateDecorations(decorations + item)
                                },
                                onImportPngSticker = { pickStickerLauncher.launch("image/*") },
                                onUpdateItem = { updatedItem ->
                                    updateDecorations(
                                        decorations.map { if (it.id == updatedItem.id) updatedItem else it }
                                    )
                                },
                                onDuplicateItem = { src ->
                                    val dup = src.copy(
                                        id = UUID.randomUUID().toString().take(8),
                                        posX = (src.posX + 0.08f).coerceIn(0.05f, 0.95f),
                                        posY = (src.posY + 0.06f).coerceIn(0.05f, 0.95f)
                                    )
                                    selectedDecorId = dup.id
                                    updateDecorations(decorations + dup)
                                },
                                onDeleteItem = { target ->
                                    val remaining = decorations.filterNot { it.id == target.id }
                                    if (target.imageFileName.isNotEmpty() && remaining.none { it.imageFileName == target.imageFileName }) {
                                        val fileToDelete = target.imageFileName
                                        stickerBitmaps = stickerBitmaps - fileToDelete
                                        scope.launch(Dispatchers.IO) {
                                            repository.deleteStickerFile(fileToDelete)
                                        }
                                    }
                                    if (selectedDecorId == target.id) {
                                        selectedDecorId = remaining.firstOrNull()?.id
                                    }
                                    updateDecorations(remaining)
                                }
                            )

                            EditorTab.HOME -> HomeScreenPanel(
                                config = config,
                                hasHomePhoto = hasHomePhoto,
                                hasHomeRawMask = hasHomeRawMask,
                                onPickHomePhoto = {
                                    pickHomePhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onFitHomeWidth = {
                                    val hbmp = homeBgBitmap
                                    if (hbmp != null) {
                                        val fitScale = DepthRenderer.computeFitWidthScale(
                                            srcW = hbmp.width,
                                            srcH = hbmp.height,
                                            dstW = 1080,
                                            dstH = 2340
                                        )
                                        updateConfig(
                                            config.copy(
                                                homePhotoScale = fitScale,
                                                homePhotoOffsetX = 0f
                                            )
                                        )
                                    }
                                },
                                onOpenHomeMaskBrush = { openMaskBrushEditor(isForHome = true) },
                                onRebuildHomeMask = { threshold, feather ->
                                    scope.launch {
                                        isProcessing = true
                                        processingMessage = "Menyesuaikan depth Home..."
                                        val rebuilt = withContext(Dispatchers.Default) {
                                            repository.rebuildForegroundFromRawMask(threshold, feather, isHome = true)
                                        }
                                        if (rebuilt != null) {
                                            homeFgBitmap = rebuilt
                                            updateConfig(
                                                config.copy(
                                                    homeMaskThreshold = threshold,
                                                    homeMaskFeather = feather,
                                                    homeImageRevision = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                        isProcessing = false
                                    }
                                },
                                onConfigChange = { updateConfig(it) }
                            )

                            EditorTab.BATTERY -> BatteryAndS23Panel(
                                config = config,
                                onConfigChange = { updateConfig(it) },
                                onOpenSamsungGuide = { showSamsungGuide = true }
                            )
                        }
                    }
                }
            }
        }

        if (showMaskBrushEditor && brushInitialMask != null) {
            val activeBrushBg = if (maskBrushIsForHome) homeBgBitmap else bgBitmap
            if (activeBrushBg != null) {
                MaskBrushEditorDialog(
                    background = activeBrushBg,
                    initialMask = brushInitialMask!!,
                    aiResetMask = brushAiResetMask,
                    config = config,
                    adaptivePrimary = if (maskBrushIsForHome) homeAdaptivePrimary else adaptivePrimary,
                    adaptiveSecondary = if (maskBrushIsForHome) homeAdaptiveSecondary else adaptiveSecondary,
                    blurredBackdrop = if (maskBrushIsForHome) homeBlurredBackdrop else blurredBackdrop,
                    edgeColors = if (maskBrushIsForHome) homeEdgeColors else edgeColors,
                    customClockTypeface = customClockTypeface,
                    customDateTypeface = customDateTypeface,
                    decorations = decorations,
                    stickerBitmaps = stickerBitmaps,
                    isForHome = maskBrushIsForHome,
                    onDismiss = { showMaskBrushEditor = false },
                    onSaveEditedMask = { editedMask ->
                        val forHome = maskBrushIsForHome
                        showMaskBrushEditor = false
                        scope.launch {
                            isProcessing = true
                            processingMessage = "Menyimpan perbaikan depth..."
                            val updatedFg = withContext(Dispatchers.Default) {
                                repository.applyDirectAlphaMaskAndSave(editedMask, isHome = forHome)
                            }
                            if (!editedMask.isRecycled) editedMask.recycle()
                            if (updatedFg != null) {
                                if (forHome) {
                                    homeFgBitmap = updatedFg
                                    hasHomeRawMask = true
                                    updateConfig(
                                        config.copy(
                                            homeDepthEnabled = true,
                                            homeImageRevision = System.currentTimeMillis()
                                        )
                                    )
                                    Toast.makeText(context, "Area depth Home diperbarui!", Toast.LENGTH_SHORT).show()
                                } else {
                                    fgBitmap = updatedFg
                                    hasRawMask = true
                                    statusBanner = "Area depth berhasil diperbaiki dengan kuas!"
                                    updateConfig(
                                        config.copy(
                                            depthEnabled = true,
                                            imageRevision = System.currentTimeMillis()
                                        )
                                    )
                                }
                            }
                            isProcessing = false
                        }
                    }
                )
            }
        }

        if (showSamsungGuide) {
            SamsungGuideSheet(onDismiss = { showSamsungGuide = false })
        }
    }
}
