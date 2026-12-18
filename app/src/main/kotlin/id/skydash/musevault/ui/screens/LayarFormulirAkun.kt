package id.skydash.musevault.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.core.WarnaPenandaAkun
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.ModePeramban
import id.skydash.musevault.ui.viewmodel.FormulirAkunUiState
import id.skydash.musevault.ui.viewmodel.FormulirAkunViewModel

@Composable
fun LayarFormulirAkun(
    viewModel: FormulirAkunViewModel,
    saatKembali: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.selesaiSimpan.collect {
            saatKembali()
        }
    }

    KontenFormulirAkun(
        state = state,
        saatKembali = saatKembali,
        saatUbahAlias = viewModel::ubahAlias,
        saatUbahEmail = viewModel::ubahEmail,
        saatPilihWarna = viewModel::pilihWarna,
        saatUbahCatatan = viewModel::ubahCatatan,
        saatUbahUrlAwal = viewModel::ubahUrlAwal,
        saatPilihModePeramban = viewModel::pilihModePeramban,
        saatPilihModeAutoApprove = viewModel::pilihModeAutoApprove,
        saatPilihPeranKantor = viewModel::pilihPeranKantor,
        saatUbahKeahlianKantor = viewModel::ubahKeahlianKantor,
        saatPilihJenisProxy = viewModel::pilihJenisProxy,
        saatUbahHostProxy = viewModel::ubahHostProxy,
        saatUbahPortProxy = viewModel::ubahPortProxy,
        saatUbahPenggunaProxy = viewModel::ubahPenggunaProxy,
        saatUbahSandiProxy = viewModel::ubahSandiProxy,
        saatTempelUrlProxy = viewModel::tempelUrlProxy,
        saatUjiProxy = viewModel::ujiKoneksiProxy,
        saatUbahCookieSesi = viewModel::ubahCookieSesi,
        saatTempelCookie = viewModel::tempelCookieDariClipboard,
        saatHapusCookie = viewModel::hapusCookieSesi,
        saatSimpan = viewModel::simpan,
    )
}

