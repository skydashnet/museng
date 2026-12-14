package id.skydash.musevault.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.designsystem.AvatarInisialAkun
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.domain.model.AktivitasHarian
import id.skydash.musevault.domain.model.TelemetriSistem
import id.skydash.musevault.ui.viewmodel.MonitorUiState
import id.skydash.musevault.ui.viewmodel.MonitorViewModel
import java.util.Locale

@Composable
fun LayarMonitor(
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

    KontenMonitor(
        state = state,
        saatSegarkan = viewModel::segarkanSemua,
        saatTambahAkun = saatTambahAkun,
        saatBukaAkun = viewModel::bukaAkun,
    )
}

@Composable
private fun KontenMonitor(
    state: MonitorUiState,
    saatSegarkan: () -> Unit,
    saatTambahAkun: () -> Unit,
    saatBukaAkun: (String) -> Unit,
) {
    val token = LocalTokenMuse.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(token.latarUtama)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = 104.dp),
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
                text = "Monitor",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                ),
                color = token.teksUtama,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TombolBulatHeader(
                    ikon = Icons.Rounded.Refresh,
                    deskripsi = "Segarkan telemetri",
                    saatKlik = saatSegarkan,
                )
                TombolBulatHeader(
                    ikon = Icons.Rounded.Add,
                    deskripsi = "Tambah akun baru",
                    warnaIkon = token.aksenUtama,
                    saatKlik = saatTambahAkun,
                )
            }
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuPerformaKoneksi(
                telemetri = state.telemetri,
                sedangMengukur = state.sedangMengukur,
            )
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuAktivitas7Hari(riwayat = state.riwayat7Hari)
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuStatusProfilAkun(
                state = state,
                saatBukaAkun = saatBukaAkun,
            )
        }
    }
}

