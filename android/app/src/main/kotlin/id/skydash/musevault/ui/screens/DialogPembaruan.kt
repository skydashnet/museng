package id.skydash.musevault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.StatusUnduhanApk
import id.skydash.musevault.sesi.PemasangApkAndroid
import id.skydash.musevault.ui.viewmodel.PembaruanUiState

@Composable
fun DialogPembaruanAplikasi(
    state: PembaruanUiState,
    saatMulaiUnduh: ((String) -> Unit) -> Unit,
    saatTutup: () -> Unit,
) {
    val info = state.infoPembaruan ?: return
    if (!state.tampilkanDialogPembaruan || !info.adaPembaruan) return

    val token = LocalTokenMuse.current
    val konteks = LocalContext.current

    AlertDialog(
        onDismissRequest = saatTutup,
        containerColor = token.kartuUtama,
        title = {
            Text(
                text = "Pembaruan v${info.versiTerbaru} Tersedia",
                color = token.teksUtama,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (info.ukuranByte > 0L) {
                    val ukuranMb = info.ukuranByte / (1024.0 * 1024.0)
                    Text(
                        text = String.format(java.util.Locale.US, "Ukuran file: %.1f MB", ukuranMb),
                        style = MaterialTheme.typography.labelMedium,
                        color = token.teksSekunder,
                    )
                }
                if (info.catatanRilis.isNotBlank()) {
                    Text(
                        text = info.catatanRilis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                }

                when (val status = state.statusUnduhan) {
                    is StatusUnduhanApk.Mengunduh -> {
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { status.persen / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = token.aksenUtama,
                            trackColor = token.kartuSekunder,
                        )
                        Text(
                            text = "Mengunduh pembaruan... ${status.persen}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = token.teksSekunder,
                        )
                    }

                    is StatusUnduhanApk.Selesai -> {
                        Text(
                            text = "APK selesai diunduh dan siap dipasang.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = token.hijauTeks,
                        )
                        TombolUtamaMuse(
                            teks = "Pasang Sekarang",
                            saatKlik = {
                                if (PemasangApkAndroid.apakahIzinPasangAktif(konteks)) {
                                    PemasangApkAndroid.pasangDariBerkas(konteks, status.pathBerkasApk)
                                } else {
                                    PemasangApkAndroid.bukaPengaturanIzinPasang(konteks)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is StatusUnduhanApk.Gagal -> {
                        Text(
                            text = status.pesan,
                            style = MaterialTheme.typography.bodyMedium,
                            color = token.merahTeks,
                        )
                    }

                    StatusUnduhanApk.Siap -> Unit
                }
            }
        },
        confirmButton = {
            if (state.statusUnduhan !is StatusUnduhanApk.Mengunduh &&
                state.statusUnduhan !is StatusUnduhanApk.Selesai
            ) {
                TextButton(
                    onClick = {
                        saatMulaiUnduh { pathApk ->
                            if (PemasangApkAndroid.apakahIzinPasangAktif(konteks)) {
                                PemasangApkAndroid.pasangDariBerkas(konteks, pathApk)
                            } else {
                                PemasangApkAndroid.bukaPengaturanIzinPasang(konteks)
                            }
                        }
                    },
                ) {
                    Text("Unduh & Pasang", color = token.aksenUtama)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = saatTutup) {
                Text("Nanti", color = token.teksUtama)
            }
        },
    )
}