@Composable
private fun KontenFormulirAkun(
    state: FormulirAkunUiState,
    saatKembali: () -> Unit,
    saatUbahAlias: (String) -> Unit,
    saatUbahEmail: (String) -> Unit,
    saatPilihWarna: (WarnaPenandaAkun) -> Unit,
    saatUbahCatatan: (String) -> Unit,
    saatUbahUrlAwal: (String) -> Unit,
    saatPilihModePeramban: (ModePeramban) -> Unit,
    saatPilihModeAutoApprove: (ModeAutoApprove) -> Unit,
    saatPilihPeranKantor: (PeranKantor) -> Unit,
    saatUbahKeahlianKantor: (String) -> Unit,
    saatPilihJenisProxy: (JenisProxy) -> Unit,
    saatUbahHostProxy: (String) -> Unit,
    saatUbahPortProxy: (String) -> Unit,
    saatUbahPenggunaProxy: (String) -> Unit,
    saatUbahSandiProxy: (String) -> Unit,
    saatTempelUrlProxy: (String) -> Boolean,
    saatUjiProxy: () -> Unit,
    saatUbahCookieSesi: (String) -> Unit,
    saatTempelCookie: (String) -> Boolean,
    saatHapusCookie: () -> Unit,
    saatSimpan: () -> Unit,
) {
    val token = LocalTokenMuse.current

    Scaffold(
        containerColor = token.latarUtama,
    ) { paddingDalam ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = paddingDalam.calculateBottomPadding()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = saatKembali,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke beranda",
                        tint = token.teksUtama,
                    )
                }
                Text(
                    text = if (state.idAkun == null) "Tambah Akun Muse" else "Ubah Akun Muse",
                    style = MaterialTheme.typography.headlineSmall,
                    color = token.teksUtama,
                )
            }

            if (state.sedangMemuat) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = token.aksenUtama)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                        Text(
                            text = "Identitas Akun",
                            style = MaterialTheme.typography.titleMedium,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InputTeksMuse(
                            label = "Alias Akun (Wajib)",
                            nilai = state.alias,
                            placeholder = "Contoh: Riset Utama 01",
                            saatUbah = saatUbahAlias,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InputTeksMuse(
                            label = "Email Akun (Opsional)",
                            nilai = state.email,
                            placeholder = "nama@contoh.com",
                            jenisKeyboard = KeyboardType.Email,
                            saatUbah = saatUbahEmail,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InputTeksMuse(
                            label = "Catatan",
                            nilai = state.catatan,
                            placeholder = "Kuota, tujuan pakai, atau keterangan lain",
                            barisTunggal = false,
                            saatUbah = saatUbahCatatan,
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Warna Penanda",
                            style = MaterialTheme.typography.labelLarge,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            WarnaPenandaAkun.entries.forEach { warna ->
                                val dipilih = warna == state.warnaPenanda
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(warna.kodeHex))
                                        .border(
                                            width = if (dipilih) 3.dp else 0.dp,
                                            color = if (dipilih) token.teksUtama else Color.Transparent,
                                            shape = CircleShape,
                                        )
                                        .clickable { saatPilihWarna(warna) }
                                        .semantics { contentDescription = "Warna ${warna.namaLabel}" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (dipilih) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                        Text(
                            text = "Preferensi Peramban Terisolasi",
                            style = MaterialTheme.typography.titleMedium,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        InputTeksMuse(
                            label = "URL Awal",
                            nilai = state.urlAwal,
                            placeholder = "https://muse.ai",
                            jenisKeyboard = KeyboardType.Uri,
                            saatUbah = saatUbahUrlAwal,
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Mode User-Agent",
                            style = MaterialTheme.typography.labelLarge,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModePeramban.entries.forEach { mode ->
                                PilihanSegmen(
                                    label = mode.label,
                                    dipilih = state.modePeramban == mode,
                                    saatKlik = { saatPilihModePeramban(mode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Auto-Approve Persetujuan Tugas",
                            style = MaterialTheme.typography.labelLarge,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModeAutoApprove.entries.forEach { modeAa ->
                                PilihanSegmen(
                                    label = modeAa.label,
                                    dipilih = state.modeAutoApprove == modeAa,
                                    saatKlik = { saatPilihModeAutoApprove(modeAa) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when (state.modeAutoApprove) {
                                ModeAutoApprove.MATI -> "Persetujuan tugas dijalankan manual."
                                ModeAutoApprove.TERFILTER -> "Klik otomatis Allow/Approve/Selalu izinkan untuk tugas aman dan upload konten; pembayaran, sandi, dan hapus permanen tetap manual."
                                ModeAutoApprove.PENUH -> "Klik otomatis semua persetujuan tugas termasuk Allow, Setujui, dan Always allow / Selalu izinkan tanpa filter bahaya."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = token.teksSekunder,
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Peran di Kantor Multi-Akun",
                            style = MaterialTheme.typography.labelLarge,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val daftarPeran = PeranKantor.entries
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            daftarPeran.chunked(2).forEach { baris ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    baris.forEach { peran ->
                                        PilihanSegmen(
                                            label = peran.label.substringBefore(" /"),
                                            dipilih = state.peranKantor == peran,
                                            saatKlik = { saatPilihPeranKantor(peran) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (baris.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        InputTeksMuse(
                            label = "Keahlian Khusus (Opsional)",
                            nilai = state.keahlianKantor,
                            placeholder = state.peranKantor.arahanBawaan,
                            saatUbah = saatUbahKeahlianKantor,
                        )
                    }

                    KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                        val pengelolaClipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        Text(
                            text = "Proxy Jaringan Akun",
                            style = MaterialTheme.typography.titleMedium,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TombolSekunderMuse(
                            teks = "Tempel URL Proxy dari Clipboard",
                            saatKlik = {
                                val teks = pengelolaClipboard.getText()?.text.orEmpty()
                                saatTempelUrlProxy(teks)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            JenisProxy.entries.forEach { jenis ->
                                PilihanSegmen(
                                    label = jenis.label,
                                    dipilih = state.jenisProxy == jenis,
                                    saatKlik = { saatPilihJenisProxy(jenis) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (state.jenisProxy != JenisProxy.TANPA_PROXY) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                InputTeksMuse(
                                    label = "Host / IP",
                                    nilai = state.hostProxy,
                                    placeholder = "127.0.0.1",
                                    saatUbah = saatUbahHostProxy,
                                    modifier = Modifier.weight(2f),
                                )
                                InputTeksMuse(
                                    label = "Port",
                                    nilai = state.portProxy,
                                    placeholder = "10808",
                                    jenisKeyboard = KeyboardType.Number,
                                    saatUbah = saatUbahPortProxy,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            InputTeksMuse(
                                label = "Username Proxy (Opsional)",
                                nilai = state.penggunaProxy,
                                placeholder = "Kosongkan jika tanpa auth",
                                saatUbah = saatUbahPenggunaProxy,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            InputTeksMuse(
                                label = "Password Proxy (Opsional)",
                                nilai = state.sandiProxy,
                                placeholder = "Kosongkan jika tanpa auth",
                                sembunyiTeks = true,
                                saatUbah = saatUbahSandiProxy,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Proxy HTTP maupun SOCKS5 (termasuk username dan password) diteruskan lewat relay lokal terisolasi tanpa kebocoran DNS.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = token.teksSekunder,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TombolSekunderMuse(
                                teks = if (state.sedangMengujiProxy) "Menguji Koneksi..." else "Uji Koneksi Proxy",
                                ikon = Icons.Rounded.NetworkCheck,
                                aktif = !state.sedangMengujiProxy,
                                saatKlik = saatUjiProxy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            state.hasilUjiProxy?.let { pesan ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = pesan,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (state.ujiProxySukses == true) token.hijauTeks else token.merahTeks,
                                )
                            }
                        }
                    }

                    KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                        val konteks = androidx.compose.ui.platform.LocalContext.current
                        val pengelolaClipboardCookie = androidx.compose.ui.platform.LocalClipboardManager.current
                        val peluncurPilihCookie = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.OpenDocument(),
                        ) { uri ->
                            if (uri != null) {
                                val teks = runCatching {
                                    konteks.contentResolver.openInputStream(uri)?.use { stream ->
                                        val bytes = stream.readBytes()
                                        if (bytes.size <= 512 * 1024) {
                                            bytes.toString(Charsets.UTF_8)
                                        } else {
                                            ""
                                        }
                                    }.orEmpty()
                                }.getOrDefault("")
                                if (teks.isNotBlank()) {
                                    saatUbahCookieSesi(teks)
                                }
                            }
                        }
                        Text(
                            text = "Impor Cookie Sesi (Opsional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = token.teksUtama,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pilih file .json/.txt atau tempel cookie muse.ai dan meta.com dari browser yang sudah login (Cookie-Editor, Netscape cookies.txt, atau header Cookie).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = token.teksSekunder,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TombolSekunderMuse(
                                teks = "Pilih File",
                                ikon = Icons.Rounded.FolderOpen,
                                saatKlik = {
                                    peluncurPilihCookie.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TombolSekunderMuse(
                                teks = "Tempel",
                                ikon = Icons.Rounded.ContentPaste,
                                saatKlik = {
                                    val teks = pengelolaClipboardCookie.getText()?.text.orEmpty()
                                    saatTempelCookie(teks)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (state.cookieSesiMentah.isNotBlank()) {
                                TombolSekunderMuse(
                                    teks = "Hapus",
                                    ikon = Icons.Rounded.DeleteOutline,
                                    saatKlik = saatHapusCookie,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        InputTeksMuse(
                            label = "Data Cookie Mentah",
                            nilai = state.cookieSesiMentah,
                            placeholder = "[{\"domain\":\".muse.ai\",\"name\":\"...\",\"value\":\"...\"}]",
                            barisTunggal = false,
                            saatUbah = saatUbahCookieSesi,
                        )
                        state.ringkasanCookie?.let { ringkasan ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = ringkasan,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.cookieValid == true) token.hijauTeks else token.merahTeks,
                            )
                        }
                    }

                    state.pesanKesalahan?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = token.merahTeks,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    TombolUtamaMuse(
                        teks = if (state.sedangMenyimpan) "Menyimpan..." else "Simpan Akun ke Brankas",
                        ikon = Icons.Rounded.Save,
                        aktif = !state.sedangMenyimpan,
                        saatKlik = saatSimpan,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun InputTeksMuse(
    label: String,
    nilai: String,
    placeholder: String,
    saatUbah: (String) -> Unit,
    modifier: Modifier = Modifier,
    jenisKeyboard: KeyboardType = KeyboardType.Text,
    barisTunggal: Boolean = true,
    sembunyiTeks: Boolean = false,
) {
    val token = LocalTokenMuse.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = token.teksUtama,
        )
        OutlinedTextField(
            value = nilai,
            onValueChange = saatUbah,
            modifier = Modifier.fillMaxWidth(),
            singleLine = barisTunggal,
            maxLines = if (barisTunggal) 1 else 3,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text(placeholder, color = token.teksSekunder) },
            keyboardOptions = KeyboardOptions(keyboardType = jenisKeyboard),
            visualTransformation = if (sembunyiTeks) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = token.kartuSekunder,
                unfocusedContainerColor = token.kartuSekunder,
                focusedBorderColor = token.aksenUtama,
                unfocusedBorderColor = token.batasHalus,
                focusedTextColor = token.teksUtama,
                unfocusedTextColor = token.teksUtama,
            ),
        )
    }
}

@Composable
fun PilihanSegmen(
    label: String,
    dipilih: Boolean,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (dipilih) token.aksenUtama else token.kartuSekunder)
            .border(
                width = 1.dp,
                color = if (dipilih) token.aksenUtama else token.batasHalus,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = saatKlik)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (dipilih) token.teksPadaAksen else token.teksUtama,
        )
    }
}
