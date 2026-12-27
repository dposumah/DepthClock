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
import androidx.compose.foundation.layout.height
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
    PHOTO("Foto", Icons.Rounded.Layers),
    CLOCK("Jam", Icons.Rounded.Schedule),
    COLOR("Warna", Icons.Rounded.Palette),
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

    // Persist config updates & notify live wallpaper
    fun updateConfig(newConfig: WallpaperConfig) {
        config = newConfig
        repository.saveConfig(newConfig, notifyWallpaper = true)
    }

    // Load preview bitmaps whenever source changes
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

    DisposableEffect(Unit) {
        onDispose {
            // Let Compose & GC reclaim preview bitmaps cleanly
        }
    }

    // Photo Picker launcher (no READ_EXTERNAL_STORAGE permission needed!)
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
                    repository.saveRawConfidenceMask(seg.rawConfidenceMask)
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
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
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

    if (showSamsungGuide) {
        SamsungGuideSheet(onDismiss = { showSamsungGuide = false })
    }
}
