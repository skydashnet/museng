package id.skydash.musevault.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.core.PemformatKuotaToken
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.KontrolSegmenIos
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.designsystem.garisKecepatanManga
import id.skydash.musevault.designsystem.halftoneManga
import id.skydash.musevault.designsystem.ingatBentukGelembungBicara
import id.skydash.musevault.designsystem.ingatBentukJajarGenjang
import id.skydash.musevault.designsystem.ingatBentukKoma
import id.skydash.musevault.designsystem.ingatBentukSegiDelapan
import id.skydash.musevault.designsystem.panelManga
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
        saatUrutkanAkun = viewModel::urutkanAkun,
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
    saatUrutkanAkun: (List<String>) -> Unit,
    saatMuatUlang: () -> Unit,
) {
    val token = LocalTokenMuse.current
    var idAkunTerpilih by remember { mutableStateOf<String?>(null) }
    var targetHapus by remember { mutableStateOf<AkunMuse?>(null) }

    val daftarTampil = state.akunTersaring
    val indeksAman = if (daftarTampil.isEmpty()) {
        0
    } else {
        val idx = idAkunTerpilih?.let { id -> daftarTampil.indexOfFirst { it.id == id } } ?: -1
        if (idx >= 0) idx else 0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(token.latarUtama)
            .let { mod ->
                if (token.gelap) {
                    mod
                } else {
                    mod.halftoneManga(
                        warnaTitik = token.tintaPanel.copy(alpha = 0.055f),
                        jarakTitik = 11.dp,
                        radiusTitik = 1.1.dp,
                    )
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                idAkunTerpilih = null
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
                val kunciDek = remember(daftarTampil) { daftarTampil.joinToString(",") { it.id } }
                key(kunciDek) {
                    DekKartuGeserIos(
                        daftarAkun = daftarTampil,
                        indeksAktif = indeksAman,
                        petaSesi = state.sesiAktif,
                        petaResource = state.petaResource,
                        saatUbahIndeks = { idx -> idAkunTerpilih = daftarTampil.getOrNull(idx)?.id },
                        saatBukaAkun = saatBukaAkun,
                        saatTidurkan = saatTidurkanAkun,
                        saatUbahAkun = saatUbahAkun,
                        saatHapusAkun = { targetHapus = it },
                    )
                }

                SeksiSemuaKartu(
                    daftarAkun = daftarTampil,
                    indeksAktif = indeksAman,
                    petaSesi = state.sesiAktif,
                    petaResource = state.petaResource,
                    saatPilihKartu = { idx -> idAkunTerpilih = daftarTampil.getOrNull(idx)?.id },
                    saatBukaAkun = saatBukaAkun,
                    saatUrutkanAkun = saatUrutkanAkun,
                )
            }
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
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val bentukLabel = ingatBentukJajarGenjang(kemiringan = 6.dp)
                Box(
                    modifier = Modifier
                        .clip(bentukLabel)
                        .background(token.aksenUtama)
                        .border(1.2.dp, token.tintaPanel, bentukLabel)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "月刊 MANGA EDITION",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.7.sp,
                        ),
                        color = token.teksPadaAksen,
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "SkyMuse Management",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 23.sp,
                    letterSpacing = (-0.7).sp,
                ),
                color = token.teksUtama,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(5.dp))
            val online = state.telemetri.terhubungKeMuse && state.telemetri.latensiMuseMs != null
            val infoKoneksi = when {
                state.sedangMenyegarkan -> "SINKRONISASI..."
                online -> "ONLINE • ${state.telemetri.latensiMuseMs} MS"
                state.telemetri.terakhirDicekJam != "--:--:--" -> "OFFLINE • muse.ai"
                else -> "SIAGA!"
            }
            val bentukGelembung = ingatBentukGelembungBicara(potongSudut = 5.dp, tinggiEkor = 5.dp)
            Row(
                modifier = Modifier
                    .panelManga(
                        bentuk = bentukGelembung,
                        warnaLatar = token.kartuUtama,
                        warnaGaris = token.tintaPanel,
                        warnaBayangan = token.bayanganManga,
                        jarakBayangan = 2.dp,
                        tebalGaris = 1.4.dp,
                        arsirBayangan = false,
                    )
                    .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                Text(
                    text = infoKoneksi,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.4.sp,
                    ),
                    color = if (online || state.sedangMenyegarkan) token.teksUtama else token.amberTeks,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
    if (daftarAkun.isEmpty()) return
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val indeksAman = indeksAktif.coerceIn(0, daftarAkun.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = indeksAman,
        pageCount = { daftarAkun.size },
    )

    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage in daftarAkun.indices && pagerState.settledPage != indeksAman) {
            haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            saatUbahIndeks(pagerState.settledPage)
        }
    }

    LaunchedEffect(indeksAman, daftarAkun.size) {
        if (indeksAman != pagerState.currentPage && indeksAman in 0 until pagerState.pageCount) {
            pagerState.animateScrollToPage(
                page = indeksAman,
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
            key = { indeks -> daftarAkun.getOrNull(indeks)?.id ?: "kosong-$indeks" },
            beyondViewportPageCount = 1,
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
            val akun = daftarAkun.getOrNull(halaman) ?: return@HorizontalPager
            val res = petaResource[akun.id]

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints)
                        layout(p.width, p.height) {
                            val offset = if (
                                halaman in 0 until pagerState.pageCount &&
                                pagerState.currentPage in 0 until pagerState.pageCount
                            ) {
                                pagerState.getOffsetDistanceInPages(halaman)
                            } else {
                                0f
                            }
                            p.place(0, 0, zIndex = 10f - abs(offset))
                        }
                    }
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        val offset = if (
                            halaman in 0 until pagerState.pageCount &&
                            pagerState.currentPage in 0 until pagerState.pageCount
                        ) {
                            pagerState.getOffsetDistanceInPages(halaman)
                        } else {
                            0f
                        }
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
    val token = LocalTokenMuse.current
    val kodeMonogram = remember(akun.alias, indeksUrutan) { buatMonogramPendek(akun.alias, indeksUrutan) }
    val bentuk = ingatBentukKoma(potongKananAtas = 22.dp, potongKiriBawah = 18.dp, potongSudutLain = 2.dp)
    var menuTerbuka by remember { mutableStateOf(false) }

    val warnaUtamaKartu = Color(akun.warnaPenanda.kodeHex)
    val gradien = remember(warnaUtamaKartu) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF141419),
                warnaUtamaKartu.copy(alpha = 0.92f),
                Color(0xFF101015),
            ),
        )
    }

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
        val ringkasanEkstra = PemformatKuotaToken.ringkasanTokenEkstra(
            totalTokenEkstra = resourceMuse?.totalTokenEkstra.orEmpty(),
            sisaTokenEkstra = resourceMuse?.sisaTokenEkstra.orEmpty(),
            infoKuotaEkstra = resourceMuse?.infoKuotaEkstra.orEmpty(),
            persenKuotaEkstra = resourceMuse?.persenKuotaEkstra,
        )
        when {
            ringkasanEkstra != null && (ringkasanEkstra.totalTeks.isNotBlank() || ringkasanEkstra.sisaTeks.isNotBlank()) -> {
                val sisa = ringkasanEkstra.sisaTeks.ifBlank { "-" }
                val total = ringkasanEkstra.totalTeks.ifBlank { "-" }
                append("Tambahan: Sisa $sisa / Total $total")
                if (ringkasanEkstra.persenTerpakai != null) {
                    append(" (${ringkasanEkstra.persenTerpakai}% pakai)")
                }
            }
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
            .height(222.dp)
            .panelManga(
                bentuk = bentuk,
                warnaLatar = Color(0xFF121217),
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 5.dp,
                tebalGaris = 0.dp,
                klipKonten = true,
            )
            .background(brush = gradien)
            .garisKecepatanManga(
                warnaGaris = Color.White,
                jumlahGaris = 38,
                panjangMaksFraksi = 0.30f,
            )
            .halftoneManga(
                warnaTitik = Color.White.copy(alpha = 0.16f),
                jarakTitik = 8.dp,
                radiusTitik = 1.4.dp,
                pojokKananAtas = true,
            )
            .border(
                width = 2.2.dp,
                color = token.tintaPanel,
                shape = bentuk,
            )
            .clickable(onClick = saatBuka),
    ) {
        Text(
            text = "ドン!!",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
            ),
            color = Color.White.copy(alpha = 0.24f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 56.dp, end = 64.dp)
                .graphicsLayer { rotationZ = -9f },
        )

        val bentukHanko = ingatBentukKoma(potongKananAtas = 6.dp, potongKiriBawah = 6.dp, potongSudutLain = 1.dp)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 22.dp, bottom = 36.dp)
                .graphicsLayer { rotationZ = -7f }
                .clip(bentukHanko)
                .background(token.aksenUtama.copy(alpha = 0.88f))
                .border(1.8.dp, Color(0xFFFFFCF4), bentukHanko)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = kodeMonogram,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                ),
                color = Color(0xFFFFFCF4),
            )
        }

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

            val latarCaption = if (token.gelap) Color(0xFFF5EFE2) else Color(0xFF0B0B0E)
            val tintaCaption = if (token.gelap) Color(0xFF0B0B0E) else Color(0xFFF5EFE2)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(latarCaption),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(token.tintaPanel),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = infoBarisUtamaBawah.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFeatureSettings = "tnum",
                            ),
                            color = tintaCaption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = infoBarisKeduaBawah,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = tintaCaption.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    val bentukAksi = ingatBentukSegiDelapan(potong = 10.dp)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .panelManga(
                                bentuk = bentukAksi,
                                warnaLatar = token.aksenUtama,
                                warnaGaris = tintaCaption,
                                warnaBayangan = tintaCaption.copy(alpha = 0.45f),
                                jarakBayangan = 2.dp,
                                tebalGaris = 1.8.dp,
                                arsirBayangan = false,
                            )
                            .clickable(onClick = saatBuka),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NorthEast,
                            contentDescription = "Buka Muse untuk ${akun.alias}",
                            tint = Color.White,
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
    val bentukSegi = ingatBentukSegiDelapan(potong = 9.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .panelManga(
                bentuk = bentukSegi,
                warnaLatar = token.kartuUtama,
                warnaGaris = if (aktif) token.tintaPanel else token.batasHalus,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = if (aktif) 2.5.dp else 0.dp,
                tebalGaris = 1.6.dp,
            )
            .clickable(enabled = aktif, onClick = saatKlik),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ikon,
            contentDescription = deskripsi,
            tint = if (aktif) token.teksUtama else token.teksSekunder.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp),
        )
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
    saatUrutkanAkun: (List<String>) -> Unit,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val idKartuAktif = daftarAkun.getOrNull(indeksAktif)?.id

    var urutanLokal by remember { mutableStateOf(daftarAkun) }
    var idSedangDiseret by remember { mutableStateOf<String?>(null) }
    var posisiSeretKiriAtas by remember { mutableStateOf(Offset.Zero) }
    var pusatSeretLokal by remember { mutableStateOf(Offset.Zero) }
    var posisiLepasTertunda by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    var waktuSelesaiSeret by remember { mutableLongStateOf(0L) }

    val daftarBatasSlot = remember { mutableListOf<Rect>() }
    val petaTargetSlot = remember { mutableStateMapOf<String, Offset>() }
    val petaAnimasi = remember { mutableMapOf<String, Animatable<Offset, AnimationVector2D>>() }
    val petaSudahInisialisasi = remember { mutableMapOf<String, Boolean>() }

    val daftarTerbaru by rememberUpdatedState(daftarAkun)
    val saatUrutkanTerbaru by rememberUpdatedState(saatUrutkanAkun)

    LaunchedEffect(daftarAkun, idSedangDiseret) {
        if (idSedangDiseret == null) {
            urutanLokal = daftarAkun
        }
    }

    LaunchedEffect(urutanLokal) {
        val setAktif = urutanLokal.map { it.id }.toSet()
        petaTargetSlot.keys.retainAll(setAktif)
        petaAnimasi.keys.retainAll(setAktif)
        petaSudahInisialisasi.keys.retainAll(setAktif)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val bentukJudul = ingatBentukJajarGenjang(kemiringan = 7.dp)
            Box(
                modifier = Modifier
                    .clip(bentukJudul)
                    .background(token.tintaPanel)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "SEMUA KARTU • ${urutanLokal.size}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                    ),
                    color = token.kartuUtama,
                )
            }
            val bentukTag = ingatBentukJajarGenjang(kemiringan = 6.dp)
            Box(
                modifier = Modifier
                    .clip(bentukTag)
                    .background(token.kartuUtama)
                    .border(1.4.dp, token.tintaPanel, bentukTag)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (urutanLokal.size > 1) "TAHAN & GESER!" else "KETUK KARTU",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                    ),
                    color = token.aksenUtama,
                )
            }
        }

        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offsetLokal ->
                            if (urutanLokal.size <= 1) return@detectDragGesturesAfterLongPress
                            val indeksAwal = daftarBatasSlot.indexOfFirst { it.contains(offsetLokal) }
                            val akunAwal = urutanLokal.getOrNull(indeksAwal) ?: return@detectDragGesturesAfterLongPress
                            val rectAwal = daftarBatasSlot[indeksAwal]
                            haptik.performHapticFeedback(HapticFeedbackType.LongPress)
                            posisiLepasTertunda = null
                            idSedangDiseret = akunAwal.id
                            posisiSeretKiriAtas = rectAwal.topLeft
                            pusatSeretLokal = rectAwal.center
                        },
                        onDrag = { change, dragAmount ->
                            val idAktif = idSedangDiseret ?: return@detectDragGesturesAfterLongPress
                            change.consume()
                            posisiSeretKiriAtas += dragAmount
                            pusatSeretLokal += dragAmount

                            val indeksAsal = urutanLokal.indexOfFirst { it.id == idAktif }
                            if (indeksAsal < 0) return@detectDragGesturesAfterLongPress

                            val indeksTujuan = daftarBatasSlot.indexOfFirst { it.contains(pusatSeretLokal) }
                            if (indeksTujuan >= 0 && indeksTujuan != indeksAsal && indeksTujuan < urutanLokal.size) {
                                val salinan = urutanLokal.toMutableList()
                                val itemDipindah = salinan.removeAt(indeksAsal)
                                salinan.add(indeksTujuan, itemDipindah)
                                urutanLokal = salinan
                                haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val selesaiDariId = idSedangDiseret
                            if (selesaiDariId != null) {
                                posisiLepasTertunda = selesaiDariId to posisiSeretKiriAtas
                            }
                            idSedangDiseret = null
                            waktuSelesaiSeret = SystemClock.uptimeMillis()
                            if (selesaiDariId != null) {
                                val urutanBaru = urutanLokal.map { it.id }
                                if (urutanBaru != daftarTerbaru.map { it.id }) {
                                    saatUrutkanTerbaru(urutanBaru)
                                }
                            }
                        },
                        onDragCancel = {
                            val batalDariId = idSedangDiseret
                            if (batalDariId != null) {
                                posisiLepasTertunda = batalDariId to posisiSeretKiriAtas
                            }
                            idSedangDiseret = null
                            waktuSelesaiSeret = SystemClock.uptimeMillis()
                            urutanLokal = daftarTerbaru
                        },
                    )
                },
            content = {
                urutanLokal.forEach { akun ->
                    key(akun.id) {
                        val animPosisi = remember(akun.id) {
                            Animatable(Offset.Zero, Offset.VectorConverter).also {
                                petaAnimasi[akun.id] = it
                            }
                        }
                        val targetPosisi = petaTargetSlot[akun.id]

                        LaunchedEffect(targetPosisi, idSedangDiseret, posisiLepasTertunda) {
                            if (idSedangDiseret == akun.id) return@LaunchedEffect
                            val lepasTertunda = posisiLepasTertunda
                            if (lepasTertunda != null && lepasTertunda.first == akun.id) {
                                animPosisi.snapTo(lepasTertunda.second)
                                petaSudahInisialisasi[akun.id] = true
                                posisiLepasTertunda = null
                            }
                            val target = targetPosisi ?: return@LaunchedEffect
                            if (petaSudahInisialisasi[akun.id] != true) {
                                animPosisi.snapTo(target)
                                petaSudahInisialisasi[akun.id] = true
                            } else if (animPosisi.targetValue != target) {
                                animPosisi.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }

                        val terpilih = akun.id == idKartuAktif
                        val sedangDiseret = akun.id == idSedangDiseret
                        val sesi = petaSesi[akun.id]
                        val res = petaResource[akun.id]

                        Box(modifier = Modifier.layoutId(akun.id)) {
                            KartuAkunGrid(
                                akun = akun,
                                terpilih = terpilih,
                                sedangDiseret = sedangDiseret,
                                sesi = sesi,
                                resource = res,
                                saatPilih = {
                                    val baruSajaSeret =
                                        idSedangDiseret != null || (SystemClock.uptimeMillis() - waktuSelesaiSeret) < 220L
                                    if (!baruSajaSeret) {
                                        val idx = daftarAkun.indexOfFirst { it.id == akun.id }
                                        if (idx >= 0) saatPilihKartu(idx)
                                    }
                                },
                                saatBuka = {
                                    val baruSajaSeret =
                                        idSedangDiseret != null || (SystemClock.uptimeMillis() - waktuSelesaiSeret) < 220L
                                    if (!baruSajaSeret) {
                                        saatBukaAkun(akun.id)
                                    }
                                },
                            )
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            if (urutanLokal.isEmpty()) {
                daftarBatasSlot.clear()
                return@Layout layout(constraints.maxWidth, 0) {}
            }

            val jarakPx = 12.dp.roundToPx()
            val minTinggiPx = 226.dp.roundToPx()
            val lebarTotal = constraints.maxWidth
            val lebarKolom = ((lebarTotal - jarakPx) / 2).coerceAtLeast(1)
            val petaMeasurable = measurables.associateBy { it.layoutId }

            val tinggiIntrinsic = urutanLokal.map { akun ->
                val m = petaMeasurable[akun.id]
                if (m != null) maxOf(m.maxIntrinsicHeight(lebarKolom), minTinggiPx) else minTinggiPx
            }

            val penempatan = ArrayList<Triple<String, androidx.compose.ui.layout.Placeable, Offset>>(urutanLokal.size)
            daftarBatasSlot.clear()

            var yBaris = 0
            var idx = 0
            while (idx < urutanLokal.size) {
                val tinggiKiri = tinggiIntrinsic[idx]
                val tinggiKanan = tinggiIntrinsic.getOrNull(idx + 1) ?: 0
                val tinggiBaris = maxOf(tinggiKiri, tinggiKanan)

                for (kolom in 0 until 2) {
                    val indeksItem = idx + kolom
                    if (indeksItem >= urutanLokal.size) break
                    val akun = urutanLokal[indeksItem]
                    val measurable = petaMeasurable[akun.id] ?: continue
                    val xItem = kolom * (lebarKolom + jarakPx)
                    val placeable = measurable.measure(Constraints.fixed(lebarKolom, tinggiBaris))
                    val posSlot = Offset(xItem.toFloat(), yBaris.toFloat())
                    daftarBatasSlot.add(
                        Rect(
                            left = posSlot.x,
                            top = posSlot.y,
                            right = posSlot.x + lebarKolom,
                            bottom = posSlot.y + tinggiBaris,
                        ),
                    )
                    if (petaTargetSlot[akun.id] != posSlot) {
                        petaTargetSlot[akun.id] = posSlot
                    }
                    penempatan.add(Triple(akun.id, placeable, posSlot))
                }

                yBaris += tinggiBaris
                if (idx + 2 < urutanLokal.size) {
                    yBaris += jarakPx
                }
                idx += 2
            }

            layout(lebarTotal, yBaris.coerceAtLeast(0)) {
                penempatan.forEach { (id, placeable, slotPos) ->
                    val lepasTertunda = posisiLepasTertunda
                    val anim = petaAnimasi[id]
                    val pos = when {
                        id == idSedangDiseret -> posisiSeretKiriAtas
                        lepasTertunda != null && lepasTertunda.first == id -> lepasTertunda.second
                        petaSudahInisialisasi[id] == true && anim != null -> anim.value
                        else -> slotPos
                    }
                    val z = when {
                        id == idSedangDiseret -> 30f
                        lepasTertunda != null && lepasTertunda.first == id -> 25f
                        anim?.isRunning == true -> 10f
                        else -> 0f
                    }
                    placeable.placeRelativeWithLayer(
                        x = pos.x.roundToInt(),
                        y = pos.y.roundToInt(),
                        zIndex = z,
                    )
                }
            }
        }
    }
}

@Composable
private fun KartuAkunGrid(
    akun: AkunMuse,
    terpilih: Boolean,
    sedangDiseret: Boolean,
    sesi: StatusSesiAktif?,
    resource: InfoResourceMuse?,
    saatPilih: () -> Unit,
    saatBuka: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val aktifDiRam = sesi != null
    val warnaAkun = Color(akun.warnaPenanda.kodeHex)
    val skalaSeret by animateFloatAsState(
        targetValue = if (sedangDiseret) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "skalaSeretKartu",
    )

    val statusSubjudul = when {
        resource?.statusAuth == "invalid" -> "Perlu login ulang"
        aktifDiRam && sesi.ramPssMb > 0f -> "Aktif • ${sesi.ramPssMb.toInt()} MB"
        aktifDiRam -> "Aktif • Slot ${sesi.indeksSlot + 1}"
        resource?.tipeVm?.isNotBlank() == true || resource?.statusVm?.isNotBlank() == true -> {
            val labelVm = formatTipeVmPendek(resource.tipeVm).ifBlank { "VM" }
            val stVm = resource.statusVm.ifBlank { akun.modePeramban.label }
            "$labelVm • $stVm"
        }
        else -> "${akun.modePeramban.label} • ${akun.jumlahDibuka}x dibuka"
    }
    val warnaStatusSubjudul = when {
        resource?.statusAuth == "invalid" -> token.amberTeks
        aktifDiRam -> token.hijauTeks
        else -> token.teksSekunder
    }

    val persenKuota = resource?.persenKuotaMingguan?.coerceIn(0, 100)
    val labelPlan = resource?.labelPlan?.takeIf { it.isNotBlank() } ?: "Kuota Mingguan"
    val teksNilaiKuota = when {
        resource?.statusAuth == "invalid" -> "Logout"
        persenKuota != null -> "$persenKuota%"
        resource?.nilaiKuotaPlan?.isNotBlank() == true -> resource.nilaiKuotaPlan
        else -> "--"
    }
    val warnaNilaiKuota = when {
        resource?.statusAuth == "invalid" -> token.amberTeks
        persenKuota == null -> token.teksSekunder
        persenKuota <= 15 -> token.merahTeks
        persenKuota <= 30 -> token.amberTeks
        else -> token.hijauTeks
    }
    val warnaBarKuota = when {
        resource?.statusAuth == "invalid" -> token.amberTeks
        persenKuota == null -> token.batasHalus
        persenKuota <= 15 -> token.merahTeks
        persenKuota <= 30 -> token.amberTeks
        else -> token.hijauTeks
    }

    val persenEkstra = resource?.persenKuotaEkstra?.coerceIn(0, 100)
    val ringkasanEkstra = PemformatKuotaToken.ringkasanTokenEkstra(
        totalTokenEkstra = resource?.totalTokenEkstra.orEmpty(),
        sisaTokenEkstra = resource?.sisaTokenEkstra.orEmpty(),
        infoKuotaEkstra = resource?.infoKuotaEkstra.orEmpty(),
        persenKuotaEkstra = persenEkstra,
    )
    val totalTokenTeks = if (resource?.statusAuth == "invalid") "-" else ringkasanEkstra?.totalTeks?.ifBlank { "-" } ?: "-"
    val sisaTokenTeks = if (resource?.statusAuth == "invalid") "-" else ringkasanEkstra?.sisaTeks?.ifBlank { "-" } ?: "-"
    val infoResetPendek = when {
        resource?.statusAuth == "invalid" -> "Ketuk panah untuk login"
        resource?.infoResetMingguan?.isNotBlank() == true -> resource.infoResetMingguan
        else -> ""
    }

    val bentukKartu = ingatBentukKoma(potongKananAtas = 16.dp, potongKiriBawah = 14.dp, potongSudutLain = 2.dp)
    val garisKartu = if (sedangDiseret || terpilih) token.aksenUtama else token.tintaPanel
    val bayanganKartu = if (sedangDiseret || terpilih) token.aksenUtama else token.bayanganManga
    val bentukTracker = ingatBentukKoma(potongKananAtas = 9.dp, potongKiriBawah = 9.dp, potongSudutLain = 0.dp)
    val bentukTombolBuka = ingatBentukSegiDelapan(potong = 9.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = skalaSeret
                scaleY = skalaSeret
            }
            .panelManga(
                bentuk = bentukKartu,
                warnaLatar = token.kartuUtama,
                warnaGaris = garisKartu,
                warnaBayangan = bayanganKartu,
                jarakBayangan = if (sedangDiseret) 6.dp else 4.dp,
                tebalGaris = if (sedangDiseret || terpilih) 2.2.dp else 1.7.dp,
                klipKonten = true,
            )
            .garisKecepatanManga(
                warnaGaris = warnaAkun,
                jumlahGaris = 20,
                panjangMaksFraksi = 0.22f,
            )
            .halftoneManga(
                warnaTitik = token.tintaPanel.copy(alpha = if (token.gelap) 0.11f else 0.08f),
                jarakTitik = 7.5.dp,
                radiusTitik = 1.15.dp,
                pojokKananAtas = true,
            )
            .clickable(onClick = saatPilih),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarAkunMuse(
                        nama = akun.alias,
                        warnaHex = akun.warnaPenanda.kodeHex,
                        aktif = aktifDiRam,
                        pathAvatarLokal = resource?.pathAvatarLokal.orEmpty(),
                        ukuran = 48.dp,
                        warnaBingkai = if (terpilih) token.aksenUtama else token.tintaPanel,
                    )

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .panelManga(
                                bentuk = bentukTombolBuka,
                                warnaLatar = if (terpilih || sedangDiseret) token.aksenUtama else token.kartuSekunder,
                                warnaGaris = token.tintaPanel,
                                warnaBayangan = token.bayanganManga,
                                jarakBayangan = 2.dp,
                                tebalGaris = 1.6.dp,
                                arsirBayangan = false,
                            )
                            .clickable(onClick = saatBuka),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NorthEast,
                            contentDescription = "Buka ${akun.alias}",
                            tint = if (terpilih || sedangDiseret) Color.White else token.teksUtama,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = akun.alias,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        color = token.teksUtama,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusSubjudul,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = warnaStatusSubjudul,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .panelManga(
                        bentuk = bentukTracker,
                        warnaLatar = token.kartuSekunder,
                        warnaGaris = token.tintaPanel,
                        warnaBayangan = Color.Transparent,
                        jarakBayangan = 0.dp,
                        tebalGaris = 1.5.dp,
                        arsirBayangan = false,
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = labelPlan,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = token.teksSekunder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = teksNilaiKuota,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = warnaNilaiKuota,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(token.kartuUtama)
                        .border(1.dp, token.tintaPanel.copy(alpha = 0.7f), RoundedCornerShape(4.dp)),
                ) {
                    val fraksiBar = if (persenKuota != null && resource?.statusAuth != "invalid") {
                        persenKuota / 100f
                    } else {
                        0f
                    }
                    if (fraksiBar > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraksiBar)
                                .fillMaxHeight()
                                .background(warnaBarKuota),
                        )
                    }
                }

                if (infoResetPendek.isNotEmpty()) {
                    Text(
                        text = infoResetPendek,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (resource?.statusAuth == "invalid") token.amberTeks else token.teksSekunder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(token.tintaPanel.copy(alpha = 0.25f)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = resource?.labelEkstra?.takeIf { it.isNotBlank() } ?: "Token tambahan",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                        color = token.teksSekunder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (persenEkstra != null && resource?.statusAuth != "invalid") {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${100 - persenEkstra}% sisa",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = token.aksenTint,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(token.kartuUtama)
                        .border(0.9.dp, token.tintaPanel.copy(alpha = 0.6f), RoundedCornerShape(3.dp)),
                ) {
                    val fraksiSisaEkstra = if (persenEkstra != null && resource?.statusAuth != "invalid") {
                        (100 - persenEkstra) / 100f
                    } else {
                        0f
                    }
                    if (fraksiSisaEkstra > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraksiSisaEkstra)
                                .fillMaxHeight()
                                .background(token.aksenTint),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Total: $totalTokenTeks",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = token.teksSekunder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sisa: $sisaTokenTeks",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (sisaTokenTeks != "-") token.aksenTint else token.teksSekunder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
