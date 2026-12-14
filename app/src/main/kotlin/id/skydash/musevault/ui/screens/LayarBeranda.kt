package id.skydash.musevault.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.ui.viewmodel.BerandaUiState
import id.skydash.musevault.ui.viewmodel.BerandaViewModel
import id.skydash.musevault.ui.viewmodel.FilterBeranda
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
            .padding(top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        HeaderBerandaModern(
            state = state,
            saatSegarkan = saatMuatUlang,
            saatTambahAkun = saatTambahAkun,
        )

        BarisFilterKapsul(
            totalSemua = state.semuaAkun.size,
            totalAktif = state.jumlahAktif,
            totalBaru = state.jumlahBaru,
            filterAktif = state.filterAktif,
            saatPilihFilter = {
                indeksTerpilih = 0
                saatPilihFilter(it)
            },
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
                                color = token.aksenUtama,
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
                TumpukanKartuMuse(
                    daftarAkun = daftarTampil,
                    indeksAktif = indeksAman,
                    petaSesi = state.sesiAktif,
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
private fun HeaderBerandaModern(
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
                text = "Muse Vault",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                ),
                color = token.teksUtama,
            )
            Spacer(modifier = Modifier.height(2.dp))
            val infoKoneksi = when {
                state.sedangMenyegarkan -> "Mengukur koneksi muse.ai..."
                state.telemetri.terhubungKeMuse && state.telemetri.latensiMuseMs != null ->
                    "Online - ${state.telemetri.latensiMuseMs} ms"
                state.telemetri.terakhirDicekJam != "--:--:--" -> "Offline - muse.ai tidak terjangkau"
                else -> "Siap"
            }
            Text(
                text = infoKoneksi,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.telemetri.terhubungKeMuse) token.teksSekunder else token.amberTeks,
            )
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
                warnaIkon = token.aksenUtama,
                saatKlik = saatTambahAkun,
            )
        }
    }
}

