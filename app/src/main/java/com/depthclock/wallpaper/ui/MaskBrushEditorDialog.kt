package com.depthclock.wallpaper.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min as minDp
import androidx.compose.ui.unit.sp
import com.depthclock.wallpaper.engine.DepthRenderer
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.WallpaperConfig
import java.util.Calendar
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class BrushTool(val label: String, val icon: ImageVector) {
    ADD_FRONT("+ Depan", Icons.Rounded.AddCircleOutline),
    ERASE_BACK("− Belakang", Icons.Rounded.RemoveCircleOutline),
    PAN("Geser", Icons.Rounded.OpenWith)
}

/**
 * Full-screen native Compose Mask Refine Brush Studio (NOT an Android Dialog, preventing
 * One UI window-inset clipping).
 *
 * Ergonomic UX features audited with Impeccable + UI/UX Pro Max:
 * - Guaranteed 100% visible bottom dock on every screen size & font scale via BoxWithConstraints.
 * - Unified gesture detector: 1-finger paints smoothly, 2-finger pinches & pans anytime!
 * - Floating Magnifier Loupe in opposite top corner while painting so your finger never hides thin details (bando/hair).
 * - Full 48x48dp minimum touch targets, Undo + Redo, Reset AI, clear Highlight toggle, Haptic feedback, & system Back support.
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
    customClockTypeface: android.graphics.Typeface? = null,
    customDateTypeface: android.graphics.Typeface? = null,
    decorations: List<DecorationItem> = emptyList(),
    stickerBitmaps: Map<String, Bitmap> = emptyMap(),
    isForHome: Boolean = false,
    onDismiss: () -> Unit,
    onSaveEditedMask: (Bitmap) -> Unit
) {
    val activePhotoScale = if (isForHome) config.homePhotoScale else config.photoScale
    val activePhotoOffX = if (isForHome) config.homePhotoOffsetX else config.photoOffsetX
    val activePhotoOffY = if (isForHome) config.homePhotoOffsetY else config.photoOffsetY
    val activeClockPosY = if (isForHome) config.homeClockPosY else config.clockPosY
    BackHandler(onBack = onDismiss)

    val haptics = LocalHapticFeedback.current
    val bmpW = background.width
    val bmpH = background.height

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
    val redoStack = remember { mutableStateListOf<ByteArray>() }

    var activeTool by remember { mutableStateOf(BrushTool.ADD_FRONT) }
    var brushRadiusPx by remember { mutableFloatStateOf(22f) }
    var showHighlight by remember { mutableStateOf(true) }
    var vpZoom by remember { mutableFloatStateOf(1f) }
    var vpPanX by remember { mutableFloatStateOf(0f) }
    var vpPanY by remember { mutableFloatStateOf(0f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var cursorScreenPos by remember { mutableStateOf<Offset?>(null) }
    var isCurrentlyPainting by remember { mutableStateOf(false) }
    var redrawTick by remember { mutableIntStateOf(0) }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 12) {
            undoStack.removeAt(0)
        }
        undoStack.add(alphaBytes.copyOf())
        redoStack.clear()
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

    fun clampPan(x: Float, y: Float, zoom: Float): Pair<Float, Float> {
        if (zoom <= 1.01f) return Pair(0f, 0f)
        val maxX = canvasSize.width * (zoom - 1f) * 0.58f
        val maxY = canvasSize.height * (zoom - 1f) * 0.58f
        return Pair(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY, maxY))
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
            userScale = activePhotoScale,
            offsetX = activePhotoOffX,
            offsetY = activePhotoOffY,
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
            userScale = activePhotoScale,
            offsetX = activePhotoOffX,
            offsetY = activePhotoOffY,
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
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        vpZoom = newZoom
        if (newZoom <= 1.01f) {
            vpPanX = 0f
            vpPanY = 0f
        } else {
            val vh = canvasSize.height.toFloat()
            val targetClockY = vh * activeClockPosY
            val clamped = clampPan(0f, (vh * 0.45f - targetClockY) * (newZoom - 1f), newZoom)
            vpPanX = clamped.first
            vpPanY = clamped.second
        }
    }

    // True full-screen Compose overlay inside edge-to-edge Activity window (ZERO Dialog inset clipping!)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Clean, Uncrowded Top Bar (all actions >= 48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Batal dan kembali",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // Center history controls: Undo / Redo / Reset AI
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            redoStack.add(alphaBytes.copyOf())
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            prev.copyInto(alphaBytes)
                            rebuildFullVisualBitmaps()
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Urungkan goresan",
                        tint = if (undoStack.isNotEmpty()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                        }
                    )
                }

                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            undoStack.add(alphaBytes.copyOf())
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            next.copyInto(alphaBytes)
                            rebuildFullVisualBitmaps()
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Ulangi goresan",
                        tint = if (redoStack.isNotEmpty()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                        }
                    )
                }

                if (aiResetMask != null) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset ke deteksi AI awal",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val outPixels = IntArray(bmpW * bmpH) { i ->
                        val a = alphaBytes[i].toInt() and 0xFF
                        (0xFF shl 24) or (a shl 16) or (a shl 8) or a
                    }
                    val resultMask = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                        setPixels(outPixels, 0, bmpW, 0, 0, bmpW, bmpH)
                    }
                    onSaveEditedMask(resultMask)
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 2. Responsive Painting Viewport (BoxWithConstraints guarantees bottom dock is NEVER pushed off-screen!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetAspect = 9f / 19.5f
            val fitW = minDp(maxWidth, maxHeight * targetAspect)
            val fitH = fitW / targetAspect

            val hlPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
            val hlRect = remember { RectF() }

            Box(
                modifier = Modifier
                    .width(fitW)
                    .height(fitH)
                    .clip(RoundedCornerShape(22.dp))
                    .clipToBounds()
                    .background(Color.Black)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                    .onSizeChanged { canvasSize = it }
            ) {
                // Unified gesture handler: 1-finger = paint (or pan in Pan mode), 2-finger = pinch-zoom & pan anytime!
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                var isMultiTouch = false
                                var strokeStarted = false
                                var prevBmpPt: Pair<Float, Float>? = null

                                // Wait briefly or begin single-finger action immediately on drag/tap
                                var lastSinglePos = firstDown.position

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }

                                    if (pressed.isEmpty()) {
                                        // Finger lifted: if single quick tap without multi-touch or drag, paint 1 dab
                                        if (!isMultiTouch && !strokeStarted && activeTool != BrushTool.PAN) {
                                            val pt = screenToBitmap(lastSinglePos.x, lastSinglePos.y)
                                            if (pt != null) {
                                                pushUndoSnapshot()
                                                paintDab(
                                                    pt.first,
                                                    pt.second,
                                                    screenRadiusToBitmapRadius(),
                                                    activeTool == BrushTool.ADD_FRONT
                                                )
                                            }
                                        }
                                        cursorScreenPos = null
                                        isCurrentlyPainting = false
                                        break
                                    }

                                    if (pressed.size >= 2) {
                                        // 2-finger Pinch-to-Zoom + Pan seamlessly anytime!
                                        isMultiTouch = true
                                        cursorScreenPos = null
                                        isCurrentlyPainting = false

                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = true)

                                        val oldZoom = vpZoom
                                        val newZoom = (oldZoom * zoomChange).coerceIn(1f, 4f)
                                        val vw = canvasSize.width.toFloat()
                                        val vh = canvasSize.height.toFloat()

                                        // Zoom smoothly around pinch centroid
                                        val zoomRatio = if (oldZoom > 0.001f) newZoom / oldZoom else 1f
                                        val cxOff = centroid.x - vw / 2f
                                        val cyOff = centroid.y - vh / 2f
                                        val rawPanX = cxOff - (cxOff - vpPanX) * zoomRatio + panChange.x
                                        val rawPanY = cyOff - (cyOff - vpPanY) * zoomRatio + panChange.y
                                        val clamped = clampPan(rawPanX, rawPanY, newZoom)
                                        vpZoom = newZoom
                                        vpPanX = clamped.first
                                        vpPanY = clamped.second

                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else if (!isMultiTouch) {
                                        val change = pressed.first()
                                        val delta = change.position - change.previousPosition
                                        lastSinglePos = change.position

                                        if (activeTool == BrushTool.PAN) {
                                            cursorScreenPos = null
                                            isCurrentlyPainting = false
                                            if (delta != Offset.Zero) {
                                                val clamped = clampPan(vpPanX + delta.x, vpPanY + delta.y, vpZoom)
                                                vpPanX = clamped.first
                                                vpPanY = clamped.second
                                                change.consume()
                                            }
                                        } else {
                                            // Single-finger smooth brush painting
                                            if (!strokeStarted && delta.getDistance() > 1.5f) {
                                                strokeStarted = true
                                                pushUndoSnapshot()
                                                val startPt = screenToBitmap(firstDown.position.x, firstDown.position.y)
                                                prevBmpPt = startPt
                                                if (startPt != null) {
                                                    paintDab(
                                                        startPt.first,
                                                        startPt.second,
                                                        screenRadiusToBitmapRadius(),
                                                        activeTool == BrushTool.ADD_FRONT
                                                    )
                                                }
                                            }
                                            if (strokeStarted) {
                                                cursorScreenPos = change.position
                                                isCurrentlyPainting = true
                                                val curPt = screenToBitmap(change.position.x, change.position.y)
                                                if (curPt != null) {
                                                    val p = prevBmpPt ?: curPt
                                                    paintSegment(
                                                        p.first, p.second,
                                                        curPt.first, curPt.second,
                                                        activeTool == BrushTool.ADD_FRONT
                                                    )
                                                    prevBmpPt = curPt
                                                }
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                ) {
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
                            config = config.copy(
                                depthEnabled = true,
                                homeDepthEnabled = true,
                                lockScreenOnlyClock = false,
                                homeBlurAmount = 0f,
                                parallaxEnabled = false
                            ),
                            calendar = cal,
                            adaptivePrimary = adaptivePrimary,
                            adaptiveSecondary = adaptiveSecondary,
                            blurredBackdrop = blurredBackdrop,
                            edgeColors = edgeColors,
                            homeBackground = if (isForHome) background else null,
                            homeForeground = if (isForHome) workingFg else null,
                            homeBlurredBackdrop = if (isForHome) blurredBackdrop else null,
                            homeEdgeColors = if (isForHome) edgeColors else null,
                            homeAdaptivePrimary = if (isForHome) adaptivePrimary else null,
                            homeAdaptiveSecondary = if (isForHome) adaptiveSecondary else null,
                            customClockTypeface = customClockTypeface,
                            customDateTypeface = customDateTypeface,
                            decorations = decorations,
                            stickerBitmaps = stickerBitmaps,
                            isHomeScreen = isForHome
                        )

                        if (showHighlight) {
                            DepthRenderer.computePhotoRect(
                                srcW = bmpW,
                                srcH = bmpH,
                                dstW = vw,
                                dstH = vh,
                                userScale = activePhotoScale,
                                offsetX = activePhotoOffX,
                                offsetY = activePhotoOffY,
                                outRect = hlRect
                            )
                            nc.drawBitmap(highlightBitmap, null, hlRect, hlPaint)
                        }
                        nc.restore()
                    }

                    // Active brush ring under finger
                    cursorScreenPos?.let { pos ->
                        drawCircle(
                            color = if (activeTool == BrushTool.ADD_FRONT) Color(0xFF38BDF8) else Color(0xFFFB7185),
                            radius = brushRadiusPx,
                            center = pos,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Live Magnifier Loupe in opposite top corner while painting (so finger never covers thin antlers!)
                val activeCursor = cursorScreenPos
                if (isCurrentlyPainting && activeCursor != null && canvasSize.width > 10 && canvasSize.height > 10) {
                    val fingerOnLeft = activeCursor.x < canvasSize.width * 0.5f
                    val loupeAlign = if (fingerOnLeft) Alignment.TopEnd else Alignment.TopStart
                    val loupeMagnification = (vpZoom * 1.85f).coerceIn(2.2f, 5.5f)
                    val ux = (activeCursor.x - canvasSize.width / 2f - vpPanX) / vpZoom + canvasSize.width / 2f
                    val uy = (activeCursor.y - canvasSize.height / 2f - vpPanY) / vpZoom + canvasSize.height / 2f

                    Box(
                        modifier = Modifier
                            .align(loupeAlign)
                            .padding(10.dp)
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                            .border(
                                width = 2.dp,
                                color = if (activeTool == BrushTool.ADD_FRONT) Color(0xFF38BDF8) else Color(0xFFFB7185),
                                shape = CircleShape
                            )
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            @Suppress("UNUSED_VARIABLE")
                            val tick = redrawTick
                            val cal = Calendar.getInstance()
                            drawIntoCanvas { cc ->
                                val nc = cc.nativeCanvas
                                nc.save()
                                nc.translate(size.width / 2f, size.height / 2f)
                                nc.scale(loupeMagnification, loupeMagnification)
                                nc.translate(-ux, -uy)

                                DepthRenderer.render(
                                    canvas = nc,
                                    width = canvasSize.width,
                                    height = canvasSize.height,
                                    background = background,
                                    foreground = workingFg,
                                    config = config.copy(
                                        depthEnabled = true,
                                        homeDepthEnabled = true,
                                        lockScreenOnlyClock = false,
                                        homeBlurAmount = 0f,
                                        parallaxEnabled = false
                                    ),
                                    calendar = cal,
                                    adaptivePrimary = adaptivePrimary,
                                    adaptiveSecondary = adaptiveSecondary,
                                    blurredBackdrop = blurredBackdrop,
                                    edgeColors = edgeColors,
                                    homeBackground = if (isForHome) background else null,
                                    homeForeground = if (isForHome) workingFg else null,
                                    homeBlurredBackdrop = if (isForHome) blurredBackdrop else null,
                                    homeEdgeColors = if (isForHome) edgeColors else null,
                                    homeAdaptivePrimary = if (isForHome) adaptivePrimary else null,
                                    homeAdaptiveSecondary = if (isForHome) adaptiveSecondary else null,
                                    customClockTypeface = customClockTypeface,
                                    customDateTypeface = customDateTypeface,
                                    decorations = decorations,
                                    stickerBitmaps = stickerBitmaps,
                                    isHomeScreen = isForHome
                                )

                                if (showHighlight) {
                                    DepthRenderer.computePhotoRect(
                                        srcW = bmpW,
                                        srcH = bmpH,
                                        dstW = canvasSize.width,
                                        dstH = canvasSize.height,
                                        userScale = activePhotoScale,
                                        offsetX = activePhotoOffX,
                                        offsetY = activePhotoOffY,
                                        outRect = hlRect
                                    )
                                    nc.drawBitmap(highlightBitmap, null, hlRect, hlPaint)
                                }
                                nc.restore()
                            }

                            // Center brush ring inside loupe
                            val loupeBrushR = (brushRadiusPx / vpZoom) * loupeMagnification
                            drawCircle(
                                color = if (activeTool == BrushTool.ADD_FRONT) Color(0xFF38BDF8) else Color(0xFFFB7185),
                                radius = loupeBrushR.coerceIn(4f, size.width * 0.45f),
                                center = Offset(size.width / 2f, size.height / 2f),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // 3. Guaranteed-Visible Compact Bottom Studio Dock (fits cleanly above navigation bar on all phones!)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: 3 Equal-Width Primary Tool Buttons (all 48dp height, 8dp gap)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrushTool.entries.forEach { tool ->
                        val isSelected = activeTool == tool
                        val activeBg = when {
                            !isSelected -> MaterialTheme.colorScheme.surfaceVariant
                            tool == BrushTool.ERASE_BACK -> Color(0xFF4C1D2D)
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }
                        val activeBorder = when {
                            !isSelected -> MaterialTheme.colorScheme.outline
                            tool == BrushTool.ERASE_BACK -> Color(0xFFFB7185)
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(activeBg)
                                .border(if (isSelected) 1.5.dp else 1.dp, activeBorder, RoundedCornerShape(14.dp))
                                .semantics {
                                    selected = isSelected
                                    contentDescription = tool.label
                                }
                                .clickable(role = Role.Tab) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeTool = tool
                                }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tool.icon,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tool.label,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Row 2: Quick Zoom (1x / 2x / 3x) + Clear Mask Highlight Toggle (all >= 44dp tall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(1f to "1x", 2f to "2x", 3f to "3x").forEach { (z, lbl) ->
                        val isSel = kotlin.math.abs(vpZoom - z) < 0.25f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSel) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable(role = Role.Button) { setZoomLevel(z) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Clear labeled Mask Highlight toggle
                    Row(
                        modifier = Modifier
                            .weight(1.6f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (showHighlight) Color(0xFF102A3D)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (showHighlight) Color(0xFF38BDF8) else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable(role = Role.Switch) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showHighlight = !showHighlight
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (showHighlight) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = if (showHighlight) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (showHighlight) "Biru ON" else "Biru OFF",
                            color = if (showHighlight) Color(0xFFBAE6FD) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                // Row 3: Brush Size Slider with live visual dot + pinch hint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Live brush size circle indicator
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val dotDp = ((brushRadiusPx / 56f) * 24f).coerceIn(6f, 26f).dp
                        Box(
                            modifier = Modifier
                                .size(dotDp)
                                .clip(CircleShape)
                                .background(
                                    if (activeTool == BrushTool.ERASE_BACK) Color(0xFFFB7185)
                                    else Color(0xFF38BDF8)
                                )
                        )
                    }

                    Text(
                        text = "Kuas",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Slider(
                        value = brushRadiusPx,
                        onValueChange = { brushRadiusPx = it },
                        valueRange = 8f..56f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        text = "${brushRadiusPx.roundToInt()}",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp)
                    )
                }
            }
        }
    }
}
