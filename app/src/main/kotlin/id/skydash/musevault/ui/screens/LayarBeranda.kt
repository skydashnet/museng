package id.skydash.musevault.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.KontrolSegmenIos
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.ui.viewmodel.BerandaUiState
import id.skydash.musevault.ui.viewmodel.BerandaViewModel
import id.skydash.musevault.ui.viewmodel.FilterBeranda
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun LayarBeranda(
    viewModel: BerandaViewModel,
    saatTambahAkun: () -> Unit,
    saatUbahAkun: (String) -> Unit,
    saatTampilkanPesan: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val pengamat = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.segarkanStatusSesi()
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

    KontenBeranda(
        state = state,
        saatTambahAkun = saatTambahAkun,
        saatUbahAkun = saatUbahAkun,
        saatPilihFilter = viewModel::pilihFilter,
        saatBukaAkun = viewModel::bukaAkun,
        saatTidurkanAkun = viewModel::tidurkanAkun,
        saatHapusAkun = viewModel::hapusAkun,
        saatMuatUlang = viewModel::muatUlang,
    )
}

@Composable
private fun KontenBeranda(
    state: BerandaUiState,
    saatTambahAkun: () -> Unit,
    saatUbahAkun: (String) -> Unit,
    saatPilihFilter: (FilterBeranda) -> Unit,
    saatBukaAkun: (String) -> Unit,
    saatTidurkanAkun: (String, String) -> Unit,
    saatHapusAkun: (String, String) -> Unit,
    saatMuatUlang: () -> Unit,
) {
    val token = LocalTokenMuse.current
    var indeksTerpilih by remember(state.akunTersaring.size) { mutableIntStateOf(0) }
    var targetHapus by remember { mutableStateOf<AkunMuse?>(null) }

    val daftarTampil = state.akunTersaring
    val indeksAman = if (daftarTampil.isEmpty()) 0 else indeksTerpilih.coerceIn(0, daftarTampil.lastIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(token.latarUtama)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        HeaderBerandaIos(
            state = state,
            saatSegarkan = saatMuatUlang,
            saatTambahAkun = saatTambahAkun,
        )

        val daftarFilter = FilterBeranda.entries
        val labelFilter = listOf(
            "Semua (${state.semuaAkun.size})",
            "Aktif (${state.jumlahAktif})",
            "Baru (${state.jumlahBaru})",
        )
        KontrolSegmenIos(
            daftarLabel = labelFilter,
            indeksTerpilih = daftarFilter.indexOf(state.filterAktif).coerceAtLeast(0),
            saatPilih = { idx ->
                indeksTerpilih = 0
                saatPilihFilter(daftarFilter[idx])
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        when {
            state.sedangMemuat -> {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    KartuPermukaan {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = token.aksenTint,
                                strokeWidth = 2.5.dp,
                            )
                            Text(
                                text = "Membuka brankas terenkripsi...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = token.teksUtama,
                            )
                        }
                    }
                }
            }

            state.pesanKesalahan != null -> {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    KartuPermukaan {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = token.merahTeks)
                            Text(
                                text = state.pesanKesalahan,
                                style = MaterialTheme.typography.bodyMedium,
                                color = token.merahTeks,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        TombolUtamaMuse(teks = "Muat Ulang", saatKlik = saatMuatUlang)
                    }
                }
            }

            state.semuaAkun.isEmpty() -> {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    KartuStatusKosongBeranda(saatTambahAkun = saatTambahAkun)
                }
            }

            daftarTampil.isEmpty() -> {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    KartuPermukaan {
                        Text(
                            text = "Belum ada akun pada kategori ${state.filterAktif.label}.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TombolSekunderMuse(
                            teks = "Lihat Semua Akun",
                            saatKlik = { saatPilihFilter(FilterBeranda.SEMUA) },
                        )
                    }
                }
            }

            else -> {
                DekKartuGeserIos(
                    daftarAkun = daftarTampil,
                    indeksAktif = indeksAman,
                    petaSesi = state.sesiAktif,
                    petaResource = state.petaResource,
                    saatUbahIndeks = { indeksTerpilih = it },
                    saatBukaAkun = saatBukaAkun,
                    saatTidurkan = saatTidurkanAkun,
                    saatUbahAkun = saatUbahAkun,
                    saatHapusAkun = { targetHapus = it },
                )

                SeksiSemuaKartu(
                    daftarAkun = daftarTampil,
                    indeksAktif = indeksAman,
                    petaSesi = state.sesiAktif,
                    petaResource = state.petaResource,
                    saatPilihKartu = { indeksTerpilih = it },
                    saatBukaAkun = saatBukaAkun,
                )
            }
        }
    }

    targetHapus?.let { akun ->
        AlertDialog(
            onDismissRequest = { targetHapus = null },
            containerColor = token.kartuUtama,
            title = { Text("Hapus ${akun.alias}?", color = token.teksUtama) },
            text = {
                Text(
                    text = "Akun akan dihapus dari brankas terenkripsi dan sesi aktifnya dihentikan.",
                    color = token.teksSekunder,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        saatHapusAkun(akun.id, akun.alias)
                        targetHapus = null
                    },
                ) {
                    Text("Hapus", color = token.merahTeks)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetHapus = null }) {
                    Text("Batal", color = token.teksUtama)
                }
            },
        )
    }
}