@Composable
private fun BarisFilterKapsul(
    totalSemua: Int,
    totalAktif: Int,
    totalBaru: Int,
    filterAktif: FilterBeranda,
    saatPilihFilter: (FilterBeranda) -> Unit,
) {
    val token = LocalTokenMuse.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val daftarChip = listOf(
            Triple(FilterBeranda.SEMUA, "Semua ($totalSemua)", filterAktif == FilterBeranda.SEMUA),
            Triple(FilterBeranda.AKTIF, "Aktif ($totalAktif)", filterAktif == FilterBeranda.AKTIF),
            Triple(FilterBeranda.BARU, "Baru ($totalBaru)", filterAktif == FilterBeranda.BARU),
        )
        daftarChip.forEach { (filter, teks, terpilih) ->
            val latar = if (terpilih) token.teksUtama else token.kartuUtama
            val warnaTeks = if (terpilih) token.latarUtama else token.teksSekunder
            Surface(
                onClick = { saatPilihFilter(filter) },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp),
                shape = RoundedCornerShape(999.dp),
                color = latar,
                border = if (terpilih) null else BorderStroke(1.dp, token.batasHalus),
                tonalElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                    Text(
                        text = teks,
                        style = MaterialTheme.typography.labelLarge,
                        color = warnaTeks,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TumpukanKartuMuse(
    daftarAkun: List<AkunMuse>,
    indeksAktif: Int,
    petaSesi: Map<String, StatusSesiAktif>,
    saatUbahIndeks: (Int) -> Unit,
    saatBukaAkun: (String) -> Unit,
    saatTidurkan: (String, String) -> Unit,
    saatUbahAkun: (String) -> Unit,
    saatHapusAkun: (AkunMuse) -> Unit,
) {
    val token = LocalTokenMuse.current
    val akunFokus = daftarAkun[indeksAktif]
    val latarKartu2 = daftarAkun.getOrNull((indeksAktif + 1) % daftarAkun.size)
    val latarKartu3 = daftarAkun.getOrNull((indeksAktif + 2) % daftarAkun.size)
    var geseranX by remember { mutableFloatStateOf(0f) }
    val geserAnimasi by animateFloatAsState(
        targetValue = geseranX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "geserKartu",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(246.dp)
                .pointerInput(daftarAkun.size, indeksAktif) {
                    if (daftarAkun.size > 1) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount ->
                                geseranX = (geseranX + dragAmount).coerceIn(-120f, 120f)
                            },
                            onDragEnd = {
                                if (abs(geseranX) > 45f) {
                                    val berikutnya = if (geseranX < 0) {
                                        (indeksAktif + 1) % daftarAkun.size
                                    } else {
                                        (indeksAktif - 1 + daftarAkun.size) % daftarAkun.size
                                    }
                                    saatUbahIndeks(berikutnya)
                                }
                                geseranX = 0f
                            },
                            onDragCancel = { geseranX = 0f },
                        )
                    }
                },
        ) {
            if (daftarAkun.size >= 3 && latarKartu3 != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(198.dp)
                        .align(Alignment.TopCenter)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(latarKartu3.warnaPenanda.kodeHex)),
                )
            }
            if (daftarAkun.size >= 2 && latarKartu2 != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .offset(y = 14.dp)
                        .height(206.dp)
                        .align(Alignment.TopCenter)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(latarKartu2.warnaPenanda.kodeHex)),
                )
            }

            KartuDekFokus(
                akun = akunFokus,
                statusSesi = petaSesi[akunFokus.id],
                indeksUrutan = indeksAktif + 1,
                saatBuka = { saatBukaAkun(akunFokus.id) },
                saatTidurkan = { saatTidurkan(akunFokus.id, akunFokus.alias) },
                saatUbah = { saatUbahAkun(akunFokus.id) },
                saatMintaHapus = { saatHapusAkun(akunFokus) },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .zIndex(3f)
                    .graphicsLayer { translationX = geserAnimasi * 0.45f },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val maksTitik = daftarAkun.size.coerceAtMost(6)
                for (i in 0 until maksTitik) {
                    val aktif = (indeksAktif % maksTitik) == i
                    Box(
                        modifier = Modifier
                            .width(if (aktif) 24.dp else 7.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (aktif) token.aksenUtama else token.batasHalus),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${indeksAktif + 1} / ${daftarAkun.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = token.teksSekunder,
                )
                TombolNavigasiDek(
                    ikon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    deskripsi = "Kartu sebelumnya",
                    aktif = daftarAkun.size > 1,
                    saatKlik = {
                        saatUbahIndeks((indeksAktif - 1 + daftarAkun.size) % daftarAkun.size)
                    },
                )
                TombolNavigasiDek(
                    ikon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    deskripsi = "Kartu berikutnya",
                    aktif = daftarAkun.size > 1,
                    saatKlik = {
                        saatUbahIndeks((indeksAktif + 1) % daftarAkun.size)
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
    indeksUrutan: Int,
    saatBuka: () -> Unit,
    saatTidurkan: () -> Unit,
    saatUbah: () -> Unit,
    saatMintaHapus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kodeMonogram = remember(akun.alias, indeksUrutan) { buatMonogramPendek(akun.alias, indeksUrutan) }
    val bentuk = RoundedCornerShape(24.dp)
    var menuTerbuka by remember { mutableStateOf(false) }

    val gradien = Brush.linearGradient(
        colors = listOf(
            Color(akun.warnaPenanda.kodeHex),
            Color(akun.warnaPenanda.kodeGradienAkhir),
        ),
    )

    Box(
        modifier = modifier
            .height(216.dp)
            .shadow(
                elevation = 14.dp,
                shape = bentuk,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.25f),
            )
            .clip(bentuk)
            .background(brush = gradien)
            .clickable(onClick = saatBuka),
    ) {
        Text(
            text = kodeMonogram,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 66.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp,
            ),
            color = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 22.dp, bottom = 24.dp),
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
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.88f))
                        .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = kodeMonogram,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(akun.warnaPenanda.kodeHex),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = akun.alias,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = akun.email.ifBlank { akun.urlAwal.removePrefix("https://") },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.84f),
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
                    .background(Color.Black.copy(alpha = 0.16f))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (statusSesi != null) {
                            "Aktif di Slot ${statusSesi.indeksSlot + 1} - ${akun.modePeramban.label}"
                        } else {
                            "Siaga - ${akun.modePeramban.label}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (akun.catatan.isNotBlank()) {
                            "${akun.proxy.ringkasan()} - ${akun.catatan}"
                        } else {
                            "${akun.proxy.ringkasan()} - ${akun.jumlahDibuka}x dibuka"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    onClick = saatBuka,
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.NorthEast,
                            contentDescription = "Buka Muse untuk ${akun.alias}",
                            tint = Color(0xFF0F172A),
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
        border = BorderStroke(1.dp, token.batasHalus),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = ikon,
                contentDescription = deskripsi,
                tint = if (aktif) token.teksUtama else token.teksSekunder.copy(alpha = 0.4f),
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
                text = "Geser kartu atau ketuk",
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
                val aktifDiRam = petaSesi.containsKey(akun.id)
                val monogram = remember(akun.alias, indeks) { buatMonogramPendek(akun.alias, indeks + 1) }

                Surface(
                    onClick = { saatPilihKartu(indeks) },
                    modifier = Modifier.width(126.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = token.kartuUtama,
                    border = BorderStroke(
                        width = if (terpilih) 1.5.dp else 1.dp,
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
                            Box(modifier = Modifier.size(38.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(akun.warnaPenanda.kodeHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = monogram,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(akun.warnaPenanda.kodeHex),
                                    )
                                }
                                if (aktifDiRam) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(token.kartuUtama)
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                            .background(token.hijauTeks),
                                    )
                                }
                            }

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
                                text = if (aktifDiRam) "Aktif di RAM" else "${akun.jumlahDibuka}x dibuka",
                                style = MaterialTheme.typography.labelMedium,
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
                tint = token.aksenUtama,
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
