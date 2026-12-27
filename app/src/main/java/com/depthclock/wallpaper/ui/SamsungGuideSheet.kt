package com.depthclock.wallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamsungGuideSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Panduan Khusus Samsung Galaxy S23",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Ikuti 3 langkah singkat ini agar efek Depth Clock tampil sempurna tanpa jam dobel dan super hemat baterai di One UI:",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            GuideStepCard(
                number = "1",
                title = "Terapkan ke Home Screen & Lock Screen",
                body = "Ketuk 'Terapkan' di pojok kanan atas. Jika pratinjau Samsung One UI hanya menawarkan Layar Kunci, terapkan lewat:\n" +
                    "Pengaturan → Wallpaper dan gaya → Ubah wallpaper → Wallpaper Live → DepthClock Live → pilih 'Layar utama dan Layar kunci'.\n" +
                    "Aman! Wallpaper Live TIDAK akan menghapus atau mengubah susunan ikon aplikasi, folder, dock, maupun widget Home Screen Anda."
            )

            GuideStepCard(
                number = "2",
                title = "Hilangkan Jam Bawaan One UI 7/8/9 (Agar Tidak Dobel)",
                body = "Karena LockStar versi baru tidak lagi punya tombol hapus jam, gunakan salah satu dari 2 cara aman ini:\n" +
                    "• Cara 1 (Paling Mudah — Trik Transparansi 0%): Tekan & tahan Layar Kunci → ketuk jam bawaan → pilih gaya font satu warna → geser Warna ke paling kanan (ikon pelangi / More colors) → tarik slider Transparansi ke 0% → perkecil & geser ke pojok → Selesai.\n" +
                    "• Cara 2 (Good Lock → ClockFace): Buka Good Lock → ClockFace → buat jam Lock Screen baru → hapus elemen jam atau atur opasitasnya ke 0% → Terapkan."
            )

            GuideStepCard(
                number = "3",
                title = "Tips Foto Lebar & Hemat Baterai S23",
                body = "• Untuk foto keluarga / foto lebar, ketuk tombol 'Pas Lebar' atau turunkan Zoom Foto di bawah 100%, lalu pilih 'Blur Halus' agar bagian atas menyatu alami ala iOS.\n" +
                    "• Biarkan '3D Parallax' nonaktif jika ingin konsumsi baterai nyaris 0% (render 1x/menit saja).\n" +
                    "• Pastikan DepthClock tidak masuk daftar 'Aplikasi tidur dalam (Deep sleeping apps)' di Pengaturan → Baterai agar jam selalu tepat waktu."
            )

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Mengerti", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun GuideStepCard(
    number: String,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}
