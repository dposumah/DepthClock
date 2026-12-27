package com.depthclock.wallpaper.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.depthclock.wallpaper.engine.DecorationRenderer
import com.depthclock.wallpaper.model.DecorDepthLayer
import com.depthclock.wallpaper.model.DecorIconCategory
import com.depthclock.wallpaper.model.DecorIconPreset
import com.depthclock.wallpaper.model.DecorTargetScreen
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.DecorationType
import kotlin.math.roundToInt

/**
 * Interactive Decoration & Sticker Studio tab ("Hias").
 * Supports 20 vector icons, transparent PNG sticker import, and custom text/emoji badges —
 * each freely draggable with independent Depth layer (Behind / In Front of subject cutout).
 */
@Composable
fun DecorationsPanel(
    decorations: List<DecorationItem>,
    stickerBitmaps: Map<String, Bitmap>,
    selectedId: String?,
    previewHomeScreen: Boolean,
    onSelect: (String?) -> Unit,
    onAddIcon: (DecorIconPreset) -> Unit,
    onAddTextEmoji: (String) -> Unit,
    onImportPngSticker: () -> Unit,
    onUpdateItem: (DecorationItem) -> Unit,
    onDuplicateItem: (DecorationItem) -> Unit,
    onDeleteItem: (DecorationItem) -> Unit
) {
    var activeCategory by remember { mutableStateOf(DecorIconCategory.SKY_NATURE) }
    var showTextEmojiDialog by remember { mutableStateOf(false) }

    val selectedItem = decorations.firstOrNull { it.id == selectedId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick action row: Import PNG sticker + Add Text/Emoji
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onImportPngSticker,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Impor PNG", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            OutlinedButton(
                onClick = { showTextEmojiDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.EmojiEmotions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("+ Teks / Emoji", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        // Categorized Vector Icon Library (20 procedural crisp icons inspired by SF Symbols / Phosphor)
        Text(
            text = "Tambah Ikon Vektor (Mendukung Depth)",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DecorIconCategory.entries.forEach { cat ->
                FilterChip(
                    selected = activeCategory == cat,
                    onClick = { activeCategory = cat },
                    label = { Text(cat.displayName, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }

        val categoryIcons = remember(activeCategory) {
            DecorIconPreset.entries.filter { it.category == activeCategory }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categoryIcons.forEach { preset ->
                Column(
                    modifier = Modifier
                        .width(68.dp)
                        .heightIn(min = 68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable { onAddIcon(preset) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Canvas(modifier = Modifier.size(28.dp)) {
                        drawIntoCanvas { composeCanvas ->
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.parseColor("#FDE68A")
                                style = Paint.Style.FILL
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                            }
                            composeCanvas.nativeCanvas.save()
                            composeCanvas.nativeCanvas.translate(size.width / 2f, size.height / 2f)
                            DecorationRenderer.drawPresetIcon(
                                canvas = composeCanvas.nativeCanvas,
                                preset = preset,
                                r = size.minDimension * 0.42f,
                                paint = paint
                            )
                            composeCanvas.nativeCanvas.restore()
                        }
                    }
                    Text(
                        text = preset.displayName,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        // Active decorations list
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Hiasan Aktif (${decorations.size})",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (decorations.isNotEmpty()) {
                Text(
                    text = if (previewHomeScreen) "Preview: Home" else "Preview: Lock",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (decorations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(14.dp)
            ) {
                Text(
                    text = "Belum ada hiasan. Ketuk ikon di atas, 'Impor PNG' (stiker transparan), atau '+ Teks / Emoji' lalu seret langsung di preview!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                decorations.forEach { item ->
                    val isSelected = item.id == selectedId
                    val layerTag = if (item.depthLayer == DecorDepthLayer.BEHIND_SUBJECT) "Belakang" else "Depan"
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelect(item.id) }
                            .padding(start = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DecorationMiniThumb(
                            item = item,
                            stickerBitmap = if (item.imageFileName.isNotEmpty()) stickerBitmaps[item.imageFileName] else null
                        )
                        Column {
                            Text(
                                text = item.label,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                            Text(
                                text = "$layerTag · ${item.targetScreen.displayName}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = { onDeleteItem(item) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus ${item.label}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Selected Decoration Property Editor
        if (selectedItem != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Atur: ${selectedItem.label}",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onDuplicateItem(selectedItem) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.TextButtonContentPadding
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Duplikat", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateItem(selectedItem.copy(posX = 0.50f, posY = 0.28f, rotationDeg = 0f, sizeScale = 1.0f))
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.TextButtonContentPadding
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontSize = 11.sp)
                    }
                }
            }

            // Depth layer toggle (Behind Subject vs In Front of Subject)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                Text(
                    text = "Lapisan Depth",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DecorDepthLayer.entries.forEach { layer ->
                    FilterChip(
                        selected = selectedItem.depthLayer == layer,
                        onClick = { onUpdateItem(selectedItem.copy(depthLayer = layer)) },
                        label = { Text(layer.displayName, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Target screen selector (Lock / Home / Both)
            Text(
                text = "Tampil di Layar",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DecorTargetScreen.entries.forEach { screen ->
                    FilterChip(
                        selected = selectedItem.targetScreen == screen,
                        onClick = { onUpdateItem(selectedItem.copy(targetScreen = screen)) },
                        label = { Text(screen.displayName, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Color palette for vector icons & text/emoji
            if (selectedItem.type != DecorationType.PNG_STICKER) {
                Text(
                    text = "Warna",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                ColorSwatchRow(
                    selectedArgb = selectedItem.colorArgb,
                    onSelect = { onUpdateItem(selectedItem.copy(colorArgb = it)) }
                )
            }

            DecorSliderRow(
                label = "Ukuran",
                value = selectedItem.sizeScale,
                valueRange = 0.25f..3.0f,
                valueLabel = "${(selectedItem.sizeScale * 100).roundToInt()}%",
                onValueChange = { onUpdateItem(selectedItem.copy(sizeScale = it)) }
            )
            DecorSliderRow(
                label = "Rotasi",
                value = selectedItem.rotationDeg,
                valueRange = -180f..180f,
                valueLabel = "${selectedItem.rotationDeg.roundToInt()}°",
                onValueChange = { onUpdateItem(selectedItem.copy(rotationDeg = it)) }
            )
            DecorSliderRow(
                label = "Opasitas",
                value = selectedItem.opacity,
                valueRange = 0.15f..1.0f,
                valueLabel = "${(selectedItem.opacity * 100).roundToInt()}%",
                onValueChange = { onUpdateItem(selectedItem.copy(opacity = it)) }
            )
            if (selectedItem.type != DecorationType.PNG_STICKER) {
                DecorSliderRow(
                    label = "Bayangan (Drop Shadow)",
                    value = selectedItem.shadowStrength,
                    valueRange = 0.0f..1.0f,
                    valueLabel = "${(selectedItem.shadowStrength * 100).roundToInt()}%",
                    onValueChange = { onUpdateItem(selectedItem.copy(shadowStrength = it)) }
                )
            }

            Text(
                text = "Posisi (atau seret langsung di preview)",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            DecorSliderRow(
                label = "Posisi Horizontal (X)",
                value = selectedItem.posX,
                valueRange = 0.05f..0.95f,
                valueLabel = "${(selectedItem.posX * 100).roundToInt()}%",
                onValueChange = { onUpdateItem(selectedItem.copy(posX = it)) }
            )
            DecorSliderRow(
                label = "Posisi Vertikal (Y)",
                value = selectedItem.posY,
                valueRange = 0.05f..0.95f,
                valueLabel = "${(selectedItem.posY * 100).roundToInt()}%",
                onValueChange = { onUpdateItem(selectedItem.copy(posY = it)) }
            )
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showTextEmojiDialog) {
        TextEmojiPickerDialog(
            onDismiss = { showTextEmojiDialog = false },
            onConfirm = { txt ->
                showTextEmojiDialog = false
                if (txt.isNotBlank()) onAddTextEmoji(txt.trim())
            }
        )
    }
}

@Composable
private fun DecorationMiniThumb(
    item: DecorationItem,
    stickerBitmap: Bitmap?
) {
    when (item.type) {
        DecorationType.ICON -> {
            Canvas(modifier = Modifier.size(22.dp)) {
                drawIntoCanvas { c ->
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = item.colorArgb
                        style = Paint.Style.FILL
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    c.nativeCanvas.save()
                    c.nativeCanvas.translate(size.width / 2f, size.height / 2f)
                    DecorationRenderer.drawPresetIcon(
                        c.nativeCanvas,
                        item.iconPreset,
                        size.minDimension * 0.42f,
                        p
                    )
                    c.nativeCanvas.restore()
                }
            }
        }
        DecorationType.PNG_STICKER -> {
            if (stickerBitmap != null && !stickerBitmap.isRecycled) {
                Image(
                    bitmap = stickerBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DecorationType.TEXT_EMOJI -> {
            Text(
                text = item.text.take(2),
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun DecorSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueLabel,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun TextEmojiPickerDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("✨") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Tambah Teks atau Emoji",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.take(18) },
                    label = { Text("Teks / Emoji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Pilih cepat emoji populer:",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                // 4x4 grid of quick emojis with generous 48dp touch targets
                DecorationItem.QUICK_EMOJIS.chunked(4).forEach { rowEmojis ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowEmojis.forEach { emoji ->
                            val isSelected = inputText == emoji
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    )
                                    .clickable { inputText = emoji },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(inputText) },
                enabled = inputText.isNotBlank()
            ) {
                Text("Tambah")
            }
        }
    )
}
