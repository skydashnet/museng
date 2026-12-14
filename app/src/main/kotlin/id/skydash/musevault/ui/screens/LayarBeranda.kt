package id.skydash.musevault.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.designsystem.AvatarInisialAkun
import id.skydash.musevault.designsystem.BilahKacaMengambang
import id.skydash.musevault.designsystem.ChipStatusMuse
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.ui.viewmodel.BerandaUiState
import id.skydash.musevault.ui.viewmodel.BerandaViewModel
import id.skydash.musevault.ui.viewmodel.FilterBeranda
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LayarBeranda(
    viewModel: BerandaViewModel,
    temaGelapAktif: Boolean,
    saatUbahTemaCepat: () -> Unit,
    saatTambahAkun: () -> Unit,
    saatUbahAkun: (String) -> Unit,
    saatBukaPengaturan: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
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
            snackbarHostState.showSnackbar(pesan)
        }
    }

    KontenBeranda(
        state = state,
        temaGelapAktif = temaGelapAktif,
        snackbarHostState = snackbarHostState,
        saatUbahTemaCepat = saatUbahTemaCepat,
        saatTambahAkun = saatTambahAkun,
        saatUbahAkun = saatUbahAkun,
        saatBukaPengaturan = saatBukaPengaturan,
        saatCari = viewModel::ubahKueriCari,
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
    temaGelapAktif: Boolean,
    snackbarHostState: SnackbarHostState,
    saatUbahTemaCepat: () -> Unit,
    saatTambahAkun: () -> Unit,
    saatUbahAkun: (String) -> Unit,
    saatBukaPengaturan: () -> Unit,
    saatCari: (String) -> Unit,
    saatPilihFilter: (FilterBeranda) -> Unit,
    saatBukaAkun: (String) -> Unit,
    saatTidurkanAkun: (String, String) -> Unit,
    saatHapusAkun: (String, String) -> Unit,
    saatMuatUlang: () -> Unit,
) {
    val token = LocalTokenMuse.current
    var targetHapus by remember { mutableStateOf<AkunMuse?>(null) }

    Scaffold(
        containerColor = token.latarUtama,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { paddingDalam ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = paddingDalam.calculateBottomPadding()),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 112.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header_utama") {
                    HeaderBeranda(
                        jumlahAkun = state.semuaAkun.size,
                        jumlahSesiHangat = state.sesiAktif.size,
                        temaGelapAktif = temaGelapAktif,
                        saatUbahTemaCepat = saatUbahTemaCepat,
                        saatBukaPengaturan = saatBukaPengaturan,
                    )
                }

                if (state.semuaAkun.isNotEmpty()) {
                    item(key = "bilah_cari") {
                        KolomPencarianBeranda(
                            kueri = state.kueriCari,
                            filterAktif = state.filterAktif,
                            saatCari = saatCari,
                            saatPilihFilter = saatPilihFilter,
                        )
                    }
                }

                when {
                    state.sedangMemuat -> {
                        item(key = "status_memuat") {
                            KartuStatusMemuat()
                        }
                    }

                    state.pesanKesalahan != null -> {
                        item(key = "status_gagal") {
                            KartuStatusGagal(
                                pesan = state.pesanKesalahan,
                                saatMuatUlang = saatMuatUlang,
                            )
                        }
                    }

                    state.semuaAkun.isEmpty() -> {
                        item(key = "status_kosong") {
                            KartuStatusKosong(saatTambahAkun = saatTambahAkun)
                        }
                    }

                    state.akunTersaring.isEmpty() -> {
                        item(key = "filter_kosong") {
                            KartuPermukaan {
                                Text(
                                    text = "Tidak ada akun yang cocok dengan filter atau pencarian saat ini.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = token.teksUtama,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                TombolSekunderMuse(
                                    teks = "Reset Pencarian",
                                    saatKlik = {
                                        saatCari("")
                                        saatPilihFilter(FilterBeranda.SEMUA)
                                    },
                                )
                            }
                        }
                    }

                    else -> {
                        items(
                            items = state.akunTersaring,
                            key = { it.id },
                        ) { akun ->
                            val statusSesi = state.sesiAktif[akun.id]
                            KartuAkunMuse(
                                akun = akun,
                                statusSesi = statusSesi,
                                saatBuka = { saatBukaAkun(akun.id) },
                                saatTidurkan = { saatTidurkanAkun(akun.id, akun.alias) },
                                saatUbah = { saatUbahAkun(akun.id) },
                                saatMintaHapus = { targetHapus = akun },
                            )
                        }
                    }
                }
            }

            BilahKacaMengambang(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                val sesiTerbaru = state.sesiAktif.values.maxByOrNull { it.dibukaPadaMillis }
                if (sesiTerbaru != null) {
                    val namaAkunAktif = state.semuaAkun.firstOrNull { it.id == sesiTerbaru.idAkun }?.alias ?: "Sesi Aktif"
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(token.hijauLatar)
                            .clickable { saatBukaAkun(sesiTerbaru.idAkun) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Lanjutkan sesi hangat",
                            tint = token.hijauTeks,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = namaAkunAktif,
                            style = MaterialTheme.typography.labelLarge,
                            color = token.hijauTeks,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(token.aksenUtama)
                        .clickable(onClick = saatTambahAkun)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = token.teksPadaAksen,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tambah Akun",
                        style = MaterialTheme.typography.labelLarge,
                        color = token.teksPadaAksen,
                    )
                }
            }
        }
    }

    targetHapus?.let { akun ->
        AlertDialog(
            onDismissRequest = { targetHapus = null },
            containerColor = token.kartuUtama,
            titleContentColor = token.teksUtama,
            textContentColor = token.teksSekunder,
            title = { Text("Hapus akun ${akun.alias}?") },
            text = {
                Text("Data akun ini akan dihapus dari brankas dan sesi yang sedang terbuka akan dihentikan.")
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
private fun HeaderBeranda(
    jumlahAkun: Int,
    jumlahSesiHangat: Int,
    temaGelapAktif: Boolean,
    saatUbahTemaCepat: () -> Unit,
    saatBukaPengaturan: () -> Unit,
) {
    val token = LocalTokenMuse.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Muse Vault",
                style = MaterialTheme.typography.displaySmall,
                color = token.teksUtama,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (jumlahAkun == 0) {
                    "Isolasi multi-sesi Muse AI"
                } else {
                    "$jumlahAkun akun tersimpan, $jumlahSesiHangat sesi hangat"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = token.teksSekunder,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = saatUbahTemaCepat,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(token.kartuUtama)
                    .border(1.dp, token.batasHalus, CircleShape),
            ) {
                Icon(
                    imageVector = if (temaGelapAktif) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (temaGelapAktif) "Ganti ke mode terang" else "Ganti ke mode gelap",
                    tint = token.teksUtama,
                )
            }
            IconButton(
                onClick = saatBukaPengaturan,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(token.kartuUtama)
                    .border(1.dp, token.batasHalus, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Buka pengaturan",
                    tint = token.teksUtama,
                )
            }
        }
    }
}

@Composable
private fun KolomPencarianBeranda(
    kueri: String,
    filterAktif: FilterBeranda,
    saatCari: (String) -> Unit,
    saatPilihFilter: (FilterBeranda) -> Unit,
) {
    val token = LocalTokenMuse.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = kueri,
            onValueChange = saatCari,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text("Cari alias, email, atau catatan...", color = token.teksSekunder)
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = token.teksSekunder)
            },
            trailingIcon = {
                if (kueri.isNotEmpty()) {
                    IconButton(onClick = { saatCari("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Bersihkan pencarian", tint = token.teksSekunder)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = token.kartuUtama,
                unfocusedContainerColor = token.kartuUtama,
                focusedBorderColor = token.aksenUtama,
                unfocusedBorderColor = token.batasHalus,
                focusedTextColor = token.teksUtama,
                unfocusedTextColor = token.teksUtama,
            ),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FilterBeranda.entries, key = { it.name }) { filter ->
                val terpilih = filter == filterAktif
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (terpilih) token.aksenUtama else token.kartuUtama)
                        .border(
                            width = 1.dp,
                            color = if (terpilih) token.aksenUtama else token.batasHalus,
                            shape = RoundedCornerShape(999.dp),
                        )
                        .clickable { saatPilihFilter(filter) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (terpilih) token.teksPadaAksen else token.teksUtama,
                    )
                }
            }
        }
    }
}