@Composable
private fun KartuPerformaKoneksi(
    telemetri: TelemetriSistem,
    sedangMengukur: Boolean,
) {
    val token = LocalTokenMuse.current
    KartuPermukaan(jarakDalam = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Performa & Koneksi",
                style = MaterialTheme.typography.bodyMedium,
                color = token.teksSekunder,
            )
            Text(
                text = telemetri.terakhirDicekJam,
                style = MaterialTheme.typography.labelMedium,
                color = token.teksSekunder,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            val angkaUtama = when {
                sedangMengukur && telemetri.terakhirDicekJam == "--:--:--" -> "..."
                telemetri.terhubungKeMuse && telemetri.latensiMuseMs != null ->
                    telemetri.latensiMuseMs.toString()
                else -> "Offline"
            }
            Text(
                text = angkaUtama,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (telemetri.terhubungKeMuse || angkaUtama == "...") {
                    token.teksUtama
                } else {
                    token.merahTeks
                },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (telemetri.terhubungKeMuse) "ms muse.ai" else "muse.ai",
                style = MaterialTheme.typography.bodyLarge,
                color = token.teksSekunder,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MeterMatriksTitik(
                fraksi = (telemetri.persenRamPerangkat / 100f).coerceIn(0f, 1f),
                ikon = Icons.Rounded.Memory,
                label = "${telemetri.persenRamPerangkat}% RAM HP",
                modifier = Modifier.weight(1f),
            )
            MeterMatriksTitik(
                fraksi = (telemetri.ramTerpakaiAppMb / 256f).coerceIn(0.05f, 1f),
                ikon = Icons.Rounded.Storage,
                label = String.format(Locale.US, "%.1f MB App", telemetri.ramTerpakaiAppMb),
                modifier = Modifier.weight(1f),
            )
            val rasioHeap = if (telemetri.ramHeapMaksMb > 0) {
                (telemetri.ramHeapAppMb.toFloat() / telemetri.ramHeapMaksMb.toFloat()).coerceIn(0.05f, 1f)
            } else {
                0.1f
            }
            MeterMatriksTitik(
                fraksi = rasioHeap,
                ikon = Icons.Rounded.Public,
                label = "${telemetri.ramHeapAppMb} MB Heap",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MeterMatriksTitik(
    fraksi: Float,
    ikon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val totalTitik = 15
    val titikAktif = (fraksi * totalTitik).toInt().coerceIn(0, totalTitik)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (baris in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (kolom in 0 until 5) {
                        val urutan = baris * 5 + kolom
                        val aktif = urutan < titikAktif
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (aktif) token.aksenUtama else token.kartuSekunder),
                        )
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = ikon,
                contentDescription = null,
                tint = token.teksSekunder,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = token.teksSekunder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun KartuAktivitas7Hari(
    riwayat: List<AktivitasHarian>,
) {
    val token = LocalTokenMuse.current
    val totalSesi = riwayat.sumOf { it.jumlahSesi }
    val nilaiMaks = (riwayat.maxOfOrNull { it.jumlahSesi } ?: 0).coerceAtLeast(1)

    KartuPermukaan(jarakDalam = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Ringkasan Mingguan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = token.teksSekunder,
                )
                Text(
                    text = "Aktivitas 7 Hari",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = token.teksUtama,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(token.aksenUtama.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "$totalSesi sesi",
                    style = MaterialTheme.typography.labelLarge,
                    color = token.aksenUtama,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            riwayat.forEachIndexed { indeks, hari ->
                val hariIni = indeks == riwayat.lastIndex
                val rasio = if (hari.jumlahSesi == 0) 0f else (hari.jumlahSesi.toFloat() / nilaiMaks.toFloat()).coerceIn(0.18f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(token.kartuSekunder),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (rasio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(rasio)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (hariIni) token.aksenUtama else token.hijauTeks,
                                    ),
                            )
                        }
                        Text(
                            text = hari.jumlahSesi.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (rasio > 0.2f) Color.White else token.teksSekunder,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(
                        text = hari.labelHari,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (hariIni) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (hariIni) token.teksUtama else token.teksSekunder,
                    )
                }
            }
        }
    }
}

@Composable
private fun KartuStatusProfilAkun(
    state: MonitorUiState,
    saatBukaAkun: (String) -> Unit,
) {
    val token = LocalTokenMuse.current
    val jumlahProxy = state.daftarAkun.count { it.proxy.aktif }
    val totalBuka = state.daftarAkun.sumOf { it.jumlahDibuka }

    KartuPermukaan(jarakDalam = PaddingValues(18.dp)) {
        Text(
            text = "Status & Profil Akun",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = token.teksUtama,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KotakRingkasanKecil(
                judul = "Tab RAM",
                nilai = "${state.sesiAktif.size}/${KonstantaMuse.JUMLAH_SLOT_PROSES}",
                warnaNilai = token.hijauTeks,
                modifier = Modifier.weight(1f),
            )
            KotakRingkasanKecil(
                judul = "Pakai Proxy",
                nilai = "$jumlahProxy/${state.daftarAkun.size}",
                warnaNilai = token.aksenUtama,
                modifier = Modifier.weight(1f),
            )
            KotakRingkasanKecil(
                judul = "Total Buka",
                nilai = "$totalBuka",
                warnaNilai = token.teksUtama,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (state.daftarAkun.isEmpty()) {
            Text(
                text = "Belum ada akun di brankas. Tambahkan akun untuk melihat status profil.",
                style = MaterialTheme.typography.bodyMedium,
                color = token.teksSekunder,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.daftarAkun.forEach { akun ->
                    val aktif = state.sesiAktif[akun.id]
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = token.kartuSekunder,
                        border = BorderStroke(1.dp, token.batasHalus),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarInisialAkun(
                                nama = akun.alias,
                                warnaHex = akun.warnaPenanda.kodeHex,
                                aktif = aktif != null,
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
                                    text = if (aktif != null) {
                                        "Aktif (Slot ${aktif.indeksSlot + 1}) - ${akun.proxy.ringkasan()}"
                                    } else {
                                        "Standby - ${akun.proxy.ringkasan()}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (aktif != null) token.hijauTeks else token.teksSekunder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { saatBukaAkun(akun.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = token.kartuUtama,
                                border = BorderStroke(1.dp, token.batasHalus),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "Buka",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = token.teksUtama,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KotakRingkasanKecil(
    judul: String,
    nilai: String,
    warnaNilai: Color,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(token.kartuSekunder)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = judul,
            style = MaterialTheme.typography.labelMedium,
            color = token.teksSekunder,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = nilai,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = warnaNilai,
        )
    }
}
