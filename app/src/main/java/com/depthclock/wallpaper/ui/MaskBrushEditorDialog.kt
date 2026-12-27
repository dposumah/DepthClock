package com.depthclock.wallpaper.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.model.WallpaperConfig
import java.util.Calendar
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class BrushTool(val label: String) {
    ADD_FRONT("+ Depan"),
    ERASE_BACK("− Belakang"),
    PAN("Geser")
}

/**
 * Full-screen interactive Mask Refine Brush studio.
 * Lets the user paint over thin accessories (bando, hats, glasses, hair) so they
 * immediately pop cleanly IN FRONT OF the Lock Screen clock in real time!
 */
@Composable
fun MaskBrushEditorDialog(
    background: Bitmap,
    initialMask: Bitmap,
    aiResetMask: Bitmap?,
    config: WallpaperConfig,
    adaptivePrimary: Int?,
    adaptiveSecondary: Int?,
    blurredBackdrop: Bitmap?,
    edgeColors: DepthRenderer.EdgeColors?,
    onDismiss: () -> Unit,
    onSaveEditedMask: (Bitmap) -> Unit
) {
    val bmpW = background.width
    val bmpH = background.height

    // Fast in-memory pixel buffers for 120fps dirty-rect brush painting
    val bgPixels = remember(background) {
        IntArray(bmpW * bmpH).also { background.getPixels(it, 0, bmpW, 0, 0, bmpW, bmpH) }
    }

    val alphaBytes = remember(initialMask) {
        val scaled = if (initialMask.width != bmpW || initialMask.height != bmpH) {
            Bitmap.createScaledBitmap(initialMask, bmpW, bmpH, true)
        } else {
            initialMask
        }
        val tmp = IntArray(bmpW * bmpH)
        scaled.getPixels(tmp, 0, bmpW, 0, 0, bmpW, bmpH)
        if (scaled !== initialMask) scaled.recycle()
        ByteArray(bmpW * bmpH) { i -> ((tmp[i] ushr 16) and 0xFF).toByte() }
    }

    val workingFg = remember(background, initialMask) {
        val fgPixels = IntArray(bmpW * bmpH) { i ->
            val a = alphaBytes[i].toInt() and 0xFF
            (a shl 24) or (bgPixels[i] and 0x00FFFFFF)
        }
        Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
            setPixels(fgPixels, 0, bmpW, 0, 0, bmpW, bmpH)
        }
    }

    // Cyan highlight overlay bitmap for visual mask clarity
    val highlightBitmap = remember(background, initialMask) {
        val hlPixels = IntArray(bmpW * bmpH) { i ->
            val a = alphaBytes[i].toInt() and 0xFF
            val tintAlpha = (a * 0.34f).toInt()
            (tintAlpha shl 24) or 0x0038BDF8
        }
        Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
            setPixels(hlPixels, 0, bmpW, 0, 0, bmpW, bmpH)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!workingFg.isRecycled) workingFg.recycle()
            if (!highlightBitmap.isRecycled) highlightBitmap.recycle()
        }
    }

    val undoStack = remember { mutableStateListOf<ByteArray>() }
    var activeTool by remember { mutableStateOf(BrushTool.ADD_FRONT) }
    var brushRadiusPx by remember { mutableFloatStateOf(24f) }
    var showHighlight by remember { mutableStateOf(true) }
    var vpZoom by remember { mutableFloatStateOf(1f) }
    var vpPanX by remember { mutableFloatStateOf(0f) }
    var vpPanY by remember { mutableFloatStateOf(0f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var cursorScreenPos by remember { mutableStateOf<Offset?>(null) }
    var redrawTick by remember { mutableIntStateOf(0) }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 10) {
            undoStack.removeAt(0)
        }
        undoStack.add(alphaBytes.copyOf())
    }

    fun rebuildFullVisualBitmaps() {
        val fgPixels = IntArray(bmpW * bmpH)
        val hlPixels = IntArray(bmpW * bmpH)
        for (i in alphaBytes.indices) {
            val a = alphaBytes[i].toInt() and 0xFF
            fgPixels[i] = (a shl 24) or (bgPixels[i] and 0x00FFFFFF)
            val tintA = (a * 0.34f).toInt()
            hlPixels[i] = (tintA shl 24) or 0x0038BDF8
        }
        workingFg.setPixels(fgPixels, 0, bmpW, 0, 0, bmpW, bmpH)
        highlightBitmap.setPixels(hlPixels, 0, bmpW, 0, 0, bmpW, bmpH)
        redrawTick++
    }

    fun screenToBitmap(sx: Float, sy: Float): Pair<Float, Float>? {
        val vw = canvasSize.width
        val vh = canvasSize.height
        if (vw <= 1 || vh <= 1) return null
        val ux = (sx - vw / 2f - vpPanX) / vpZoom + vw / 2f
        val uy = (sy - vh / 2f - vpPanY) / vpZoom + vh / 2f
        val photoRect = RectF()
        DepthRenderer.computePhotoRect(
            srcW = bmpW,
            srcH = bmpH,
            dstW = vw,
            dstH = vh,
            userScale = config.photoScale,
            offsetX = config.photoOffsetX,
            offsetY = config.photoOffsetY,
            outRect = photoRect
        )
        if (photoRect.width() <= 1f || photoRect.height() <= 1f) return null
        val bx = ((ux - photoRect.left) / photoRect.width()) * bmpW
        val by = ((uy - photoRect.top) / photoRect.height()) * bmpH
        return Pair(bx, by)
    }

    fun screenRadiusToBitmapRadius(): Float {
        val vw = canvasSize.width
        val vh = canvasSize.height
        if (vw <= 1 || vh <= 1) return 20f
        val photoRect = RectF()
        DepthRenderer.computePhotoRect(
            srcW = bmpW,
            srcH = bmpH,
            dstW = vw,
            dstH = vh,
            userScale = config.photoScale,
            offsetX = config.photoOffsetX,
            offsetY = config.photoOffsetY,
            outRect = photoRect
        )
        if (photoRect.width() <= 1f) return 20f
        return ((brushRadiusPx / vpZoom) * (bmpW / photoRect.width())).coerceIn(3f, 220f)
    }

    fun paintDab(cx: Float, cy: Float, radius: Float, addFront: Boolean) {
        val rInt = radius.roundToInt().coerceAtLeast(2)
        val x0 = max(0, (cx - rInt).toInt())
        val x1 = min(bmpW - 1, (cx + rInt).toInt())
        val y0 = max(0, (cy - rInt).toInt())
        val y1 = min(bmpH - 1, (cy + rInt).toInt())
        if (x0 > x1 || y0 > y1) return

        val innerR = radius * 0.72f
        val featherRange = max(1f, radius - innerR)
        val rw = x1 - x0 + 1
        val rh = y1 - y0 + 1
        val fgPatch = IntArray(rw * rh)
        val hlPatch = IntArray(rw * rh)

        for (y in y0..y1) {
            val dy = y - cy
            val rowOffset = y * bmpW
            val patchRow = (y - y0) * rw
            for (x in x0..x1) {
                val dx = x - cx
                val dist = hypot(dx, dy)
                val idx = rowOffset + x
                var curA = alphaBytes[idx].toInt() and 0xFF
                if (dist <= radius) {
                    val strength = if (dist <= innerR) {
                        1f
                    } else {
                        val t = 1f - ((dist - innerR) / featherRange).coerceIn(0f, 1f)
                        t * t * (3f - 2f * t)
                    }
                    curA = if (addFront) {
                        max(curA, (strength * 255f).roundToInt().coerceIn(0, 255))
                    } else {
                        min(curA, ((1f - strength) * 255f).roundToInt().coerceIn(0, 255))
                    }
                    alphaBytes[idx] = curA.toByte()
                }
                val pIdx = patchRow + (x - x0)
                fgPatch[pIdx] = (curA shl 24) or (bgPixels[idx] and 0x00FFFFFF)
                val tintA = (curA * 0.34f).toInt()
                hlPatch[pIdx] = (tintA shl 24) or 0x0038BDF8
            }
        }

        workingFg.setPixels(fgPatch, 0, rw, x0, y0, rw, rh)
        highlightBitmap.setPixels(hlPatch, 0, rw, x0, y0, rw, rh)
        redrawTick++
    }

    fun paintSegment(xStart: Float, yStart: Float, xEnd: Float, yEnd: Float, addFront: Boolean) {
        val radius = screenRadiusToBitmapRadius()
        val dist = hypot(xEnd - xStart, yEnd - yStart)
        val step = max(1.5f, radius * 0.30f)
        val steps = max(1, (dist / step).roundToInt())
        for (s in 0..steps) {
            val t = s.toFloat() / steps.toFloat()
            val px = xStart + (xEnd - xStart) * t
            val py = yStart + (yEnd - yStart) * t
            paintDab(px, py, radius, addFront)
        }
    }

    fun setZoomLevel(newZoom: Float) {
        vpZoom = newZoom
        if (newZoom <= 1.01f) {
            vpPanX = 0f
            vpPanY = 0f
        } else {
            // Focus right around the clock/headband zone automatically!
            val vh = canvasSize.height.toFloat()
            val targetClockY = vh * config.clockPosY
            vpPanX = 0f
            vpPanY = ((vh * 0.48f - targetClockY) * (newZoom - 1f)).coerceIn(-vh * 0.65f, vh * 0.65f)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF06080D))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Studio Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Batal", tint = Color(0xFFCBD5E1))
                    }
                    Text(
                        text = "Kuas Depth",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                prev.copyInto(alphaBytes)
                                rebuildFullVisualBitmaps()
                            }
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) Color.White else Color(0xFF475569)
                        )
                    }

                    if (aiResetMask != null) {
                        IconButton(
                            onClick = {
                                pushUndoSnapshot()
                                val scaled = if (aiResetMask.width != bmpW || aiResetMask.height != bmpH) {
                                    Bitmap.createScaledBitmap(aiResetMask, bmpW, bmpH, true)
                                } else {
                                    aiResetMask
                                }
                                val tmp = IntArray(bmpW * bmpH)
                                scaled.getPixels(tmp, 0, bmpW, 0, 0, bmpW, bmpH)
                                if (scaled !== aiResetMask) scaled.recycle()
                                for (i in tmp.indices) {
                                    alphaBytes[i] = ((tmp[i] ushr 16) and 0xFF).toByte()
                                }
                                rebuildFullVisualBitmaps()
                            }
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset AI", tint = Color(0xFFCBD5E1))
                        }
                    }

                    IconButton(onClick = { showHighlight = !showHighlight }) {
                        Icon(
                            imageVector = if (showHighlight) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Highlight Mask",
                            tint = if (showHighlight) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                        )
                    }

                    Button(
                        onClick = {
                            val outPixels = IntArray(bmpW * bmpH) { i ->
                                val a = alphaBytes[i].toInt() and 0xFF
                                (0xFF shl 24) or (a shl 16) or (a shl 8) or a
                            }
                            val resultMask = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                                setPixels(outPixels, 0, bmpW, 0, 0, bmpW, bmpH)
                            }
                            onSaveEditedMask(resultMask)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Center Interactive Painting Canvas (9:19.5 Galaxy S23 frame)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(9f / 19.5f)
                        .clip(RoundedCornerShape(22.dp))
                        .clipToBounds()
                        .background(Color.Black)
                        .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(22.dp))
                        .onSizeChanged { canvasSize = it }
                ) {
                    val hlPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
                    val hlRect = remember { RectF() }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeTool, vpZoom, vpPanX, vpPanY, brushRadiusPx) {
                                detectTapGestures { tapOffset ->
                                    if (activeTool == BrushTool.PAN) return@detectTapGestures
                                    val pt = screenToBitmap(tapOffset.x, tapOffset.y) ?: return@detectTapGestures
                                    pushUndoSnapshot()
                                    paintDab(pt.first, pt.second, screenRadiusToBitmapRadius(), activeTool == BrushTool.ADD_FRONT)
                                }
                            }
                            .pointerInput(activeTool, vpZoom, brushRadiusPx) {
                                var prevBmpPt: Pair<Float, Float>? = null
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        if (activeTool == BrushTool.PAN) {
                                            cursorScreenPos = null
                                        } else {
                                            pushUndoSnapshot()
                                            cursorScreenPos = startOffset
                                            val pt = screenToBitmap(startOffset.x, startOffset.y)
                                            prevBmpPt = pt
                                            if (pt != null) {
                                                paintDab(pt.first, pt.second, screenRadiusToBitmapRadius(), activeTool == BrushTool.ADD_FRONT)
                                            }
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (activeTool == BrushTool.PAN) {
                                            val maxX = canvasSize.width * (vpZoom - 1f) * 0.55f
                                            val maxY = canvasSize.height * (vpZoom - 1f) * 0.55f
                                            vpPanX = (vpPanX + dragAmount.x).coerceIn(-maxX, maxX)
                                            vpPanY = (vpPanY + dragAmount.y).coerceIn(-maxY, maxY)
                                        } else {
                                            cursorScreenPos = change.position
                                            val curPt = screenToBitmap(change.position.x, change.position.y)
                                            if (curPt != null) {
                                                val p = prevBmpPt ?: curPt
                                                paintSegment(p.first, p.second, curPt.first, curPt.second, activeTool == BrushTool.ADD_FRONT)
                                                prevBmpPt = curPt
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        cursorScreenPos = null
                                        prevBmpPt = null
                                    },
                                    onDragCancel = {
                                        cursorScreenPos = null
                                        prevBmpPt = null
                                    }
                                )
                            }
                    ) {
                        // Read redrawTick to trigger recomposition/redraw cleanly
                        @Suppress("UNUSED_VARIABLE")
                        val tick = redrawTick

                        val vw = size.width.toInt()
                        val vh = size.height.toInt()
                        val cal = Calendar.getInstance()

                        drawIntoCanvas { composeCanvas ->
                            val nc = composeCanvas.nativeCanvas
                            nc.save()
                            nc.translate(size.width / 2f + vpPanX, size.height / 2f + vpPanY)
                            nc.scale(vpZoom, vpZoom)
                            nc.translate(-size.width / 2f, -size.height / 2f)

                            DepthRenderer.render(
                                canvas = nc,
                                width = vw,
                                height = vh,
                                background = background,
                                foreground = workingFg,
                                config = config.copy(depthEnabled = true, parallaxEnabled = false),
                                calendar = cal,
                                adaptivePrimary = adaptivePrimary,
                                adaptiveSecondary = adaptiveSecondary,
                                blurredBackdrop = blurredBackdrop,
                                edgeColors = edgeColors,
                                isHomeScreen = false
                            )

                            if (showHighlight) {
                                DepthRenderer.computePhotoRect(
                                    srcW = bmpW,
                                    srcH = bmpH,
                                    dstW = vw,
                                    dstH = vh,
                                    userScale = config.photoScale,
                                    offsetX = config.photoOffsetX,
                                    offsetY = config.photoOffsetY,
                                    outRect = hlRect
                                )
                                nc.drawBitmap(highlightBitmap, null, hlRect, hlPaint)
                            }
                            nc.restore()
                        }

                        // Brush cursor ring while painting
                        cursorScreenPos?.let { pos ->
                            drawCircle(
                                color = if (activeTool == BrushTool.ADD_FRONT) Color(0xFF38BDF8) else Color(0xFFFB7185),
                                radius = brushRadiusPx,
                                center = pos,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }
            }

            // Bottom Brush Controls Dock
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tip: Pilih zoom 2x/3x lalu goreskan '+ Depan' di atas bando agar muncul di depan jam.",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )

                    // Tool selector + Zoom selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BrushTool.entries.forEach { tool ->
                                val selected = activeTool == tool
                                FilterChip(
                                    selected = selected,
                                    onClick = { activeTool = tool },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (tool) {
                                                BrushTool.ADD_FRONT -> Icons.Rounded.AddCircle
                                                BrushTool.ERASE_BACK -> Icons.Rounded.RemoveCircle
                                                BrushTool.PAN -> Icons.Rounded.OpenWith
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text(tool.label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    // Zoom level chips + Brush size slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1f to "1x", 2f to "2x", 3f to "3x").forEach { (z, lbl) ->
                            val isSel = kotlin.math.abs(vpZoom - z) < 0.1f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) MaterialTheme.colorScheme.primary else Color(0xFF1E293B))
                                    .clickable { setZoomLevel(z) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Kuas",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp
                        )
                        Slider(
                            value = brushRadiusPx,
                            onValueChange = { brushRadiusPx = it },
                            valueRange = 8f..56f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