@Composable
private fun KartuAkunMuse(
    akun: AkunMuse,
    statusSesi: StatusSesiAktif?,
    saatBuka: () -> Unit,
    saatTidurkan: () -> Unit,
    saatUbah: () -> Unit,
    saatMintaHapus: () -> Unit,
) {
    val token = LocalTokenMuse.current
    var menuTerbuka by remember { mutableStateOf(false) }

    KartuPermukaan {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarInisialAkun(
                nama = akun.alias,
                warnaHex = akun.warnaPenanda.kodeHex,
                aktif = statusSesi != null,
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
                if (akun.email.isNotBlank()) {
                    Text(
                        text = akun.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuTerbuka = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opsi akun ${akun.alias}",
                        tint = token.teksSekunder,
                    )
                }
                DropdownMenu(
                    expanded = menuTerbuka,
                    onDismissRequest = { menuTerbuka = false },
                    containerColor = token.kartuUtama,
                ) {
                    DropdownMenuItem(
                        text = { Text("Ubah Profil & Proxy", color = token.teksUtama) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = token.teksUtama) },
                        onClick = {
                            menuTerbuka = false
                            saatUbah()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus Akun", color = token.merahTeks) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = token.merahTeks) },
                        onClick = {
                            menuTerbuka = false
                            saatMintaHapus()
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (statusSesi != null) {
                ChipStatusMuse(
                    label = "Aktif di Slot ${statusSesi.indeksSlot + 1}",
                    ikon = Icons.Rounded.Bolt,
                    warnaTeks = token.hijauTeks,
                    warnaLatar = token.hijauLatar,
                )
            } else {
                ChipStatusMuse(
                    label = "Siaga",
                    ikon = Icons.Rounded.PauseCircleOutline,
                    warnaTeks = token.teksSekunder,
                    warnaLatar = token.kartuSekunder,
                )
            }

            ChipStatusMuse(
                label = akun.proxy.ringkasan(),
                ikon = Icons.Rounded.Shield,
                warnaTeks = if (akun.proxy.aktif) token.aksenUtama else token.teksSekunder,
                warnaLatar = token.kartuSekunder,
            )
        }

        if (akun.catatan.isNotBlank() || akun.terakhirDibukaMillis > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (akun.catatan.isNotBlank()) {
                    Text(
                        text = akun.catatan,
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (akun.terakhirDibukaMillis > 0L) {
                    Text(
                        text = "Terakhir dibuka: ${formatWaktuRingkas(akun.terakhirDibukaMillis)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = token.teksSekunder,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TombolUtamaMuse(
                teks = if (statusSesi != null) "Lanjutkan Sesi" else "Buka Muse",
                ikon = Icons.AutoMirrored.Rounded.OpenInNew,
                saatKlik = saatBuka,
                modifier = Modifier.weight(1f),
            )
            if (statusSesi != null) {
                TombolSekunderMuse(
                    teks = "Tidurkan",
                    ikon = Icons.Rounded.Bedtime,
                    saatKlik = saatTidurkan,
                )
            }
        }
    }
}

@Composable
private fun KartuStatusMemuat() {
    val token = LocalTokenMuse.current
    KartuPermukaan {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = token.aksenUtama,
                strokeWidth = 2.5.dp,
            )
            Column {
                Text(
                    text = "Membuka brankas terenkripsi...",
                    style = MaterialTheme.typography.titleMedium,
                    color = token.teksUtama,
                )
                Text(
                    text = "Mendekripsi daftar akun dan memeriksa proses sesi aktif.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = token.teksSekunder,
                )
            }
        }
    }
}

@Composable
private fun KartuStatusGagal(
    pesan: String,
    saatMuatUlang: () -> Unit,
) {
    val token = LocalTokenMuse.current
    KartuPermukaan {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = token.merahTeks)
            Text(
                text = "Gagal memuat data akun",
                style = MaterialTheme.typography.titleMedium,
                color = token.merahTeks,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = pesan,
            style = MaterialTheme.typography.bodyMedium,
            color = token.teksSekunder,
        )
        Spacer(modifier = Modifier.height(14.dp))
        TombolUtamaMuse(
            teks = "Muat Ulang",
            saatKlik = saatMuatUlang,
        )
    }
}

@Composable
private fun KartuStatusKosong(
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
            text = "Belum ada akun Muse di brankas",
            style = MaterialTheme.typography.headlineSmall,
            color = token.teksUtama,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tambahkan akun untuk memberinya direktori WebView terisolasi sendiri, sehingga sesi login dan cookie tidak saling menimpa.",
            style = MaterialTheme.typography.bodyMedium,
            color = token.teksSekunder,
        )
        Spacer(modifier = Modifier.height(18.dp))
        TombolUtamaMuse(
            teks = "Tambah Akun Pertama",
            ikon = Icons.Rounded.Add,
            saatKlik = saatTambahAkun,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun formatWaktuRingkas(waktuMillis: Long): String {
    val pemformat = SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID"))
    return pemformat.format(Date(waktuMillis))
}
