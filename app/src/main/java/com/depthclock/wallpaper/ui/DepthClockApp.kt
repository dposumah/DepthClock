package com.depthclock.wallpaper.ui

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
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
import com.depthclock.wallpaper.model.WallpaperConfig
import com.depthclock.wallpaper.model.WallpaperSource
import com.depthclock.wallpaper.service.DepthWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class EditorTab(val label: String, val icon: ImageVector) {
    PHOTO("Lock", Icons.Rounded.Layers),
    CLOCK("Jam", Icons.Rounded.Schedule),
    COLOR("Warna", Icons.Rounded.Palette),
    HOME("Home", Icons.Rounded.Home),
    BATTERY("S23", Icons.Rounded.BatterySaver)
}

@Composable
fun DepthClockApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { WallpaperRepository(context) }

    var config by remember { mutableStateOf(repository.loadConfig()) }
    var bgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blurredBackdrop by remember { mutableStateOf<Bitmap?>(null) }
    var edgeColors by remember { mutableStateOf<DepthRenderer.EdgeColors?>(null) }

    var homeBgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var homeBlurredBackdrop by remember { mutableStateOf<Bitmap?>(null) }
    var homeEdgeColors by remember { mutableStateOf<DepthRenderer.EdgeColors?>(null) }
    var hasHomePhoto by remember { mutableStateOf(repository.hasHomePhoto()) }

    var adaptivePrimary by remember { mutableStateOf<Int?>(null) }
    var adaptiveSecondary by remember { mutableStateOf<Int?>(null) }
    var hasUserPhoto by remember { mutableStateOf(repository.hasUserPhoto()) }
    var hasRawMask by remember { mutableStateOf(repository.hasRawMask()) }

    var isProcessing by remember { mutableStateOf(false) }
    var processingMessage by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var previewHomeScreen by remember { mutableStateOf(false) }
    var showSamsungGuide by remember { mutableStateOf(false) }

    // Interactive Mask Brush Editor state
    var showMaskBrushEditor by remember { mutableStateOf(false) }
    var brushInitialMask by remember { mutableStateOf<Bitmap?>(null) }
    var brushAiResetMask by remember { mutableStateOf<Bitmap?>(null) }

    // Persist config updates & notify live wallpaper
    fun updateConfig(newConfig: WallpaperConfig) {
        config = newConfig
        repository.saveConfig(newConfig, notifyWallpaper = true)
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

    // Load dedicated Home Screen photo on startup if present
    LaunchedEffect(Unit) {
        if (repository.hasHomePhoto()) {
            val hbmp = withContext(Dispatchers.IO) {
                repository.loadHomeBackground(preferLowMemory = false)
            }
            if (hbmp != null) {
                val derived = withContext(Dispatchers.Default) {
                    Pair(
                        DepthRenderer.createBlurredBackdrop(hbmp),
                        DepthRenderer.extractEdgeColors(hbmp)
                    )
                }
                homeBgBitmap = hbmp
                homeBlurredBackdrop = derived.first
                homeEdgeColors = derived.second
                hasHomePhoto = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Let Compose & GC reclaim preview bitmaps cleanly
        }
    }

    // Lock Screen Photo Picker launcher (no READ_EXTERNAL_STORAGE permission needed!)
    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            processingMessage = "Memuat foto..."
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

    // Dedicated Home Screen Photo Picker launcher
    val pickHomePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            processingMessage = "Memuat foto Home..."
            try {
                val loaded = SubjectSegmenterHelper.loadScaledBitmapFromUri(context, uri)
                withContext(Dispatchers.IO) {
                    repository.saveHomeBackground(loaded)
                }
                val derived = withContext(Dispatchers.Default) {
                    Pair(
                        DepthRenderer.createBlurredBackdrop(loaded),
                        DepthRenderer.extractEdgeColors(loaded)
                    )
                }
                homeBgBitmap = loaded
                homeBlurredBackdrop = derived.first
                homeEdgeColors = derived.second
                hasHomePhoto = true
                previewHomeScreen = true
                updateConfig(
                    config.copy(
                        useCustomHomeWallpaper = true,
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

    // Manual transparent PNG cutout picker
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

    fun openMaskBrushEditor() {
        val currentBg = bgBitmap ?: return
        val currentFg = fgBitmap
        scope.launch {
            isProcessing = true
            processingMessage = "Membuka Kuas Depth..."
            val masks = withContext(Dispatchers.Default) {
                val startMask = if (currentFg != null && !currentFg.isRecycled) {
                    repository.extractAlphaMaskFromForeground(currentFg)
                } else {
                    repository.loadRawConfidenceMask()
                        ?: Bitmap.createBitmap(currentBg.width, currentBg.height, Bitmap.Config.ARGB_8888)
                }
                val aiBackup = repository.loadAiBackupMask()
                Pair(startMask, aiBackup)
            }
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

        // Upper Live Interactive S23 Preview (takes ~47% height)
        LivePreviewCanvas(
            config = config,
            background = bgBitmap,
            foreground = fgBitmap,
            adaptivePrimary = adaptivePrimary,
            adaptiveSecondary = adaptiveSecondary,
            blurredBackdrop = blurredBackdrop,
            edgeColors = edgeColors,
            homeBackground = homeBgBitmap,
            homeBlurredBackdrop = homeBlurredBackdrop,
            homeEdgeColors = homeEdgeColors,
            isProcessing = isProcessing,
            processingMessage = processingMessage,
            previewHomeScreen = previewHomeScreen,
            onTogglePreviewMode = { previewHomeScreen = !previewHomeScreen },
            onClockDragged = { nx, ny ->
                updateConfig(config.copy(clockPosX = nx, clockPosY = ny))
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.47f)
                .padding(vertical = 6.dp)
        )

        // Lower Studio Control Sheet (takes ~53% height)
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
                                // Auto-focus preview on Home when opening Home tab, and Lock for Lock/Clock/Color
                                when (tab) {
                                    EditorTab.HOME -> previewHomeScreen = true
                                    EditorTab.PHOTO, EditorTab.CLOCK, EditorTab.COLOR -> previewHomeScreen = false
                                    EditorTab.BATTERY -> Unit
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
                            onOpenMaskBrush = { openMaskBrushEditor() },
                            onConfigChange = { updateConfig(it) },
                            onRebuildMask = { threshold, feather ->
                                scope.launch {
                                    isProcessing = true
                                    processingMessage = "Menyesuaikan tepi objek..."
                                    val rebuilt = withContext(Dispatchers.Default) {
                                        repository.rebuildForegroundFromRawMask(threshold, feather)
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
                            onConfigChange = { updateConfig(it) }
                        )

                        EditorTab.COLOR -> ColorAndGlassPanel(
                            config = config,
                            onConfigChange = { updateConfig(it) }
                        )

                        EditorTab.HOME -> HomeScreenPanel(
                            config = config,
                            hasHomePhoto = hasHomePhoto,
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

    if (showMaskBrushEditor && bgBitmap != null && brushInitialMask != null) {
        MaskBrushEditorDialog(
            background = bgBitmap!!,
            initialMask = brushInitialMask!!,
            aiResetMask = brushAiResetMask,
            config = config,
            adaptivePrimary = adaptivePrimary,
            adaptiveSecondary = adaptiveSecondary,
            blurredBackdrop = blurredBackdrop,
            edgeColors = edgeColors,
            onDismiss = { showMaskBrushEditor = false },
            onSaveEditedMask = { editedMask ->
                showMaskBrushEditor = false
                scope.launch {
                    isProcessing = true
                    processingMessage = "Menyimpan perbaikan depth..."
                    val updatedFg = withContext(Dispatchers.Default) {
                        repository.applyDirectAlphaMaskAndSave(editedMask)
                    }
                    if (!editedMask.isRecycled) editedMask.recycle()
                    if (updatedFg != null) {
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
                    isProcessing = false
                }
            }
        )
    }

    if (showSamsungGuide) {
        SamsungGuideSheet(onDismiss = { showSamsungGuide = false })
    }
    }
}
