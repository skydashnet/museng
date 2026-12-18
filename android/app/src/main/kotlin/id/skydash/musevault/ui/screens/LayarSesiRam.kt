package id.skydash.musevault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.ui.viewmodel.MonitorUiState
import id.skydash.musevault.ui.viewmodel.MonitorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LayarSesiRam(
    viewModel: MonitorViewModel,
    saatTambahAkun: () -> Unit,
    saatTampilkanPesan: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val pengamat = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.segarkanSemua()
            }
        }
        lifecycleOwner.lifecycle.addObserver(pengamat)
        onDispose { lifecycleOwner.lifecycle.removeObserver(pengamat) }
    }

    LaunchedEffect(Unit) {
        viewModel.efek.collect { pesan ->
            saatTampilkanPesan(pesan)
        }
    }

    KontenSesiRam(
        state = state,
        saatSegarkan = viewModel::segarkanSemua,
        saatTambahAkun = saatTambahAkun,
        saatBukaAkun = viewModel::bukaAkun,
        saatTutupSesi = viewModel::tidurkanAkun,
        saatBebaskanSemua = viewModel::tidurkanSemua,
        saatResetCookie = viewModel::resetCookieAkun,
    )
}

@Composable
private fun KontenSesiRam(
    state: MonitorUiState,
    saatSegarkan: () -> Unit,
    saatTambahAkun: () -> Unit,
    saatBukaAkun: (String) -> Unit,
    saatTutupSesi: (String, String) -> Unit,
    saatBebaskanSemua: () -> Unit,
    saatResetCookie: (String, String) -> Unit,
) {
    val token = LocalTokenMuse.current
    var targetReset by remember { mutableStateOf<AkunMuse?>(null) }
    val daftarAktif = state.sesiAktif.values.sortedBy { it.indeksSlot }
    val totalRamWebViewMb = daftarAktif.sumOf { it.ramPssMb.toDouble() }.toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(token.latarUtama)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Sesi & RAM",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    letterSpacing = (-0.6).sp,
                ),
                color = token.teksUtama,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TombolBulatHeader(
                    ikon = Icons.Rounded.Refresh,
                    deskripsi = "Segarkan daftar sesi",
                    saatKlik = saatSegarkan,
                )
                TombolBulatHeader(
                    ikon = Icons.Rounded.Add,
                    deskripsi = "Tambah akun baru",
                    warnaIkon = token.aksenTint,
                    saatKlik = saatTambahAkun,
                )
            }
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuPermukaan(jarakDalam = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${daftarAktif.size} Tab di RAM",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val ringkasanMem = if (totalRamWebViewMb > 0) {
                            "WebView $totalRamWebViewMb MB • Heap ${state.telemetri.ramHeapAppMb}/${state.telemetri.ramHeapMaksMb} MB"
                        } else {
                            "Heap ${state.telemetri.ramHeapAppMb}/${state.telemetri.ramHeapMaksMb} MB • ${state.daftarAkun.size} profil"
                        }
                        Text(
                            text = ringkasanMem,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = token.teksSekunder,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        onClick = saatBebaskanSemua,
                        enabled = daftarAktif.isNotEmpty(),
                        modifier = Modifier.defaultMinSize(minHeight = 42.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = if (daftarAktif.isNotEmpty()) token.merahLatar else token.kartuSekunder,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "Bebaskan",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (daftarAktif.isNotEmpty()) token.merahTeks else token.teksSekunder,
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Tab Aktif",
                    style = MaterialTheme.typography.titleMedium,
                    color = token.teksUtama,
                )
                Text(
                    text = "${daftarAktif.size} berjalan",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = token.teksSekunder,
                )
            }

            if (daftarAktif.isEmpty()) {
                KartuPermukaan {
                    Text(
                        text = "Belum ada proses sesi yang aktif di RAM. Buka salah satu akun dari Beranda saat ingin menggunakan Muse.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(token.kartuUtama),
                ) {
                    daftarAktif.forEachIndexed { idx, sesi ->
                        val akun = state.daftarAkun.firstOrNull { it.id == sesi.idAkun }
                        val res = state.petaResource[sesi.idAkun]
                        val alias = akun?.alias ?: "Akun Slot ${sesi.indeksSlot + 1}"
                        val warna = akun?.warnaPenanda?.kodeHex ?: 0xFF0062CC

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarAkunMuse(
                                nama = alias,
                                warnaHex = warna,
                                aktif = true,
                                pathAvatarLokal = res?.pathAvatarLokal.orEmpty(),
                                ukuran = 44.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alias,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = token.teksUtama,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = buildString {
                                    append("Durasi: ${formatDurasiSesi(sesi.dibukaPadaMillis)}")
                                    if (sesi.ramPssMb > 0f) append(" • ${sesi.ramPssMb.toInt()} MB")
                                    append(" • Slot ${sesi.indeksSlot + 1}")
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = token.teksSekunder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { saatBukaAkun(sesi.idAkun) },
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    color = token.aksenUtama,
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "Buka",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = token.teksPadaAksen,
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { saatTutupSesi(sesi.idAkun, alias) },
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    color = token.merahLatar,
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "Tutup",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = token.merahTeks,
                                        )
                                    }
                                }
                            }
                        }

                        if (idx < daftarAktif.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = token.pemisahIos,
                                modifier = Modifier.padding(start = 70.dp),
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Cookie Tersimpan",
                    style = MaterialTheme.typography.titleMedium,
                    color = token.teksUtama,
                )
                Text(
                    text = "${state.daftarAkun.size} profil",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = token.teksSekunder,
                )
            }

            if (state.daftarAkun.isEmpty()) {
                KartuPermukaan {
                    Text(
                        text = "Belum ada profil cookie tersimpan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(token.kartuUtama),
                ) {
                    state.daftarAkun.forEachIndexed { idx, akun ->
                        val res = state.petaResource[akun.id]
                        val statusTerakhir = if (akun.terakhirDibukaMillis > 0L) {
                            "${akun.jumlahDibuka}x dibuka • ${formatTanggalSesi(akun.terakhirDibukaMillis)}"
                        } else {
                            "Belum pernah dibuka"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarAkunMuse(
                                nama = akun.alias,
                                warnaHex = akun.warnaPenanda.kodeHex,
                                aktif = state.sesiAktif.containsKey(akun.id),
                                pathAvatarLokal = res?.pathAvatarLokal.orEmpty(),
                                ukuran = 44.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = akun.alias,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = token.teksUtama,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = statusTerakhir,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = token.teksSekunder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { targetReset = akun },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = token.aksenUtama.copy(alpha = 0.14f),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = token.aksenTint,
                                    )
                                }
                            }
                        }

                        if (idx < state.daftarAkun.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = token.pemisahIos,
                                modifier = Modifier.padding(start = 70.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    targetReset?.let { akun ->
        AlertDialog(
            onDismissRequest = { targetReset = null },
            containerColor = token.kartuUtama,
            title = { Text("Reset cookie ${akun.alias}?", color = token.teksUtama) },
            text = {
                Text(
                    text = "Direktori data WebView akun ini akan dibersihkan sehingga Anda perlu login ulang saat membukanya nanti. Catatan dan pengaturan proxy tetap tersimpan.",
                    color = token.teksSekunder,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        saatResetCookie(akun.id, akun.alias)
                        targetReset = null
                    },
                ) {
                    Text("Reset Cookie", color = token.merahTeks)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetReset = null }) {
                    Text("Batal", color = token.teksUtama)
                }
            },
        )
    }
}

private fun formatDurasiSesi(mulaiMillis: Long): String {
    val selisihDetik = ((System.currentTimeMillis() - mulaiMillis) / 1000L).coerceAtLeast(0L)
    val jam = selisihDetik / 3600L
    val menit = (selisihDetik % 3600L) / 60L
    val detik = selisihDetik % 60L
    return when {
        jam > 0L -> "${jam}j ${menit}m"
        menit > 0L -> "${menit}m ${detik}d"
        else -> "${detik}d"
    }
}

private fun formatTanggalSesi(waktuMillis: Long): String {
    val pemformat = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
    return pemformat.format(Date(waktuMillis))
}
