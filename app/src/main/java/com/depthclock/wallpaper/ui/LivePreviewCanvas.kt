package com.depthclock.wallpaper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.WallpaperConfig
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.sin

/**
 * Interactive Galaxy S23 (9:19.5) live Lock/Home screen preview canvas.
 * Status badges and controls sit neatly OUTSIDE the phone bezel so the clock is 100% unobstructed.
 */
@Composable
fun LivePreviewCanvas(
    config: WallpaperConfig,
    background: Bitmap?,
    foreground: Bitmap?,
    adaptivePrimary: Int?,
    adaptiveSecondary: Int?,
    blurredBackdrop: Bitmap?,
    edgeColors: DepthRenderer.EdgeColors?,
    homeBackground: Bitmap?,
    homeForeground: Bitmap?,
    homeBlurredBackdrop: Bitmap?,
    homeEdgeColors: DepthRenderer.EdgeColors?,
    homeAdaptivePrimary: Int?,
    homeAdaptiveSecondary: Int?,
    customClockTypeface: android.graphics.Typeface?,
    customDateTypeface: android.graphics.Typeface?,
    decorations: List<DecorationItem> = emptyList(),
    stickerBitmaps: Map<String, Bitmap> = emptyMap(),
    isProcessing: Boolean,
    processingMessage: String,
    previewHomeScreen: Boolean,
    dragLabel: String,
    dragPosX: Float,
    dragPosY: Float,
    onTogglePreviewMode: () -> Unit,
    onTargetDragged: (newPosX: Float, newPosY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // Tick once every 15s in preview so clock stays live
    var timeTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            timeTick = System.currentTimeMillis()
        }
    }

    // Subtle simulated tilt demonstration inside preview when Parallax is enabled
    var demoTiltX by remember { mutableFloatStateOf(0f) }
    var demoTiltY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(config.parallaxEnabled) {
        if (!config.parallaxEnabled) {
            demoTiltX = 0f
            demoTiltY = 0f
        } else {
            var phase = 0f
            while (true) {
                phase += 0.08f
                demoTiltX = sin(phase) * 0.72f
                demoTiltY = sin(phase * 0.7f) * 0.45f
                delay(42L)
            }
        }
    }

    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Left side indicator column (outside phone frame so clock is never obscured)
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF131B2B))
                    .border(0.8.dp, Color(0xFF28354E), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (config.parallaxEnabled) Icons.Rounded.ViewInAr else Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (config.parallaxEnabled) Color(0xFF38BDF8) else Color(0xFF4ADE80),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (config.parallaxEnabled) "3D Aktif" else "Eco 0%",
                    color = Color(0xFFE2E8F0),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!(previewHomeScreen && config.lockScreenOnlyClock)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF131B2B))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenWith,
                        contentDescription = null,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = dragLabel,
                        color = Color(0xFF94A3B8),
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Center: Clean Galaxy S23 phone bezel silhouette (1080x2340 => 9:19.5)
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxHeight()
                .aspectRatio(9f / 19.5f)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.Black)
                .border(
                    width = 2.dp,
                    color = Color(0xFF334155),
                    shape = RoundedCornerShape(28.dp)
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dragPosX, dragPosY, dragLabel, previewHomeScreen, config.lockScreenOnlyClock) {
                        if (previewHomeScreen && config.lockScreenOnlyClock) return@pointerInput
                        var curX = dragPosX
                        var curY = dragPosY
                        detectDragGestures(
                            onDragStart = {
                                curX = dragPosX
                                curY = dragPosY
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                curX = (curX + dragAmount.x / size.width.toFloat()).coerceIn(0.08f, 0.92f)
                                curY = (curY + dragAmount.y / size.height.toFloat()).coerceIn(0.06f, 0.86f)
                                onTargetDragged(curX, curY)
                            }
                        )
                    }
            ) {
                val cal = Calendar.getInstance().apply { timeInMillis = timeTick }
                drawIntoCanvas { composeCanvas ->
                    DepthRenderer.render(
                        canvas = composeCanvas.nativeCanvas,
                        width = size.width.toInt(),
                        height = size.height.toInt(),
                        background = background,
                        foreground = foreground,
                        config = config,
                        calendar = cal,
                        adaptivePrimary = adaptivePrimary,
                        adaptiveSecondary = adaptiveSecondary,
                        blurredBackdrop = blurredBackdrop,
                        edgeColors = edgeColors,
                        homeBackground = homeBackground,
                        homeForeground = homeForeground,
                        homeBlurredBackdrop = homeBlurredBackdrop,
                        homeEdgeColors = homeEdgeColors,
                        homeAdaptivePrimary = homeAdaptivePrimary,
                        homeAdaptiveSecondary = homeAdaptiveSecondary,
                        customClockTypeface = customClockTypeface,
                        customDateTypeface = customDateTypeface,
                        decorations = decorations,
                        stickerBitmaps = stickerBitmaps,
                        tiltX = demoTiltX,
                        tiltY = demoTiltY,
                        isHomeScreen = previewHomeScreen
                    )
                }
            }

            // Galaxy S23 center punch-hole camera dot
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF050505))
                    .border(0.6.dp, Color(0xFF1F2937), CircleShape)
            )

            // Galaxy S23 ultrasonic fingerprint guide (Lock Screen preview only)
            if (!previewHomeScreen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0x33000000))
                        .border(1.dp, Color(0x55FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = Color(0xAAFFFFFF),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Processing overlay during AI subject segmentation
            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xBB050811)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF60A5FA),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = processingMessage,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Right side preview mode switch (Lock vs Home — 48dp min touch target & >=6.8:1 contrast)
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF17253D))
                    .border(1.dp, Color(0xFF60A5FA), RoundedCornerShape(14.dp))
                    .clickable { onTogglePreviewMode() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (previewHomeScreen) Icons.Rounded.Home else Icons.Rounded.Lock,
                    contentDescription = "Ganti tampilan preview Lock atau Home",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (previewHomeScreen) "Home" else "Lock",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (previewHomeScreen) "Ketuk untuk\ncek Lock" else "Ketuk untuk\ncek Home",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}
