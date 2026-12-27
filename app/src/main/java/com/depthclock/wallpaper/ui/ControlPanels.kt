package com.depthclock.wallpaper.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.depthclock.wallpaper.model.ClockFillStyle
import com.depthclock.wallpaper.model.ClockFontFamily
import com.depthclock.wallpaper.model.ClockPreset
import com.depthclock.wallpaper.model.DateBackdropMode
import com.depthclock.wallpaper.model.DateFormatMode
import com.depthclock.wallpaper.model.DateTextAlign
import com.depthclock.wallpaper.model.WallpaperConfig
import com.depthclock.wallpaper.model.WallpaperSource
import com.depthclock.wallpaper.model.ZoomOutFillMode
import kotlin.math.roundToInt

@Composable
fun PhotoAndDepthPanel(
    config: WallpaperConfig,
    hasUserPhoto: Boolean,
    hasRawMask: Boolean,
    statusBanner: String?,
    onPickPhoto: () -> Unit,
    onImportCutout: () -> Unit,
    onSelectDemo: (WallpaperSource) -> Unit,
    onFitWidth: () -> Unit,
    onOpenMaskBrush: () -> Unit,
    onConfigChange: (WallpaperConfig) -> Unit,
    onRebuildMask: (threshold: Float, feather: Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Primary Photo Picker & Manual Cutout Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onPickPhoto,
                modifier = Modifier.weight(1.3f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pilih Foto Lock", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onImportCutout,
                enabled = hasUserPhoto,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cutout PNG", fontSize = 12.sp)
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF16253E))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = statusBanner,
                    color = Color(0xFFBAE6FD),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // Built-in AMOLED Demo Wallpapers
        SectionLabel("Wallpaper Bawaan AMOLED")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val sources = buildList {
                add(WallpaperSource.DEMO_MOUNTAIN)
                add(WallpaperSource.DEMO_SUNSET_ARCH)
                add(WallpaperSource.DEMO_NEON_CITY)
                if (hasUserPhoto) add(WallpaperSource.USER_PHOTO)
            }
            sources.forEach { src ->
                FilterChip(
                    selected = config.source == src,
                    onClick = { onSelectDemo(src) },
                    label = { Text(src.displayName, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }

        SettingSwitchRow(
            title = "Mode Depth (Jam di Belakang Objek)",
            subtitle = "Menampilkan subjek utama di depan angka jam",
            checked = config.depthEnabled,
            onCheckedChange = { onConfigChange(config.copy(depthEnabled = it)) }
        )

        if (config.source == WallpaperSource.USER_PHOTO && hasUserPhoto && config.depthEnabled) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            SectionLabel("Perbaiki Area Depth (Bando, Topi, Rambut)")
            FilledTonalButton(
                onClick = onOpenMaskBrush,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Kuas Perbaiki Area Depth", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            if (hasRawMask) {
                SettingSliderRow(
                    label = "Sensitivitas Objek AI (Threshold)",
                    value = config.maskThreshold,
                    valueRange = 0.05f..0.85f,
                    valueLabel = "${(config.maskThreshold * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(maskThreshold = it)) },
                    onValueChangeFinished = {
                        onRebuildMask(config.maskThreshold, config.maskFeather)
                    }
                )
                SettingSliderRow(
                    label = "Kelembutan Tepi (Feather)",
                    value = config.maskFeather,
                    valueRange = 0.0f..0.90f,
                    valueLabel = "${(config.maskFeather * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(maskFeather = it)) },
                    onValueChangeFinished = {
                        onRebuildMask(config.maskThreshold, config.maskFeather)
                    }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel("Posisi & Zoom Foto")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = onFitWidth,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding
                ) {
                    Icon(Icons.Rounded.FitScreen, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pas Lebar", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = {
                        onConfigChange(
                            config.copy(
                                photoScale = 1.0f,
                                photoOffsetX = 0.0f,
                                photoOffsetY = 0.0f,
                                backgroundDim = 0.10f,
                                vignetteStrength = 0.25f
                            )
                        )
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

        SettingSliderRow(
            label = "Zoom Foto (40% – 180%)",
            value = config.photoScale,
            valueRange = 0.40f..1.80f,
            valueLabel = "${(config.photoScale * 100).roundToInt()}%",
            onValueChange = { onConfigChange(config.copy(photoScale = it)) }
        )

        if (config.photoScale < 0.995f || kotlin.math.abs(config.photoOffsetY) > 0.05f || kotlin.math.abs(config.photoOffsetX) > 0.05f) {
            SectionLabel("Pengisi Latar Saat Zoom Out (ala iOS Extend)")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZoomOutFillMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.zoomOutFillMode == mode,
                        onClick = { onConfigChange(config.copy(zoomOutFillMode = mode)) },
                        label = { Text(mode.displayName, fontSize = 12.sp) }
                    )
                }
            }
        }

        SettingSliderRow(
            label = "Geser Vertikal Foto",
            value = config.photoOffsetY,
            valueRange = -1.0f..1.0f,
            valueLabel = "${(config.photoOffsetY * 100).roundToInt()}",
            onValueChange = { onConfigChange(config.copy(photoOffsetY = it)) }
        )
        SettingSliderRow(
            label = "Geser Horizontal Foto",
            value = config.photoOffsetX,
            valueRange = -1.0f..1.0f,
            valueLabel = "${(config.photoOffsetX * 100).roundToInt()}",
            onValueChange = { onConfigChange(config.copy(photoOffsetX = it)) }
        )
        SettingSliderRow(
            label = "Gelapkan Latar (Hemat AMOLED)",
            value = config.backgroundDim,
            valueRange = 0.0f..0.60f,
            valueLabel = "${(config.backgroundDim * 100).roundToInt()}%",
            onValueChange = { onConfigChange(config.copy(backgroundDim = it)) }
        )
        SettingSliderRow(
            label = "Vignette Tepi",
            value = config.vignetteStrength,
            valueRange = 0.0f..0.80f,
            valueLabel = "${(config.vignetteStrength * 100).roundToInt()}%",
            onValueChange = { onConfigChange(config.copy(vignetteStrength = it)) }
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun ClockStylePanel(
    config: WallpaperConfig,
    clockSubTab: Int,
    hasCustomClockFont: Boolean,
    hasCustomDateFont: Boolean,
    onSelectClockSubTab: (Int) -> Unit,
    onImportClockFont: () -> Unit,
    onImportDateFont: () -> Unit,
    onConfigChange: (WallpaperConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 3-way sub-tab switcher inside Jam tab (keeps main tab bar clean at 5 tabs: Lock | Jam | Hias | Home | S23!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0 to "Jam", 1 to "Tanggal", 2 to "Warna").forEach { (idx, title) ->
                val selected = clockSubTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else Color.Transparent
                        )
                        .clickable { onSelectClockSubTab(idx) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        if (clockSubTab == 0) {
            SectionLabel("Pilih Preset Gaya Jam (10 Gaya Populer)")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockPreset.entries.forEach { preset ->
                    val selected = config.clockPreset == preset
                    val (badgeBg, badgeFg) = when (preset.badge) {
                        "iOS", "iOS 26" -> Color(0x3360A5FA) to Color(0xFF93C5FD)
                        "HyperOS" -> Color(0x33FB923C) to Color(0xFFFDBA74)
                        "Pixel" -> Color(0x334ADE80) to Color(0xFF86EFAC)
                        "Nothing" -> Color(0x33F43F5E) to Color(0xFFFDA4AF)
                        else -> Color(0x33A78BFA) to Color(0xFFC4B5FD)
                    }
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                val smartPosY = if (
                                    (preset == ClockPreset.HYPEROS_MAGAZINE || preset == ClockPreset.PIXEL_DUO) &&
                                    config.clockPosY < 0.24f
                                ) {
                                    0.25f
                                } else {
                                    config.clockPosY
                                }
                                onConfigChange(config.copy(clockPreset = preset, clockPosY = smartPosY))
                            }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = preset.badge,
                                color = badgeFg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = preset.displayName,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = preset.description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            maxLines = 2
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("Font Jam")
                OutlinedButton(
                    onClick = onImportClockFont,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding
                ) {
                    Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (hasCustomClockFont) "Ganti .ttf" else "Impor .ttf", fontSize = 11.sp)
                }
            }
            FontFamilyChipRow(
                selectedFont = config.clockFontFamily,
                hasCustomFont = hasCustomClockFont,
                onSelect = { onConfigChange(config.copy(clockFontFamily = it)) }
            )

            SettingSliderRow(
                label = "Ukuran Jam",
                value = config.clockSizeScale,
                valueRange = 0.65f..1.55f,
                valueLabel = "${(config.clockSizeScale * 100).roundToInt()}%",
                onValueChange = { onConfigChange(config.copy(clockSizeScale = it)) }
            )
            SettingSliderRow(
                label = "Ketebalan Font (ala iOS)",
                value = config.clockWeight.toFloat(),
                valueRange = 200f..900f,
                valueLabel = "${config.clockWeight}",
                onValueChange = {
                    val snapped = (it / 50f).roundToInt() * 50
                    onConfigChange(config.copy(clockWeight = snapped.coerceIn(200, 900)))
                }
            )
            SettingSliderRow(
                label = "Jarak Huruf",
                value = config.clockLetterSpacing,
                valueRange = -0.08f..0.14f,
                valueLabel = String.format("%.2f", config.clockLetterSpacing),
                onValueChange = { onConfigChange(config.copy(clockLetterSpacing = it)) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("Posisi Jam (bisa seret di preview)")
                OutlinedButton(
                    onClick = { onConfigChange(config.copy(clockPosX = 0.50f, clockPosY = 0.23f)) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = ButtonDefaults.TextButtonContentPadding
                ) {
                    Text("Tengah", fontSize = 11.sp)
                }
            }
            SettingSliderRow(
                label = "Posisi Vertikal Jam",
                value = config.clockPosY,
                valueRange = 0.08f..0.75f,
                valueLabel = "${(config.clockPosY * 100).roundToInt()}%",
                onValueChange = { onConfigChange(config.copy(clockPosY = it)) }
            )
            SettingSliderRow(
                label = "Posisi Horizontal Jam",
                value = config.clockPosX,
                valueRange = 0.12f..0.88f,
                valueLabel = "${(config.clockPosX * 100).roundToInt()}%",
                onValueChange = { onConfigChange(config.copy(clockPosX = it)) }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            SectionLabel("Format Waktu")
            SettingSwitchRow(
                title = "Format 24 Jam",
                subtitle = "Nonaktifkan untuk tampilan 12 jam (AM/PM)",
                checked = config.use24HourFormat,
                onCheckedChange = { onConfigChange(config.copy(use24HourFormat = it)) }
            )
            SettingSwitchRow(
                title = "Angka Nol di Depan (09:05)",
                subtitle = "Tampilkan dua digit penuh pada jam",
                checked = config.leadingZero,
                onCheckedChange = { onConfigChange(config.copy(leadingZero = it)) }
            )
        } else if (clockSubTab == 1) {
            // INDEPENDENT DAY & DATE EDITOR
            SectionLabel("Format Hari & Tanggal")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateFormatMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.dateFormatMode == mode,
                        onClick = { onConfigChange(config.copy(dateFormatMode = mode)) },
                        label = { Text(mode.displayName, fontSize = 12.sp) }
                    )
                }
            }

            if (config.dateFormatMode != DateFormatMode.HIDDEN) {
                SettingSwitchRow(
                    title = "Posisi Mandiri (Bebas Geser)",
                    subtitle = "Aktifkan untuk menggeser tanggal bebas ke mana saja (terpisah dari jam)",
                    checked = config.dateFreePosition,
                    onCheckedChange = { onConfigChange(config.copy(dateFreePosition = it)) }
                )

                if (config.dateFreePosition) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SectionLabel("Posisi Tanggal (bisa seret di preview)")
                        OutlinedButton(
                            onClick = { onConfigChange(config.copy(datePosX = 0.50f, datePosY = 0.135f)) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = ButtonDefaults.TextButtonContentPadding
                        ) {
                            Text("Reset", fontSize = 11.sp)
                        }
                    }
                    SettingSliderRow(
                        label = "Posisi Vertikal Tanggal",
                        value = config.datePosY,
                        valueRange = 0.06f..0.86f,
                        valueLabel = "${(config.datePosY * 100).roundToInt()}%",
                        onValueChange = { onConfigChange(config.copy(datePosY = it)) }
                    )
                    SettingSliderRow(
                        label = "Posisi Horizontal Tanggal",
                        value = config.datePosX,
                        valueRange = 0.08f..0.92f,
                        valueLabel = "${(config.datePosX * 100).roundToInt()}%",
                        onValueChange = { onConfigChange(config.copy(datePosX = it)) }
                    )
                } else {
                    SettingSwitchRow(
                        title = "Tanggal di Atas Jam",
                        subtitle = "Nonaktifkan untuk menaruh tanggal di bawah jam",
                        checked = config.showDateAboveClock,
                        onCheckedChange = { onConfigChange(config.copy(showDateAboveClock = it)) }
                    )
                }

                SettingSwitchRow(
                    title = "Tanggal di Belakang Objek (Depth)",
                    subtitle = "Matikan agar hari/tanggal selalu tampil jelas di depan rambut atau bando",
                    checked = config.dateBehindSubject,
                    onCheckedChange = { onConfigChange(config.copy(dateBehindSubject = it)) }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel("Font Hari & Tanggal")
                    OutlinedButton(
                        onClick = onImportDateFont,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.TextButtonContentPadding
                    ) {
                        Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (hasCustomDateFont) "Ganti .ttf" else "Impor .ttf", fontSize = 11.sp)
                    }
                }
                FontFamilyChipRow(
                    selectedFont = config.dateFontFamily,
                    hasCustomFont = hasCustomDateFont,
                    onSelect = { onConfigChange(config.copy(dateFontFamily = it)) }
                )

                SettingSliderRow(
                    label = "Ukuran Tanggal",
                    value = config.dateSizeScale,
                    valueRange = 0.55f..2.20f,
                    valueLabel = "${(config.dateSizeScale * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(dateSizeScale = it)) }
                )
                SettingSliderRow(
                    label = "Ketebalan Font Tanggal",
                    value = config.dateWeight.toFloat(),
                    valueRange = 200f..900f,
                    valueLabel = "${config.dateWeight}",
                    onValueChange = {
                        val snapped = (it / 50f).roundToInt() * 50
                        onConfigChange(config.copy(dateWeight = snapped.coerceIn(200, 900)))
                    }
                )
                SettingSliderRow(
                    label = "Jarak Huruf Tanggal",
                    value = config.dateLetterSpacing,
                    valueRange = -0.05f..0.28f,
                    valueLabel = String.format("%.2f", config.dateLetterSpacing),
                    onValueChange = { onConfigChange(config.copy(dateLetterSpacing = it)) }
                )

                SettingSwitchRow(
                    title = "Huruf Besar (KAPITAL)",
                    subtitle = "Contoh: MINGGU, 27 DES",
                    checked = config.dateUppercase,
                    onCheckedChange = { onConfigChange(config.copy(dateUppercase = it)) }
                )

                SectionLabel("Perataan Teks")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateTextAlign.entries.forEach { align ->
                        FilterChip(
                            selected = config.dateTextAlign == align,
                            onClick = { onConfigChange(config.copy(dateTextAlign = align)) },
                            label = { Text(align.displayName, fontSize = 12.sp) }
                        )
                    }
                }

                SectionLabel("Latar Belakang Tanggal")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateBackdropMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.dateBackdropMode == mode,
                            onClick = { onConfigChange(config.copy(dateBackdropMode = mode)) },
                            label = { Text(mode.displayName, fontSize = 12.sp) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingSwitchRow(
                    title = "Warna Tanggal Mandiri",
                    subtitle = "Aktifkan untuk memilih warna berbeda dari warna jam",
                    checked = config.dateUseCustomColor,
                    onCheckedChange = { onConfigChange(config.copy(dateUseCustomColor = it)) }
                )
                if (config.dateUseCustomColor) {
                    ColorSwatchRow(
                        selectedArgb = config.dateColorArgb,
                        onSelect = { onConfigChange(config.copy(dateColorArgb = it)) }
                    )
                }

                SettingSliderRow(
                    label = "Opasitas Tanggal",
                    value = config.dateOpacity,
                    valueRange = 0.30f..1.0f,
                    valueLabel = "${(config.dateOpacity * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(dateOpacity = it)) }
                )
                SettingSliderRow(
                    label = "Bayangan Tanggal",
                    value = config.dateShadowStrength,
                    valueRange = 0.0f..1.0f,
                    valueLabel = "${(config.dateShadowStrength * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(dateShadowStrength = it)) }
                )
            }
        } else {
            ColorAndGlassContent(
                config = config,
                onConfigChange = onConfigChange
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FontFamilyChipRow(
    selectedFont: ClockFontFamily,
    hasCustomFont: Boolean,
    onSelect: (ClockFontFamily) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ClockFontFamily.entries.forEach { family ->
            if (family == ClockFontFamily.CUSTOM_FILE && !hasCustomFont) return@forEach
            FilterChip(
                selected = selectedFont == family,
                onClick = { onSelect(family) },
                label = { Text(family.displayName, fontSize = 12.sp) }
            )
        }
    }
}

@Composable
fun ColorAndGlassPanel(
    config: WallpaperConfig,
    onConfigChange: (WallpaperConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ColorAndGlassContent(config = config, onConfigChange = onConfigChange)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ColorAndGlassContent(
    config: WallpaperConfig,
    onConfigChange: (WallpaperConfig) -> Unit
) {
    SectionLabel("Efek Material Jam")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ClockFillStyle.entries.forEach { style ->
            FilterChip(
                selected = config.clockFillStyle == style,
                onClick = { onConfigChange(config.copy(clockFillStyle = style)) },
                label = { Text(style.displayName, fontSize = 12.sp) }
            )
        }
    }

    SettingSwitchRow(
        title = "Warna Adaptif Otomatis",
        subtitle = "Menyesuaikan warna jam secara harmonis dengan langit/latar foto",
        checked = config.useAdaptiveColor,
        onCheckedChange = { onConfigChange(config.copy(useAdaptiveColor = it)) }
    )

    if (!config.useAdaptiveColor) {
        SectionLabel("Warna Utama")
        ColorSwatchRow(
            selectedArgb = config.clockColorArgb,
            onSelect = { onConfigChange(config.copy(clockColorArgb = it)) }
        )

        if (config.clockFillStyle == ClockFillStyle.GRADIENT || config.clockPreset == ClockPreset.PIXEL_DUO) {
            SectionLabel(if (config.clockPreset == ClockPreset.PIXEL_DUO) "Warna Menit (Pixel Duo)" else "Warna Kedua (Gradien)")
            ColorSwatchRow(
                selectedArgb = config.clockSecondaryColorArgb,
                onSelect = { onConfigChange(config.copy(clockSecondaryColorArgb = it)) }
            )
        }
    }

    SettingSliderRow(
        label = "Opasitas / Transparansi Jam",
        value = config.clockOpacity,
        valueRange = 0.35f..1.0f,
        valueLabel = "${(config.clockOpacity * 100).roundToInt()}%",
        onValueChange = { onConfigChange(config.copy(clockOpacity = it)) }
    )

    SettingSliderRow(
        label = "Bayangan Halus (Drop Shadow)",
        value = config.clockShadowStrength,
        valueRange = 0.0f..1.0f,
        valueLabel = "${(config.clockShadowStrength * 100).roundToInt()}%",
        onValueChange = { onConfigChange(config.copy(clockShadowStrength = it)) }
    )
}

@Composable
fun HomeScreenPanel(
    config: WallpaperConfig,
    hasHomePhoto: Boolean,
    hasHomeRawMask: Boolean,
    onPickHomePhoto: () -> Unit,
    onFitHomeWidth: () -> Unit,
    onOpenHomeMaskBrush: () -> Unit,
    onRebuildHomeMask: (threshold: Float, feather: Float) -> Unit,
    onConfigChange: (WallpaperConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingSwitchRow(
            title = "Tampilkan Jam Depth di Home Screen",
            subtitle = "Matikan jika ingin Home Screen bersih tanpa jam Depth",
            checked = !config.lockScreenOnlyClock,
            onCheckedChange = { showClock ->
                onConfigChange(config.copy(lockScreenOnlyClock = !showClock))
            }
        )

        SettingSwitchRow(
            title = "Gunakan Wallpaper Berbeda di Home Screen",
            subtitle = "Saat HP dibuka, tampil foto & depth khusus Home Screen",
            checked = config.useCustomHomeWallpaper,
            onCheckedChange = { enabled ->
                if (enabled && !hasHomePhoto) {
                    onPickHomePhoto()
                } else {
                    onConfigChange(config.copy(useCustomHomeWallpaper = enabled))
                }
            }
        )

        FilledTonalButton(
            onClick = onPickHomePhoto,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (hasHomePhoto) "Ganti Foto Home Screen (Auto Depth AI)" else "Pilih Foto Home Screen (Auto Depth AI)",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (config.useCustomHomeWallpaper && hasHomePhoto) {
            SettingSwitchRow(
                title = "Mode Depth Home Screen",
                subtitle = "Menampilkan objek utama foto Home di depan jam",
                checked = config.homeDepthEnabled,
                onCheckedChange = { onConfigChange(config.copy(homeDepthEnabled = it)) }
            )

            if (config.homeDepthEnabled) {
                FilledTonalButton(
                    onClick = onOpenHomeMaskBrush,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kuas Perbaiki Area Depth (Home)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                if (hasHomeRawMask) {
                    SettingSliderRow(
                        label = "Sensitivitas Objek AI Home",
                        value = config.homeMaskThreshold,
                        valueRange = 0.05f..0.85f,
                        valueLabel = "${(config.homeMaskThreshold * 100).roundToInt()}%",
                        onValueChange = { onConfigChange(config.copy(homeMaskThreshold = it)) },
                        onValueChangeFinished = {
                            onRebuildHomeMask(config.homeMaskThreshold, config.homeMaskFeather)
                        }
                    )
                    SettingSliderRow(
                        label = "Kelembutan Tepi AI Home",
                        value = config.homeMaskFeather,
                        valueRange = 0.0f..0.90f,
                        valueLabel = "${(config.homeMaskFeather * 100).roundToInt()}%",
                        onValueChange = { onConfigChange(config.copy(homeMaskFeather = it)) },
                        onValueChangeFinished = {
                            onRebuildHomeMask(config.homeMaskThreshold, config.homeMaskFeather)
                        }
                    )
                }
            }

            if (!config.lockScreenOnlyClock) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SectionLabel("Ukuran & Posisi Jam Khusus Home Screen")
                SettingSliderRow(
                    label = "Ukuran Jam Home",
                    value = config.homeClockSizeScale,
                    valueRange = 0.55f..1.55f,
                    valueLabel = "${(config.homeClockSizeScale * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(homeClockSizeScale = it)) }
                )
                SettingSliderRow(
                    label = "Posisi Vertikal Jam Home",
                    value = config.homeClockPosY,
                    valueRange = 0.08f..0.75f,
                    valueLabel = "${(config.homeClockPosY * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(homeClockPosY = it)) }
                )
                SettingSliderRow(
                    label = "Posisi Horizontal Jam Home",
                    value = config.homeClockPosX,
                    valueRange = 0.12f..0.88f,
                    valueLabel = "${(config.homeClockPosX * 100).roundToInt()}%",
                    onValueChange = { onConfigChange(config.copy(homeClockPosX = it)) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("Posisi & Zoom Foto Home")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = onFitHomeWidth,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.TextButtonContentPadding
                    ) {
                        Icon(Icons.Rounded.FitScreen, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pas Lebar", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            onConfigChange(
                                config.copy(
                                    homePhotoScale = 1.0f,
                                    homePhotoOffsetX = 0.0f,
                                    homePhotoOffsetY = 0.0f
                                )
                            )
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

            SettingSliderRow(
                label = "Zoom Foto Home (40% – 180%)",
                value = config.homePhotoScale,
                valueRange = 0.40f..1.80f,
                valueLabel = "${(config.homePhotoScale * 100).roundToInt()}%",
                onValueChange = { onConfigChange(config.copy(homePhotoScale = it)) }
            )

            if (config.homePhotoScale < 0.995f || kotlin.math.abs(config.homePhotoOffsetY) > 0.05f || kotlin.math.abs(config.homePhotoOffsetX) > 0.05f) {
                SectionLabel("Pengisi Latar Zoom Out Home")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZoomOutFillMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.homeZoomOutFillMode == mode,
                            onClick = { onConfigChange(config.copy(homeZoomOutFillMode = mode)) },
                            label = { Text(mode.displayName, fontSize = 12.sp) }
                        )
                    }
                }
            }

            SettingSliderRow(
                label = "Geser Vertikal Foto Home",
                value = config.homePhotoOffsetY,
                valueRange = -1.0f..1.0f,
                valueLabel = "${(config.homePhotoOffsetY * 100).roundToInt()}",
                onValueChange = { onConfigChange(config.copy(homePhotoOffsetY = it)) }
            )
            SettingSliderRow(
                label = "Geser Horizontal Foto Home",
                value = config.homePhotoOffsetX,
                valueRange = -1.0f..1.0f,
                valueLabel = "${(config.homePhotoOffsetX * 100).roundToInt()}",
                onValueChange = { onConfigChange(config.copy(homePhotoOffsetX = it)) }
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        SectionLabel("Kejelasan Ikon Home Screen")

        SettingSliderRow(
            label = "Blur Halus Home Screen (Agar Ikon Jelas)",
            value = config.homeBlurAmount,
            valueRange = 0.0f..1.0f,
            valueLabel = "${(config.homeBlurAmount * 100).roundToInt()}%",
            onValueChange = { onConfigChange(config.copy(homeBlurAmount = it)) }
        )

        SettingSliderRow(
            label = "Redupkan Home Screen (Hemat AMOLED)",
            value = config.homeScreenDimExtra,
            valueRange = 0.0f..0.60f,
            valueLabel = "${(config.homeScreenDimExtra * 100).roundToInt()}%",
            onValueChange = { onConfigChange(config.copy(homeScreenDimExtra = it)) }
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun BatteryAndS23Panel(
    config: WallpaperConfig,
    onConfigChange: (WallpaperConfig) -> Unit,
    onOpenSamsungGuide: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Battery efficiency card tailored for Galaxy S23
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (config.parallaxEnabled) Color(0xFF17253D) else Color(0xFF0F2A1F)
                )
                .border(
                    1.dp,
                    if (config.parallaxEnabled) Color(0xFF2563EB) else Color(0xFF16A34A),
                    RoundedCornerShape(14.dp)
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (config.parallaxEnabled) Icons.Rounded.AutoAwesome else Icons.Rounded.BatterySaver,
                contentDescription = null,
                tint = if (config.parallaxEnabled) Color(0xFF60A5FA) else Color(0xFF4ADE80),
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (config.parallaxEnabled) {
                        "Mode 3D Parallax Pintar (Rendah Daya)"
                    } else {
                        "Mode Ultra Hemat Baterai (0% CPU Idle)"
                    },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (config.parallaxEnabled) {
                        "Sensor giroskop aktif hanya saat layar terlihat, dibatasi 24 FPS, dan tidur otomatis saat HP diam."
                    } else {
                        "Wallpaper hanya menggambar ulang 1x per menit via sistem tanpa loop animasi. Ideal untuk layar 120Hz AMOLED S23."
                    },
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        SettingSwitchRow(
            title = "Efek 3D Parallax (Miringkan HP)",
            subtitle = "Latar, jam, dan objek bergerak dengan kedalaman berbeda",
            checked = config.parallaxEnabled,
            onCheckedChange = { onConfigChange(config.copy(parallaxEnabled = it)) }
        )

        if (config.parallaxEnabled) {
            SettingSliderRow(
                label = "Intensitas Gerak 3D",
                value = config.parallaxIntensity,
                valueRange = 0.15f..1.0f,
                valueLabel = "${(config.parallaxIntensity * 100).roundToInt()}%",
                onValueChange = { onConfigChange(config.copy(parallaxIntensity = it)) }
            )
        }

        SettingSwitchRow(
            title = "Hemat Baterai Otomatis",
            subtitle = "Matikan 3D Parallax otomatis saat Samsung Power Saving aktif",
            checked = config.ultraBatterySaver,
            onCheckedChange = { onConfigChange(config.copy(ultraBatterySaver = it)) }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        SectionLabel("Optimasi Layar Kunci & Home S23")

        SettingSwitchRow(
            title = "Jam Khusus Layar Kunci",
            subtitle = "Sembunyikan jam Depth saat HP terbuka di Home Screen",
            checked = config.lockScreenOnlyClock,
            onCheckedChange = { onConfigChange(config.copy(lockScreenOnlyClock = it)) }
        )

        SettingSliderRow(
            label = "Redupkan Home Screen (AMOLED)",
            value = config.homeScreenDimExtra,
            valueRange = 0.0f..0.45f,
            valueLabel = "${(config.homeScreenDimExtra * 100).roundToInt()}%",
            onValueChange = { onConfigChange(config.copy(homeScreenDimExtra = it)) }
        )

        FilledTonalButton(
            onClick = onOpenSamsungGuide,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Panduan Setup Samsung Galaxy S23", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
internal fun ColorSwatchRow(
    selectedArgb: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        WallpaperConfig.PRESET_COLORS.forEach { argb ->
            val selected = selectedArgb == argb
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color(0x55FFFFFF),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        val isDark = (argb == 0xFF1E293B.toInt())
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Warna terpilih",
                            tint = if (isDark) Color.White else Color(0xFF0F172A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null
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
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
