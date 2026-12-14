package id.skydash.musevault.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.BuildConfig
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.StatusUnduhanApk
import id.skydash.musevault.sesi.PemasangApkAndroid
import id.skydash.musevault.ui.viewmodel.PembaruanViewModel
import id.skydash.musevault.ui.viewmodel.PengaturanViewModel
import kotlinx.coroutines.launch

@Composable
fun LayarPengaturan(
    viewModel: PengaturanViewModel,
    pembaruanViewModel: PembaruanViewModel,
    saatKembali: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statePembaruan by pembaruanViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val konteks = LocalContext.current
    val scope = rememberCoroutineScope()
    val token = LocalTokenMuse.current

    var dialogPinTerbuka by remember { mutableStateOf(false) }
    var dialogEksporTerbuka by remember { mutableStateOf(false) }
    var dialogImporTerbuka by remember { mutableStateOf(false) }
    var byteCadanganImpor by remember { mutableStateOf<ByteArray?>(null) }
    var byteCadanganEkspor by remember { mutableStateOf<ByteArray?>(null) }

    val peluncurBuatDokumen = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val data = byteCadanganEkspor
        if (uri != null && data != null) {
            scope.launch {
                runCatching {
                    konteks.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Cadangan terenkripsi berhasil disimpan.")
                }.onFailure {
                    snackbarHostState.showSnackbar("Gagal menulis file cadangan.")
                }
                byteCadanganEkspor = null
            }
        }
    }

    val peluncurBukaDokumen = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                konteks.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.onSuccess { bytes ->
                if (bytes != null) {
                    byteCadanganImpor = bytes
                    dialogImporTerbuka = true
                }
            }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("Gagal membaca file cadangan.") }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.efek.collect { pesan ->
            snackbarHostState.showSnackbar(pesan)
        }
    }

    Scaffold(
        containerColor = token.latarUtama,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { paddingDalam ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = paddingDalam.calculateBottomPadding()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = saatKembali, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke beranda",
                        tint = token.teksUtama,
                    )
                }
                Text(
                    text = "Pengaturan",
                    style = MaterialTheme.typography.headlineSmall,
                    color = token.teksUtama,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                    Text(
                        text = "Tampilan Tema",
                        style = MaterialTheme.typography.titleMedium,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModeTema.entries.forEach { mode ->
                            PilihanSegmen(
                                label = mode.label,
                                dipilih = state.pengaturan.modeTema == mode,
                                saatKlik = { viewModel.ubahTema(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                    Text(
                        text = "Keamanan Brankas",
                        style = MaterialTheme.typography.titleMedium,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (state.pengaturan.pinAktif) {
                            "PIN privasi aktif. Daftar akun dikunci setiap aplikasi dibuka dari awal."
                        } else {
                            "PIN privasi nonaktif. Daftar akun langsung terbuka saat aplikasi dibuka."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TombolUtamaMuse(
                            teks = if (state.pengaturan.pinAktif) "Ubah PIN" else "Aktifkan PIN",
                            ikon = Icons.Rounded.Lock,
                            saatKlik = { dialogPinTerbuka = true },
                            modifier = Modifier.weight(1f),
                        )
                        if (state.pengaturan.pinAktif) {
                            TombolSekunderMuse(
                                teks = "Matikan",
                                ikon = Icons.Rounded.LockOpen,
                                bahaya = true,
                                saatKlik = viewModel::nonaktifkanPin,
                            )
                        }
                    }
                }

                KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                    Text(
                        text = "Cadangan Terenkripsi",
                        style = MaterialTheme.typography.titleMedium,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ekspor atau pulihkan daftar akun dan konfigurasi proxy memakai kata sandi PBKDF2 + AES-256-GCM.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TombolUtamaMuse(
                            teks = "Ekspor",
                            ikon = Icons.Rounded.Upload,
                            saatKlik = { dialogEksporTerbuka = true },
                            modifier = Modifier.weight(1f),
                        )
                        TombolSekunderMuse(
                            teks = "Impor",
                            ikon = Icons.Rounded.Download,
                            saatKlik = { peluncurBukaDokumen.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                    Text(
                        text = "Memori & Proses Sesi",
                        style = MaterialTheme.typography.titleMedium,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${state.jumlahSesiAktif} dari 10 slot proses WebView sedang aktif di RAM.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                    if (state.daftarSesiAktif.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        state.daftarSesiAktif.forEach { sesi ->
                            Text(
                                text = "Slot ${sesi.indeksSlot + 1} (PID ${sesi.pid})",
                                style = MaterialTheme.typography.labelMedium,
                                color = token.teksSekunder,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TombolSekunderMuse(
                        teks = "Tidurkan Semua Sesi",
                        ikon = Icons.Rounded.Bedtime,
                        aktif = state.jumlahSesiAktif > 0,
                        saatKlik = viewModel::tidurkanSemuaSesi,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                    Text(
                        text = "Pembaruan Aplikasi (GitHub Releases)",
                        style = MaterialTheme.typography.titleMedium,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Versi terpasang: v${BuildConfig.VERSION_NAME} (${BuildConfig.GITHUB_PEMILIK}/${BuildConfig.GITHUB_REPO}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                    statePembaruan.pesanStatus?.let { pesan ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pesan,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (statePembaruan.infoPembaruan?.adaPembaruan == true) {
                                token.hijauTeks
                            } else {
                                token.teksSekunder
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    TombolUtamaMuse(
                        teks = if (statePembaruan.sedangMemeriksa) "Memeriksa..." else "Periksa Pembaruan",
                        ikon = Icons.Rounded.SystemUpdate,
                        aktif = !statePembaruan.sedangMemeriksa &&
                            statePembaruan.statusUnduhan !is StatusUnduhanApk.Mengunduh,
                        saatKlik = { pembaruanViewModel.periksaPembaruan(otomatis = false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val statusUnduh = statePembaruan.statusUnduhan
                    if (statusUnduh is StatusUnduhanApk.Selesai) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TombolSekunderMuse(
                            teks = "Pasang Pembaruan Terunduh",
                            saatKlik = {
                                if (PemasangApkAndroid.apakahIzinPasangAktif(konteks)) {
                                    PemasangApkAndroid.pasangDariBerkas(konteks, statusUnduh.pathBerkasApk)
                                } else {
                                    PemasangApkAndroid.bukaPengaturanIzinPasang(konteks)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                    Text(
                        text = "Tentang Muse Vault",
                        style = MaterialTheme.typography.titleMedium,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Versi ${BuildConfig.VERSION_NAME}. Setiap akun dijalankan di direktori data WebView terpisah pada proses Android tersendiri agar cookie dan storage tidak saling bertabrakan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (dialogPinTerbuka) {
        var pinBaru by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dialogPinTerbuka = false },
            containerColor = token.kartuUtama,
            title = { Text("Atur PIN Privasi (4-6 Digit)", color = token.teksUtama) },
            text = {
                OutlinedTextField(
                    value = pinBaru,
                    onValueChange = { pinBaru = it.filter { ch -> ch.isDigit() }.take(6) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Contoh: 1234", color = token.teksSekunder) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.aturPin(pinBaru)
                        dialogPinTerbuka = false
                    },
                ) {
                    Text("Simpan", color = token.aksenUtama)
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogPinTerbuka = false }) {
                    Text("Batal", color = token.teksUtama)
                }
            },
        )
    }

    if (dialogEksporTerbuka) {
        var sandi by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dialogEksporTerbuka = false },
            containerColor = token.kartuUtama,
            title = { Text("Kata Sandi Cadangan", color = token.teksUtama) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan kata sandi minimal 4 karakter untuk mengenkripsi file cadangan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                    OutlinedTextField(
                        value = sandi,
                        onValueChange = { sandi = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("Kata sandi cadangan", color = token.teksSekunder) },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pass = sandi
                        dialogEksporTerbuka = false
                        scope.launch {
                            when (val hasil = viewModel.buatDataCadangan(pass)) {
                                is Hasil.Sukses -> {
                                    byteCadanganEkspor = hasil.data
                                    peluncurBuatDokumen.launch("muse-vault-cadangan.musebak")
                                }
                                is Hasil.Gagal -> snackbarHostState.showSnackbar(hasil.kesalahan.pesan)
                            }
                        }
                    },
                ) {
                    Text("Lanjut Simpan", color = token.aksenUtama)
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogEksporTerbuka = false }) {
                    Text("Batal", color = token.teksUtama)
                }
            },
        )
    }

    if (dialogImporTerbuka) {
        var sandi by remember { mutableStateOf("") }
        var gabung by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = {
                dialogImporTerbuka = false
                byteCadanganImpor = null
            },
            containerColor = token.kartuUtama,
            title = { Text("Pulihkan Cadangan", color = token.teksUtama) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sandi,
                        onValueChange = { sandi = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("Masukkan kata sandi cadangan", color = token.teksSekunder) },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = gabung, onCheckedChange = { gabung = it })
                        Text(
                            text = "Gabungkan dengan akun yang sudah ada",
                            style = MaterialTheme.typography.bodyMedium,
                            color = token.teksUtama,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bytes = byteCadanganImpor
                        if (bytes != null) {
                            viewModel.pulihkanCadangan(bytes, sandi, gabung)
                        }
                        byteCadanganImpor = null
                        dialogImporTerbuka = false
                    },
                ) {
                    Text("Pulihkan", color = token.aksenUtama)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        byteCadanganImpor = null
                        dialogImporTerbuka = false
                    },
                ) {
                    Text("Batal", color = token.teksUtama)
                }
            },
        )
    }
}
