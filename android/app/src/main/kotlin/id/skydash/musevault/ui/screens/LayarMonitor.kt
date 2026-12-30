package id.skydash.musevault.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.core.PemformatKuotaToken
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.designsystem.ingatBentukJajarGenjang
import id.skydash.musevault.designsystem.ingatBentukKoma
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.AktivitasHarian
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.TelemetriSistem
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.ui.viewmodel.MonitorUiState
import id.skydash.musevault.ui.viewmodel.MonitorViewModel
import java.text.SimpleDateFormat
import java.util.Date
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
        saatSegarkan = viewModel::segarkanDanSinkronKuota,
        saatTambahAkun = saatTambahAkun,
        saatBukaAkun = viewModel::bukaAkun,
        saatUbahAutoApprove = viewModel::ubahModeAutoApprove,
        saatAlihAutoApproveLatar = viewModel::alihAutoApproveLatar,
        saatBersihkanLogAutoApprove = viewModel::bersihkanLogAutoApprove,
    )
}

@Composable
private fun KontenMonitor(
    state: MonitorUiState,
    saatSegarkan: () -> Unit,
    saatTambahAkun: () -> Unit,
    saatBukaAkun: (String) -> Unit,
    saatUbahAutoApprove: (AkunMuse, ModeAutoApprove) -> Unit,
    saatAlihAutoApproveLatar: (android.content.Context) -> Unit,
    saatBersihkanLogAutoApprove: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val totalRamSlotMb = state.sesiAktif.values.sumOf { it.ramPssMb.toDouble() }.toFloat()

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
                text = "Monitor",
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
                    deskripsi = "Segarkan telemetri",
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
            KartuPerformaKoneksi(
                telemetri = state.telemetri,
                totalRamSlotMb = totalRamSlotMb,
                sedangMengukur = state.sedangMengukur,
            )
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuAktivitas7Hari(riwayat = state.riwayat7Hari)
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuResourceVmMuse(
                state = state,
                totalRamSlotMb = totalRamSlotMb,
                saatBukaAkun = saatBukaAkun,
                saatUbahAutoApprove = saatUbahAutoApprove,
            )
        }

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuAutoApproveLatar(
                state = state,
                saatAlihAutoApproveLatar = saatAlihAutoApproveLatar,
                saatBersihkanLog = saatBersihkanLogAutoApprove,
            )
        }
    }
}

