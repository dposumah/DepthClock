package com.depthclock.wallpaper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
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
import com.depthclock.wallpaper.model.WallpaperConfig
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.sin

/**
 * Interactive Galaxy S23 (9:19.5) live Lock/Home screen preview canvas.
 * Drag directly on the preview to reposition the clock smoothly.
 */
@Composable
fun LivePreviewCanvas(
    config: WallpaperConfig,
    background: Bitmap?,
    foreground: Bitmap?,
    adaptivePrimary: Int?,
    adaptiveSecondary: Int?,
    isProcessing: Boolean,
    processingMessage: String,
    previewHomeScreen: Boolean,
    onTogglePreviewMode: () -> Unit,
    onClockDragged: (newPosX: Float, newPosY: Float) -> Unit,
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

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Galaxy S23 phone bezel silhouette (1080x2340 => 9:19.5)
        Box(
            modifier = Modifier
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
                    .pointerInput(config.clockPosX, config.clockPosY, previewHomeScreen) {
                        if (previewHomeScreen && config.lockScreenOnlyClock) return@pointerInput
                        var curX = config.clockPosX
                        var curY = config.clockPosY
                        detectDragGestures(
                            onDragStart = {
                                curX = config.clockPosX
                                curY = config.clockPosY
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                curX = (curX + dragAmount.x / size.width.toFloat()).coerceIn(0.12f, 0.88f)
                                curY = (curY + dragAmount.y / size.height.toFloat()).coerceIn(0.08f, 0.70f)
                                onClockDragged(curX, curY)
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
                    .padding(top = 7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF050505))
                    .border(0.6.dp, Color(0xFF1F2937), CircleShape)
            )

            // Galaxy S23 ultrasonic fingerprint guide (Lock Screen preview only)
            if (!previewHomeScreen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 26.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0x33000000))
                        .border(1.dp, Color(0x55FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = Color(0xAAFFFFFF),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Lock/Home Preview Toggle Pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x990B1120))
                    .border(0.8.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                    .clickable { onTogglePreviewMode() }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (previewHomeScreen) Icons.Rounded.Home else Icons.Rounded.Lock,
                    contentDescription = "Mode Preview",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = if (previewHomeScreen) "Home" else "Lock",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Battery / 3D status indicator pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 18.dp, start = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x990B1120))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (config.parallaxEnabled) Icons.Rounded.ViewInAr else Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (config.parallaxEnabled) Color(0xFF38BDF8) else Color(0xFF4ADE80),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = if (config.parallaxEnabled) "3D" else "Eco",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Drag hint pill at bottom
            if (!previewHomeScreen && !isProcessing) {
                Text(
                    text = "Geser jam langsung",
                    color = Color(0xCCFFFFFF),
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                )
            }

            // Processing overlay during AI subject segmentation
            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xBB050811)),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.layout.Column(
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
    }
}