@Composable
private fun HeaderBerandaIos(
    state: BerandaUiState,
    saatSegarkan: () -> Unit,
    saatTambahAkun: () -> Unit,
) {
    val token = LocalTokenMuse.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Muse Multi",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    letterSpacing = (-0.6).sp,
                ),
                color = token.teksUtama,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val online = state.telemetri.terhubungKeMuse && state.telemetri.latensiMuseMs != null
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                state.sedangMenyegarkan -> token.aksenTint
                                online -> token.hijauTeks
                                else -> token.amberTeks
                            },
                        ),
                )
                val infoKoneksi = when {
                    state.sedangMenyegarkan -> "Menyinkronkan kuota & koneksi..."
                    online -> "Online • ${state.telemetri.latensiMuseMs} ms"
                    state.telemetri.terakhirDicekJam != "--:--:--" -> "Offline • muse.ai tidak terjangkau"
                    else -> "Siap"
                }
                Text(
                    text = infoKoneksi,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (online || state.sedangMenyegarkan) token.teksSekunder else token.amberTeks,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TombolBulatHeader(
                ikon = Icons.Rounded.Refresh,
                deskripsi = "Segarkan status sesi dan koneksi",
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
}

@Composable
private fun DekKartuGeserIos(
    daftarAkun: List<AkunMuse>,
    indeksAktif: Int,
    petaSesi: Map<String, StatusSesiAktif>,
    petaResource: Map<String, InfoResourceMuse>,
    saatUbahIndeks: (Int) -> Unit,
    saatBukaAkun: (String) -> Unit,
    saatTidurkan: (String, String) -> Unit,
    saatUbahAkun: (String) -> Unit,
    saatHapusAkun: (AkunMuse) -> Unit,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = indeksAktif,
        pageCount = { daftarAkun.size },
    )

    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != indeksAktif) {
            haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            saatUbahIndeks(pagerState.settledPage)
        }
    }

    LaunchedEffect(indeksAktif) {
        if (indeksAktif != pagerState.currentPage && indeksAktif in daftarAkun.indices) {
            pagerState.animateScrollToPage(
                page = indeksAktif,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 3,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                pagerSnapDistance = PagerSnapDistance.atMost(1),
                snapAnimationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(254.dp),
        ) { halaman ->
            val akun = daftarAkun[halaman]
            val res = petaResource[akun.id]
            val offset = pagerState.getOffsetDistanceInPages(halaman)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f - abs(offset))
                    .graphicsLayer {
                        val absOff = abs(offset)
                        if (offset < 0f) {
                            // Kartu yang sedang digeser keluar ke kiri ikut jari dengan kemiringan natural.
                            translationX = offset * size.width * 0.14f
                            rotationZ = (offset * 5.5f).coerceAtLeast(-7f)
                            alpha = (1f + offset * 0.35f).coerceIn(0f, 1f)
                        } else {
                            // Kartu di belakang ditumpuk tepat di belakang kartu depan ala Apple Wallet.
                            translationX = -(offset * size.width)
                            val skala = (1f - offset * 0.055f).coerceAtLeast(0.84f)
                            scaleX = skala
                            scaleY = skala
                            translationY = -(offset * 15.dp.toPx())
                            alpha = if (absOff > 2.6f) 0f else (1f - offset * 0.14f).coerceIn(0f, 1f)
                        }
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                KartuDekFokus(
                    akun = akun,
                    statusSesi = petaSesi[akun.id],
                    resourceMuse = res,
                    indeksUrutan = halaman + 1,
                    saatBuka = { saatBukaAkun(akun.id) },
                    saatTidurkan = { saatTidurkan(akun.id, akun.alias) },
                    saatUbah = { saatUbahAkun(akun.id) },
                    saatMintaHapus = { saatHapusAkun(akun) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val maksTitik = daftarAkun.size.coerceAtMost(8)
                for (i in 0 until maksTitik) {
                    val aktif = (indeksAktif % maksTitik) == i
                    Box(
                        modifier = Modifier
                            .width(if (aktif) 24.dp else 7.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (aktif) token.aksenTint else token.batasHalus),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${indeksAktif + 1}/${daftarAkun.size}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = token.teksSekunder,
                )
                TombolNavigasiDek(
                    ikon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    deskripsi = "Kartu sebelumnya",
                    aktif = daftarAkun.size > 1 && indeksAktif > 0,
                    saatKlik = {
                        val target = (indeksAktif - 1).coerceAtLeast(0)
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                )
                TombolNavigasiDek(
                    ikon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    deskripsi = "Kartu berikutnya",
                    aktif = daftarAkun.size > 1 && indeksAktif < daftarAkun.lastIndex,
                    saatKlik = {
                        val target = (indeksAktif + 1).coerceAtMost(daftarAkun.lastIndex)
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                )
            }
        }
    }
}

@Composable
private fun KartuDekFokus(
    akun: AkunMuse,
    statusSesi: StatusSesiAktif?,
    resourceMuse: InfoResourceMuse?,
    indeksUrutan: Int,
    saatBuka: () -> Unit,
    saatTidurkan: () -> Unit,
    saatUbah: () -> Unit,
    saatMintaHapus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kodeMonogram = remember(akun.alias, indeksUrutan) { buatMonogramPendek(akun.alias, indeksUrutan) }
    val bentuk = RoundedCornerShape(26.dp)
    var menuTerbuka by remember { mutableStateOf(false) }

    val gradien = Brush.linearGradient(
        colors = listOf(
            Color(akun.warnaPenanda.kodeHex),
            Color(akun.warnaPenanda.kodeGradienAkhir),
        ),
    )

    val infoBarisUtamaBawah = buildString {
        if (resourceMuse?.statusAuth == "invalid") {
            append("Perlu login ulang")
            if (resourceMuse.labelPlan.isNotBlank()) append(" • ${resourceMuse.labelPlan}")
        } else if (resourceMuse?.persenKuotaMingguan != null) {
            val labelPaket = resourceMuse.labelPlan.ifBlank { "Weekly" }
            append("Sisa ${resourceMuse.persenKuotaMingguan}% • $labelPaket")
        } else if (resourceMuse?.nilaiKuotaPlan?.isNotBlank() == true) {
            val labelPaket = resourceMuse.labelPlan.ifBlank { "Plan" }
            append("${resourceMuse.nilaiKuotaPlan} • $labelPaket")
        } else if (resourceMuse?.statusVm?.isNotBlank() == true) {
            append("VM ${resourceMuse.statusVm}")
            if (resourceMuse.tipeVm.isNotBlank()) append(" • ${formatTipeVmPendek(resourceMuse.tipeVm)}")
        } else if (statusSesi != null) {
            append("Aktif Slot ${statusSesi.indeksSlot + 1}")
            if (statusSesi.ramPssMb > 0f) append(" • ${statusSesi.ramPssMb.toInt()} MB")
        } else {
            append("Siaga • ${akun.modePeramban.label}")
        }
    }

    val infoBarisKeduaBawah = buildString {
        when {
            resourceMuse?.infoKuotaEkstra?.isNotBlank() == true -> {
                val prefiksEkstra = resourceMuse.labelEkstra.ifBlank { "Extra" }
                append("$prefiksEkstra: ${resourceMuse.infoKuotaEkstra}")
            }
            resourceMuse?.infoResetMingguan?.isNotBlank() == true -> append(resourceMuse.infoResetMingguan)
            statusSesi != null && statusSesi.ramPssMb > 0f ->
                append("RAM ${statusSesi.ramPssMb.toInt()} MB • ${akun.proxy.ringkasan()}")
            akun.catatan.isNotBlank() -> append("${akun.proxy.ringkasan()} • ${akun.catatan}")
            else -> append("${akun.proxy.ringkasan()} • ${akun.jumlahDibuka}x dibuka")
        }
    }

    Box(
        modifier = modifier
            .height(218.dp)
            .shadow(
                elevation = 12.dp,
                shape = bentuk,
                ambientColor = Color.Black.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.28f),
            )
            .clip(bentuk)
            .background(brush = gradien)
            .clickable(onClick = saatBuka),
    ) {
        Text(
            text = kodeMonogram,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 68.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp,
            ),
            color = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 22.dp, bottom = 26.dp),
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarAkunMuse(
                    nama = akun.alias,
                    warnaHex = akun.warnaPenanda.kodeHex,
                    aktif = statusSesi != null,
                    pathAvatarLokal = resourceMuse?.pathAvatarLokal.orEmpty(),
                    ukuran = 52.dp,
                    warnaBingkai = Color.White.copy(alpha = 0.72f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = akun.alias,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(akun.email.ifBlank { akun.urlAwal.removePrefix("https://") })
                            if (akun.modeAutoApprove != ModeAutoApprove.MATI) {
                                append(" • Auto: ${akun.modeAutoApprove.label}")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuTerbuka = true },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Menu akun ${akun.alias}",
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(
                        expanded = menuTerbuka,
                        onDismissRequest = { menuTerbuka = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Ubah Profil & Proxy") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuTerbuka = false
                                saatUbah()
                            },
                        )
                        if (statusSesi != null) {
                            DropdownMenuItem(
                                text = { Text("Tidurkan Sesi") },
                                leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                                onClick = {
                                    menuTerbuka = false
                                    saatTidurkan()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Hapus Akun", color = Color(0xFFB91C1C)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFB91C1C))
                            },
                            onClick = {
                                menuTerbuka = false
                                saatMintaHapus()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = infoBarisUtamaBawah,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = infoBarisKeduaBawah,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    onClick = saatBuka,
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.NorthEast,
                            contentDescription = "Buka Muse untuk ${akun.alias}",
                            tint = Color(0xFF0B0F17),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TombolNavigasiDek(
    ikon: androidx.compose.ui.graphics.vector.ImageVector,
    deskripsi: String,
    aktif: Boolean,
    saatKlik: () -> Unit,
) {
    val token = LocalTokenMuse.current
    Surface(
        onClick = saatKlik,
        enabled = aktif,
        modifier = Modifier.size(40.dp),
        shape = CircleShape,
        color = token.kartuUtama,
        border = BorderStroke(0.5.dp, token.batasHalus),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = ikon,
                contentDescription = deskripsi,
                tint = if (aktif) token.teksUtama else token.teksSekunder.copy(alpha = 0.35f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SeksiSemuaKartu(
    daftarAkun: List<AkunMuse>,
    indeksAktif: Int,
    petaSesi: Map<String, StatusSesiAktif>,
    petaResource: Map<String, InfoResourceMuse>,
    saatPilihKartu: (Int) -> Unit,
    saatBukaAkun: (String) -> Unit,
) {
    val token = LocalTokenMuse.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SEMUA KARTU (${daftarAkun.size})",
                style = MaterialTheme.typography.labelLarge,
                color = token.teksSekunder,
            )
            Text(
                text = "Geser dek atau ketuk",
                style = MaterialTheme.typography.labelMedium,
                color = token.teksSekunder,
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = daftarAkun,
                key = { _, akun -> akun.id },
            ) { indeks, akun ->
                val terpilih = indeks == indeksAktif
                val sesi = petaSesi[akun.id]
                val res = petaResource[akun.id]
                val aktifDiRam = sesi != null

                val infoKecil = when {
                    res?.persenKuotaMingguan != null -> "Sisa ${res.persenKuotaMingguan}%"
                    aktifDiRam && sesi.ramPssMb > 0f -> "${sesi.ramPssMb.toInt()} MB RAM"
                    aktifDiRam -> "Aktif di RAM"
                    res?.statusVm?.isNotBlank() == true -> "VM ${res.statusVm}"
                    else -> "${akun.jumlahDibuka}x dibuka"
                }

                Surface(
                    onClick = { saatPilihKartu(indeks) },
                    modifier = Modifier.width(136.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = token.kartuUtama,
                    border = BorderStroke(
                        width = if (terpilih) 1.5.dp else 0.5.dp,
                        color = if (terpilih) Color(akun.warnaPenanda.kodeHex) else token.batasHalus,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarAkunMuse(
                                nama = akun.alias,
                                warnaHex = akun.warnaPenanda.kodeHex,
                                aktif = aktifDiRam,
                                pathAvatarLokal = res?.pathAvatarLokal.orEmpty(),
                                ukuran = 40.dp,
                            )

                            Surface(
                                onClick = { saatBukaAkun(akun.id) },
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape,
                                color = if (terpilih) Color(akun.warnaPenanda.kodeHex) else token.kartuSekunder,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.NorthEast,
                                        contentDescription = "Buka ${akun.alias}",
                                        tint = if (terpilih) Color.White else token.teksUtama,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = akun.alias,
                                style = MaterialTheme.typography.labelLarge,
                                color = token.teksUtama,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = infoKecil,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (aktifDiRam) token.hijauTeks else token.teksSekunder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KartuStatusKosongBeranda(
    saatTambahAkun: () -> Unit,
) {
    val token = LocalTokenMuse.current
    KartuPermukaan(jarakDalam = PaddingValues(20.dp)) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(token.kartuSekunder),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = token.aksenTint,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Belum ada kartu akun Muse",
            style = MaterialTheme.typography.headlineSmall,
            color = token.teksUtama,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tambahkan akun pertama untuk membuat ruang WebView terisolasi dengan proxy dan cookie masing-masing.",
            style = MaterialTheme.typography.bodyMedium,
            color = token.teksSekunder,
        )
        Spacer(modifier = Modifier.height(16.dp))
        TombolUtamaMuse(
            teks = "Tambah Akun Pertama",
            ikon = Icons.Rounded.Add,
            saatKlik = saatTambahAkun,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun buatMonogramPendek(alias: String, urutan: Int): String {
    val kata = alias.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        kata.isEmpty() -> "M$urutan"
        kata.size >= 2 && kata[1].all { it.isDigit() } ->
            "${kata[0].first().uppercaseChar()}${kata[1]}"
        kata.size >= 2 ->
            "${kata[0].first().uppercaseChar()}${kata[1].first().uppercaseChar()}"
        else -> kata[0].take(2).uppercase()
    }
}

private fun formatTipeVmPendek(tipe: String): String = when {
    tipe.equals("hatch_cvm", ignoreCase = true) -> "CVM"
    tipe.equals("hatch_vm", ignoreCase = true) -> "Standard VM"
    else -> tipe
}