@Composable
private fun KartuPerformaKoneksi(
    telemetri: TelemetriSistem,
    totalRamSlotMb: Float,
    sedangMengukur: Boolean,
) {
    val token = LocalTokenMuse.current
    val totalRamGabungan = telemetri.ramTerpakaiAppMb + totalRamSlotMb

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
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
                    fontFeatureSettings = "tnum",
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
                fraksi = (totalRamGabungan / 512f).coerceIn(0.05f, 1f),
                ikon = Icons.Rounded.Storage,
                label = String.format(Locale.US, "%.0f MB App", totalRamGabungan),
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
                                .background(if (aktif) token.aksenTint else token.kartuSekunder),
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
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
            val bentukSesi = ingatBentukJajarGenjang(kemiringan = 7.dp)
            Box(
                modifier = Modifier
                    .clip(bentukSesi)
                    .background(token.aksenUtama)
                    .border(1.6.dp, token.tintaPanel, bentukSesi)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "$totalSesi SESI",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = token.teksPadaAksen,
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
                    val bentukBar = ingatBentukKoma(potongKananAtas = 8.dp, potongKiriBawah = 8.dp, potongSudutLain = 0.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(bentukBar)
                            .background(token.kartuSekunder)
                            .border(1.6.dp, token.tintaPanel, bentukBar),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (rasio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(rasio)
                                    .background(if (hariIni) token.aksenUtama else token.hijauTeks),
                            )
                        }
                        Text(
                            text = hari.jumlahSesi.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
private fun KartuResourceVmMuse(
    state: MonitorUiState,
    totalRamSlotMb: Float,
    saatBukaAkun: (String) -> Unit,
    saatUbahAutoApprove: (AkunMuse, ModeAutoApprove) -> Unit,
) {
    val token = LocalTokenMuse.current
    val jumlahVmTersinkron = state.daftarAkun.count {
        val res = state.petaResource[it.id]
        res != null && (res.idVm.isNotBlank() || res.statusVm.isNotBlank())
    }

    KartuPermukaan(jarakDalam = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Resource VM & Kuota Muse",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                color = token.teksUtama,
            )
            if (state.sedangSinkronKuota) {
                Text(
                    text = "Menyinkronkan...",
                    style = MaterialTheme.typography.labelMedium,
                    color = token.aksenTint,
                )
            }
        }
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
                judul = "RAM WebView",
                nilai = "${totalRamSlotMb.toInt()} MB",
                warnaNilai = token.aksenTint,
                modifier = Modifier.weight(1f),
            )
            KotakRingkasanKecil(
                judul = "VM Tersinkron",
                nilai = "$jumlahVmTersinkron/${state.daftarAkun.size}",
                warnaNilai = token.teksUtama,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (state.daftarAkun.isEmpty()) {
            Text(
                text = "Belum ada akun di brankas. Tambahkan akun untuk memantau VM dan kuota.",
                style = MaterialTheme.typography.bodyMedium,
                color = token.teksSekunder,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(token.kartuSekunder),
            ) {
                state.daftarAkun.forEachIndexed { indeks, akun ->
                    val sesiAktif = state.sesiAktif[akun.id]
                    val res = state.petaResource[akun.id]

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarAkunMuse(
                                nama = akun.alias,
                                warnaHex = akun.warnaPenanda.kodeHex,
                                aktif = sesiAktif != null,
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
                                val statusBaris = buildString {
                                    if (sesiAktif != null) {
                                        append("Aktif")
                                        if (sesiAktif.ramPssMb > 0f) append(" ${sesiAktif.ramPssMb.toInt()} MB")
                                    } else {
                                        append("Standby")
                                    }
                                    if (res != null && (res.tipeVm.isNotBlank() || res.statusVm.isNotBlank())) {
                                        val labelTipe = when {
                                            res.tipeVm.equals("hatch_cvm", ignoreCase = true) -> "CVM"
                                            res.tipeVm.equals("hatch_vm", ignoreCase = true) -> "Standard VM"
                                            res.tipeVm.isNotBlank() -> res.tipeVm
                                            else -> "VM"
                                        }
                                        append(" • $labelTipe")
                                        if (res.statusVm.isNotBlank()) append(" (${res.statusVm})")
                                    } else {
                                        append(" • VM belum disinkron")
                                    }
                                }
                                Text(
                                    text = statusBaris,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (sesiAktif != null) token.hijauTeks else token.teksSekunder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (res != null) {
                                    val vidInfo = if (res.limitVideoAktif) {
                                        "Limit video"
                                    } else {
                                        "Siap video"
                                    }
                                    val intInfo = when (res.interestsIklanAktif) {
                                        true -> " • Interests: ON (cek privasi)"
                                        false -> " • Interests: OFF"
                                        null -> ""
                                    }
                                    val konInfo = if (res.daftarKonektorTerdeteksi.isNotEmpty()) {
                                        " • ${res.daftarKonektorTerdeteksi.size} konektor"
                                    } else {
                                        ""
                                    }
                                    val taskInfo = if (res.jumlahTugasTerjadwal > 0) {
                                        " • ${res.jumlahTugasTerjadwal} tugas"
                                    } else {
                                        ""
                                    }
                                    Text(
                                        text = "$vidInfo$konInfo$taskInfo$intInfo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (res.limitVideoAktif || res.interestsIklanAktif == true) {
                                            token.merahTeks
                                        } else {
                                            token.teksSekunder
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { saatBukaAkun(akun.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = token.kartuUtama,
                                border = BorderStroke(0.5.dp, token.batasHalus),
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

                        if (res?.statusAuth == "invalid") {
                            Text(
                                text = "Sesi Muse berakhir, buka akun untuk login ulang",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = token.amberTeks,
                            )
                        }

                        if (res != null && (res.persenKuotaMingguan != null || res.nilaiKuotaPlan.isNotBlank())) {
                            val persen = res.persenKuotaMingguan?.coerceIn(0, 100)
                            val labelPaket = res.labelPlan.ifBlank { "Weekly" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (res.infoResetMingguan.isNotBlank()) {
                                        "$labelPaket • ${res.infoResetMingguan}"
                                    } else {
                                        labelPaket
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = token.teksSekunder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (persen != null) "Sisa $persen%" else res.nilaiKuotaPlan,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = token.teksUtama,
                                )
                            }
                            if (persen != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(token.batasHalus),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(persen / 100f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (persen <= 20) token.amberTeks else token.hijauTeks),
                                    )
                                }
                            }
                        }

                        if (res != null && (res.infoKuotaEkstra.isNotBlank() || res.persenKuotaEkstra != null)) {
                            val persenEkstra = res.persenKuotaEkstra?.coerceIn(0, 100)
                            val labelEkstra = res.labelEkstra.ifBlank { "Extra" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = labelEkstra,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = token.aksenTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (res.infoKuotaEkstra.isNotBlank()) {
                                        PemformatKuotaToken.formatTeksIndonesia(res.infoKuotaEkstra)
                                    } else if (persenEkstra != null) {
                                        "$persenEkstra% terpakai"
                                    } else {
                                        ""
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = token.aksenTint,
                                )
                            }
                            if (persenEkstra != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(token.batasHalus),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(persenEkstra / 100f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(token.aksenTint),
                                    )
                                }
                            }
                        }

                        val metaTambahan = buildString {
                            if (res != null && res.idVm.isNotBlank()) {
                                append("VM ${res.idVm.take(12)}...")
                                if (res.sinkronPadaMillis > 0L) {
                                    val pemformat = SimpleDateFormat("HH:mm", Locale.US)
                                    append(" • Sinkron ${pemformat.format(Date(res.sinkronPadaMillis))}")
                                }
                            } else if (res != null && res.sinkronPadaMillis > 0L) {
                                val pemformat = SimpleDateFormat("HH:mm", Locale.US)
                                val labelSt = res.statusVm.ifBlank { "terhubung" }
                                append("Status VM: $labelSt • Sinkron ${pemformat.format(Date(res.sinkronPadaMillis))}")
                            } else {
                                append("Tekan segarkan (↻) di kanan atas untuk sinkron kuota tanpa buka tab")
                            }
                        }
                        Text(
                            text = metaTambahan,
                            style = MaterialTheme.typography.labelMedium,
                            color = token.teksSekunder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Auto-Approve:",
                                style = MaterialTheme.typography.labelMedium,
                                color = token.teksSekunder,
                            )
                            ModeAutoApprove.entries.forEach { modeAa ->
                                val terpilih = akun.modeAutoApprove == modeAa
                                val warnaAktif = when (modeAa) {
                                    ModeAutoApprove.MATI -> token.teksUtama
                                    ModeAutoApprove.TERFILTER -> token.hijauTeks
                                    ModeAutoApprove.PENUH -> token.amberTeks
                                }
                                Surface(
                                    onClick = { saatUbahAutoApprove(akun, modeAa) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (terpilih) token.kartuUtama else Color.Transparent,
                                    border = BorderStroke(
                                        width = if (terpilih) 1.dp else 0.5.dp,
                                        color = if (terpilih) warnaAktif else token.batasHalus,
                                    ),
                                ) {
                                    Text(
                                        text = modeAa.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (terpilih) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (terpilih) warnaAktif else token.teksSekunder,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (indeks < state.daftarAkun.lastIndex) {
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

@Composable
private fun KartuAutoApproveLatar(
    state: MonitorUiState,
    saatAlihAutoApproveLatar: (android.content.Context) -> Unit,
    saatBersihkanLog: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val konteks = LocalContext.current
    androidx.compose.runtime.DisposableEffect(konteks) {
        val penerima = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                val aktif = intent?.getBooleanExtra(
                    id.skydash.musevault.sesi.LayananPenjagaAutoApprove.KUNCI_STATUS_AKTIF,
                    false,
                ) ?: false
                val wadah = (konteks.applicationContext as id.skydash.musevault.MuseApplication).wadah
                wadah.penyimpanLogAutoApprove.aturLatarAktif(aktif)
            }
        }
        ContextCompat.registerReceiver(
            konteks,
            penerima,
            android.content.IntentFilter(id.skydash.musevault.sesi.LayananPenjagaAutoApprove.AKSI_STATUS_BERUBAH),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            runCatching { konteks.unregisterReceiver(penerima) }
        }
    }
    val pemintaIzinNotif = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        saatAlihAutoApproveLatar(konteks)
    }

    KartuPermukaan(jarakDalam = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Auto-Approve Latar",
                style = MaterialTheme.typography.titleMedium,
                color = token.teksUtama,
            )
            Text(
                text = if (state.autoApproveLatarAktif) "Aktif" else "Mati",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (state.autoApproveLatarAktif) token.hijauTeks else token.teksSekunder,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Memantau hingga 3 akun secara bergiliran di latar belakang (notifikasi persisten). Mendukung tombol Setujui, Allow, maupun Selalu izinkan / Always allow sesuai mode akun.",
            style = MaterialTheme.typography.bodyMedium,
            color = token.teksSekunder,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (state.autoApproveLatarAktif) {
            TombolSekunderMuse(
                teks = "Hentikan Auto-Approve Latar",
                saatKlik = { saatAlihAutoApproveLatar(konteks) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            TombolUtamaMuse(
                teks = "Aktifkan Auto-Approve Latar",
                saatKlik = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(konteks, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        pemintaIzinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        saatAlihAutoApproveLatar(konteks)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Riwayat Persetujuan Otomatis",
                style = MaterialTheme.typography.labelLarge,
                color = token.teksUtama,
            )
            if (state.logAutoApprove.isNotEmpty()) {
                Text(
                    text = "Bersihkan",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = token.aksenTint,
                    modifier = Modifier.clickable(onClick = saatBersihkanLog),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (state.logAutoApprove.isEmpty()) {
            Text(
                text = "Belum ada klik persetujuan otomatis yang tercatat.",
                style = MaterialTheme.typography.bodyMedium,
                color = token.teksSekunder,
            )
        } else {
            val pemformat = SimpleDateFormat("dd MMM HH:mm", Locale.US)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.logAutoApprove.takeLast(10).reversed().forEach { log ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(token.kartuSekunder)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${log.namaAkun} • ${log.labelTombol}",
                            style = MaterialTheme.typography.labelMedium,
                            color = token.teksUtama,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = pemformat.format(Date(log.waktuMillis)),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = token.teksSekunder,
                        )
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
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = warnaNilai,
        )
    }
}
