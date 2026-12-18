package id.skydash.musevault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.skydash.musevault.core.KategoriSkill
import id.skydash.musevault.core.ModeKantor
import id.skydash.musevault.core.PemformatKuotaToken
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.designsystem.KartuPermukaan
import id.skydash.musevault.designsystem.KontrolSegmenIos
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolBulatHeader
import id.skydash.musevault.designsystem.TombolSekunderMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.designsystem.ingatBentukGelembungBicara
import id.skydash.musevault.designsystem.ingatBentukJajarGenjang
import id.skydash.musevault.designsystem.ingatBentukKoma
import id.skydash.musevault.designsystem.ingatBentukSegiDelapan
import id.skydash.musevault.designsystem.panelManga
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.MisiKantor
import id.skydash.musevault.domain.model.PesanKantor
import id.skydash.musevault.domain.model.SkillKantor
import id.skydash.musevault.domain.model.StatusMisiKantor
import id.skydash.musevault.domain.model.TipePesanKantor
import id.skydash.musevault.ui.viewmodel.KantorUiState
import id.skydash.musevault.ui.viewmodel.KantorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LayarKantor(
    viewModel: KantorViewModel,
    saatTambahAkun: () -> Unit,
    saatTampilkanPesan: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.efek.collect { pesan ->
            saatTampilkanPesan(pesan)
        }
    }

    KontenKantor(
        state = state,
        saatTambahAkun = saatTambahAkun,
        saatUbahBrief = viewModel::ubahBrief,
        saatPilihTemplate = viewModel::pilihTemplate,
        saatPilihMode = viewModel::pilihMode,
        saatUbahRonde = viewModel::ubahJumlahRonde,
        saatUbahMaksKonkuren = viewModel::ubahMaksKonkuren,
        saatPilihMandor = viewModel::pilihMandor,
        saatTogglePeserta = viewModel::togglePeserta,
        saatPutarPeran = viewModel::putarPeranAkun,
        saatToggleSkill = viewModel::toggleSkill,
        saatSimpanSkill = viewModel::simpanSkill,
        saatHapusSkill = viewModel::hapusSkill,
        saatPulihkanSkill = viewModel::pulihkanSkillBawaan,
        saatMulai = viewModel::mulaiMisi,
        saatHentikan = viewModel::hentikanMisi,
        saatUbahBalasan = viewModel::ubahBalasanRapat,
        saatPilihTargetBalasan = viewModel::aturBalasanHanyaMandor,
        saatKirimBalasan = viewModel::kirimBalasanRapat,
        saatPilihRiwayat = viewModel::pilihMisiRiwayat,
        saatHapusRiwayat = viewModel::hapusMisiRiwayat,
        saatTampilkanPesan = saatTampilkanPesan,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KontenKantor(
    state: KantorUiState,
    saatTambahAkun: () -> Unit,
    saatUbahBrief: (String) -> Unit,
    saatPilihTemplate: (String) -> Unit,
    saatPilihMode: (ModeKantor) -> Unit,
    saatUbahRonde: (Int) -> Unit,
    saatUbahMaksKonkuren: (Int) -> Unit,
    saatPilihMandor: (String) -> Unit,
    saatTogglePeserta: (String) -> Unit,
    saatPutarPeran: (AkunMuse) -> Unit,
    saatToggleSkill: (SkillKantor) -> Unit,
    saatSimpanSkill: (String?, String, KategoriSkill, String, String, PeranKantor?, Boolean, () -> Unit) -> Unit,
    saatHapusSkill: (String) -> Unit,
    saatPulihkanSkill: () -> Unit,
    saatMulai: () -> Unit,
    saatHentikan: () -> Unit,
    saatUbahBalasan: (String) -> Unit,
    saatPilihTargetBalasan: (Boolean) -> Unit,
    saatKirimBalasan: () -> Unit,
    saatPilihRiwayat: (MisiKantor) -> Unit,
    saatHapusRiwayat: (String) -> Unit,
    saatTampilkanPesan: (String) -> Unit,
) {
    val token = LocalTokenMuse.current
    val clipboard = LocalClipboardManager.current
    val sedangJalan = state.misiAktif?.status == StatusMisiKantor.BERJALAN
    var bukaPerpustakaanSkill by remember { mutableStateOf(false) }
    var skillDiedit by remember { mutableStateOf<SkillKantor?>(null) }
    var buatSkillBaru by remember { mutableStateOf(false) }
    val jumlahSkillAktif = state.daftarSkill.count { it.aktif }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(token.latarUtama)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeaderKantorManga(
            misiAktif = state.misiAktif,
            saatTambahAkun = saatTambahAkun,
        )

        SeksiSimulasiKantorManga(
            daftarAkun = state.daftarAkun,
            petaResource = state.petaResource,
            misiAktif = state.misiAktif,
            idPesertaTerpilih = state.idPesertaTerpilih,
            idMandorTerpilih = state.idMandor,
        )

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
                val daftarMode = ModeKantor.entries
                KontrolSegmenIos(
                    daftarLabel = daftarMode.map { it.labelSingkat },
                    indeksTerpilih = daftarMode.indexOf(state.mode).coerceAtLeast(0),
                    saatPilih = { idx ->
                        if (!sedangJalan) saatPilihMode(daftarMode[idx])
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.mode == ModeKantor.DISKUSI_BERGILIR) {
                        "Semua akun terpilih berdiskusi bergilir antar ronde, lalu Mandor menyimpulkan keputusan final."
                    } else {
                        "Mandor memecah brief menjadi tugas per akun, tim mengeksekusi paralel sesuai slot RAM, lalu Mandor menggabung hasil."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = token.teksSekunder,
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChipTemplateBrief(
                        label = "Rapat Konten",
                        aktif = !sedangJalan,
                        saatKlik = {
                            saatPilihTemplate(
                                "Rancang ide konten pendek hari ini yang punya hook 3 detik pertama kuat, alur cerita padat, dan CTA jelas.",
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ChipTemplateBrief(
                        label = "Audit Rencana",
                        aktif = !sedangJalan,
                        saatKlik = {
                            saatPilihTemplate(
                                "Evaluasi rencana produksi minggu ini: cari celah bottleneck, bagi prioritas eksekusi, dan tetapkan target harian.",
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ChipTemplateBrief(
                        label = "Eksekusi VM",
                        aktif = !sedangJalan,
                        saatKlik = {
                            saatPilihTemplate(
                                "Susun langkah teknis dan jalankan tugas masing-masing di VM, lalu laporkan output yang sudah siap pakai.",
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                val bentukInput = ingatBentukKoma(potongKananAtas = 10.dp, potongKiriBawah = 10.dp, potongSudutLain = 0.dp)
                OutlinedTextField(
                    value = state.brief,
                    onValueChange = { if (!sedangJalan) saatUbahBrief(it) },
                    enabled = !sedangJalan,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    shape = bentukInput,
                    placeholder = {
                        Text(
                            text = "Tulis brief atau topik rapat untuk tim akun Muse...",
                            color = token.teksSekunder,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = token.kartuSekunder,
                        unfocusedContainerColor = token.kartuSekunder,
                        disabledContainerColor = token.kartuSekunder,
                        focusedBorderColor = token.aksenUtama,
                        unfocusedBorderColor = token.tintaPanel,
                        focusedTextColor = token.teksUtama,
                        unfocusedTextColor = token.teksUtama,
                    ),
                )

                Spacer(modifier = Modifier.height(14.dp))
                SeksiStripSkillsWajib(
                    daftarSkill = state.daftarSkill,
                    terkunci = sedangJalan,
                    saatToggleSkill = saatToggleSkill,
                    saatBukaLibrary = { bukaPerpustakaanSkill = true },
                )

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TIM & PERAN (${state.idPesertaTerpilih.size}/${state.daftarAkun.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                        color = token.teksUtama,
                    )
                    Text(
                        text = "Ketuk peran untuk ganti",
                        style = MaterialTheme.typography.labelMedium,
                        color = token.teksSekunder,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (state.daftarAkun.isEmpty()) {
                    Text(
                        text = "Belum ada akun di brankas. Tambahkan akun Muse terlebih dahulu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.merahTeks,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.daftarAkun.forEach { akun ->
                            val ikut = state.idPesertaTerpilih.contains(akun.id)
                            val mandor = state.idMandor == akun.id
                            val peran = state.petaPeranOverride[akun.id] ?: akun.peranKantor
                            BarisAnggotaKantor(
                                akun = akun,
                                resource = state.petaResource[akun.id],
                                ikut = ikut,
                                adalahMandor = mandor,
                                peranAktif = peran,
                                terkunci = sedangJalan,
                                saatToggleIkut = { saatTogglePeserta(akun.id) },
                                saatPilihMandor = { saatPilihMandor(akun.id) },
                                saatPutarPeran = { saatPutarPeran(akun) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.mode == ModeKantor.DISKUSI_BERGILIR) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Putaran Rapat",
                                style = MaterialTheme.typography.labelMedium,
                                color = token.teksSekunder,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf(1, 2, 3, 0).forEach { r ->
                                    PilihanAngkaKecil(
                                        teks = if (r == 0) "∞" else "${r}x",
                                        terpilih = state.jumlahRonde == r,
                                        aktif = !sedangJalan,
                                        saatKlik = { saatUbahRonde(r) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Slot Paralel (RAM)",
                            style = MaterialTheme.typography.labelMedium,
                            color = token.teksSekunder,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2).forEach { slot ->
                                PilihanAngkaKecil(
                                    teks = "$slot Slot",
                                    terpilih = state.maksKonkuren == slot,
                                    aktif = !sedangJalan,
                                    saatKlik = { saatUbahMaksKonkuren(slot) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                if (sedangJalan) {
                    TombolSekunderMuse(
                        teks = "HENTIKAN KERJA TIM",
                        ikon = Icons.Rounded.Stop,
                        bahaya = true,
                        saatKlik = saatHentikan,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    TombolUtamaMuse(
                        teks = if (state.mode == ModeKantor.DISKUSI_BERGILIR) "MULAI RAPAT TIM" else "JALANKAN DELEGASI",
                        ikon = Icons.Rounded.PlayArrow,
                        aktif = state.daftarAkun.isNotEmpty() && state.brief.isNotBlank() && jumlahSkillAktif > 0,
                        saatKlik = saatMulai,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        state.misiAktif?.let { misi ->
            SeksiPapanDiskusi(
                misi = misi,
                petaAkun = state.daftarAkun.associateBy { it.id },
                petaResource = state.petaResource,
                balasanTeks = state.balasanRapat,
                hanyaMandor = state.balasanHanyaMandor,
                saatUbahBalasan = saatUbahBalasan,
                saatPilihTargetBalasan = saatPilihTargetBalasan,
                saatKirimBalasan = saatKirimBalasan,
                saatSalinTeks = { teks ->
                    clipboard.setText(AnnotatedString(teks))
                    saatTampilkanPesan("Teks hasil disalin ke clipboard.")
                },
            )
        }

        if (state.riwayatMisi.isNotEmpty()) {
            SeksiRiwayatMisi(
                daftarMisi = state.riwayatMisi,
                idMisiAktif = state.misiAktif?.id,
                sedangJalan = sedangJalan,
                saatPilih = saatPilihRiwayat,
                saatHapus = saatHapusRiwayat,
            )
        }
    }

    if (bukaPerpustakaanSkill) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { bukaPerpustakaanSkill = false },
            sheetState = sheetState,
            containerColor = token.latarUtama,
            contentColor = token.teksUtama,
        ) {
            KontenPerpustakaanSkill(
                daftarSkill = state.daftarSkill,
                terkunci = sedangJalan,
                saatToggleSkill = saatToggleSkill,
                saatTambahBaru = {
                    skillDiedit = null
                    buatSkillBaru = true
                },
                saatEditSkill = { skill ->
                    skillDiedit = skill
                    buatSkillBaru = true
                },
                saatHapusSkill = { saatHapusSkill(it) },
                saatPulihkanBawaan = saatPulihkanSkill,
                saatTutup = { bukaPerpustakaanSkill = false },
            )
        }
    }

    if (buatSkillBaru) {
        DialogEditorSkill(
            skillAwal = skillDiedit,
            saatTutup = {
                buatSkillBaru = false
                skillDiedit = null
            },
            saatSimpan = { nama, kategori, ringkasan, instruksi, targetPeran, aktif ->
                saatSimpanSkill(
                    skillDiedit?.id,
                    nama,
                    kategori,
                    ringkasan,
                    instruksi,
                    targetPeran,
                    aktif,
                ) {
                    buatSkillBaru = false
                    skillDiedit = null
                }
            },
        )
    }
}

@Composable
private fun HeaderKantorManga(
    misiAktif: MisiKantor?,
    saatTambahAkun: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentukTag = ingatBentukJajarGenjang(kemiringan = 7.dp)
    val bentukBalon = ingatBentukGelembungBicara(potongSudut = 5.dp, tinggiEkor = 5.dp)

    val statusTeks = when (misiAktif?.status) {
        StatusMisiKantor.BERJALAN -> "TIM SEDANG BEKERJA"
        StatusMisiKantor.SELESAI -> "KEPUTUSAN SIAP"
        StatusMisiKantor.DIBATALKAN -> "SESI DIHENTIKAN"
        StatusMisiKantor.GAGAL -> "PERLU PERIKSA"
        else -> "RUANG RAPAT SIAP"
    }
    val warnaTitik = when (misiAktif?.status) {
        StatusMisiKantor.BERJALAN -> token.amberTeks
        StatusMisiKantor.SELESAI -> token.hijauTeks
        StatusMisiKantor.GAGAL, StatusMisiKantor.DIBATALKAN -> token.merahTeks
        else -> token.hijauTeks
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .clip(bentukTag)
                    .background(token.aksenUtama)
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "オフィス MULTI-AGENT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                    ),
                    color = token.teksPadaAksen,
                )
            }
            Text(
                text = "Kantor Muse",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp,
                    letterSpacing = (-0.5).sp,
                ),
                color = token.teksUtama,
            )
            Box(
                modifier = Modifier
                    .clip(bentukBalon)
                    .background(token.kartuUtama)
                    .border(1.4.dp, token.tintaPanel, bentukBalon)
                    .padding(start = 10.dp, end = 12.dp, top = 3.dp, bottom = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(warnaTitik),
                    )
                    Text(
                        text = statusTeks,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = token.teksUtama,
                    )
                }
            }
        }

        TombolBulatHeader(
            ikon = Icons.Rounded.Add,
            deskripsi = "Tambah akun baru",
            warnaIkon = token.aksenTint,
            saatKlik = saatTambahAkun,
        )
    }
}

@Composable
private fun BarisAnggotaKantor(
    akun: AkunMuse,
    resource: InfoResourceMuse?,
    ikut: Boolean,
    adalahMandor: Boolean,
    peranAktif: PeranKantor,
    terkunci: Boolean,
    saatToggleIkut: () -> Unit,
    saatPilihMandor: () -> Unit,
    saatPutarPeran: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukKoma(potongKananAtas = 9.dp, potongKiriBawah = 9.dp, potongSudutLain = 0.dp)
    val bentukPeran = ingatBentukJajarGenjang(kemiringan = 5.dp)
    val kuotaEkstra = resource?.let {
        PemformatKuotaToken.ringkasanTokenEkstra(
            it.totalTokenEkstra,
            it.sisaTokenEkstra,
            it.infoKuotaEkstra,
            it.persenKuotaEkstra,
        )
    }
    val subStatus = when {
        resource?.statusAuth == "invalid" -> "Perlu login ulang"
        kuotaEkstra != null && kuotaEkstra.sisaTeks.isNotBlank() -> "Ekstra sisa ${kuotaEkstra.sisaTeks}"
        resource?.persenKuotaMingguan != null -> "Plan sisa ${resource.persenKuotaMingguan}%"
        else -> akun.modeAutoApprove.label
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .panelManga(
                bentuk = bentuk,
                warnaLatar = if (ikut) token.kartuSekunder else token.kartuUtama,
                warnaGaris = if (adalahMandor) token.aksenUtama else if (ikut) token.tintaPanel else token.batasHalus,
                warnaBayangan = Color.Transparent,
                jarakBayangan = 0.dp,
                tebalGaris = if (adalahMandor || ikut) 1.6.dp else 1.dp,
                arsirBayangan = false,
            )
            .clickable(enabled = !terkunci, onClick = saatToggleIkut)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (ikut) token.aksenUtama else Color.Transparent)
                .border(1.5.dp, if (ikut) token.aksenUtama else token.teksSekunder, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (ikut) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Ikut",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        AvatarAkunMuse(
            nama = akun.alias,
            warnaHex = akun.warnaPenanda.kodeHex,
            aktif = false,
            pathAvatarLokal = resource?.pathAvatarLokal.orEmpty(),
            ukuran = 36.dp,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = akun.alias,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = token.teksUtama,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subStatus,
                style = MaterialTheme.typography.labelSmall,
                color = if (resource?.statusAuth == "invalid") token.amberTeks else token.teksSekunder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .clip(bentukPeran)
                .background(if (adalahMandor) token.aksenUtama else token.tintaPanel)
                .clickable(enabled = !terkunci, onClick = saatPutarPeran)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = "${peranAktif.labelJepang} ${peranAktif.label.substringBefore(" /").uppercase()}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = if (adalahMandor) token.teksPadaAksen else token.kartuUtama,
                maxLines = 1,
            )
        }

        val bentukBintang = ingatBentukSegiDelapan(potong = 6.dp)
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(bentukBintang)
                .background(if (adalahMandor) token.aksenUtama else token.kartuUtama)
                .border(1.2.dp, if (adalahMandor) token.tintaPanel else token.batasHalus, bentukBintang)
                .clickable(enabled = !terkunci, onClick = saatPilihMandor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Jadikan Mandor",
                tint = if (adalahMandor) Color.White else token.teksSekunder,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun ChipTemplateBrief(
    label: String,
    aktif: Boolean,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukJajarGenjang(kemiringan = 5.dp)
    Box(
        modifier = modifier
            .clip(bentuk)
            .background(token.kartuSekunder)
            .border(1.2.dp, token.tintaPanel, bentuk)
            .clickable(enabled = aktif, onClick = saatKlik)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = token.teksUtama,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PilihanAngkaKecil(
    teks: String,
    terpilih: Boolean,
    aktif: Boolean,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukKoma(potongKananAtas = 7.dp, potongKiriBawah = 7.dp, potongSudutLain = 0.dp)
    Box(
        modifier = modifier
            .clip(bentuk)
            .background(if (terpilih) token.tintaPanel else token.kartuSekunder)
            .border(1.4.dp, token.tintaPanel, bentuk)
            .clickable(enabled = aktif, onClick = saatKlik)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = teks,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = if (terpilih) token.kartuUtama else token.teksUtama,
            maxLines = 1,
        )
    }
}

@Composable
private fun SeksiPapanDiskusi(
    misi: MisiKantor,
    petaAkun: Map<String, AkunMuse>,
    petaResource: Map<String, InfoResourceMuse>,
    balasanTeks: String,
    hanyaMandor: Boolean,
    saatUbahBalasan: (String) -> Unit,
    saatPilihTargetBalasan: (Boolean) -> Unit,
    saatKirimBalasan: () -> Unit,
    saatSalinTeks: (String) -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentukPita = ingatBentukJajarGenjang(kemiringan = 7.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(bentukPita)
                    .background(token.tintaPanel)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "PAPAN MISI • ${misi.daftarPesan.size} PESAN",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = token.kartuUtama,
                )
            }
            Text(
                text = misi.status.label.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                color = when (misi.status) {
                    StatusMisiKantor.SELESAI -> token.hijauTeks
                    StatusMisiKantor.BERJALAN -> token.amberTeks
                    StatusMisiKantor.GAGAL, StatusMisiKantor.DIBATALKAN -> token.merahTeks
                    else -> token.teksSekunder
                },
            )
        }

        if (misi.langkahSekarang.isNotBlank()) {
            val bentukBar = ingatBentukKoma(potongKananAtas = 8.dp, potongKiriBawah = 8.dp, potongSudutLain = 0.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .panelManga(
                        bentuk = bentukBar,
                        warnaLatar = token.kartuSekunder,
                        warnaGaris = token.tintaPanel,
                        warnaBayangan = Color.Transparent,
                        jarakBayangan = 0.dp,
                        tebalGaris = 1.4.dp,
                        arsirBayangan = false,
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (misi.status == StatusMisiKantor.BERJALAN) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = token.aksenUtama,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = token.aksenTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = misi.langkahSekarang,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = token.teksUtama,
                )
            }
        }

        if (misi.daftarNamaSkill.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WAJIB SKILL:",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = token.aksenTint,
                )
                misi.daftarNamaSkill.forEach { namaSkill ->
                    val bentukPill = ingatBentukJajarGenjang(kemiringan = 5.dp)
                    Box(
                        modifier = Modifier
                            .clip(bentukPill)
                            .background(token.kartuSekunder)
                            .border(1.dp, token.tintaPanel, bentukPill)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = namaSkill,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = token.teksUtama,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        val formatJamPesan = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
        misi.daftarPesan.forEachIndexed { indeks, pesan ->
            val sebelumnya = misi.daftarPesan.getOrNull(indeks - 1)
            val labelPembatas = when {
                pesan.tipe == TipePesanKantor.HASIL_FINAL && sebelumnya?.tipe != TipePesanKantor.HASIL_FINAL ->
                    "KEPUTUSAN FINAL"
                pesan.tipe == TipePesanKantor.RENCANA_MANDOR ->
                    "PEMBAGIAN TUGAS"
                pesan.tipe == TipePesanKantor.HASIL_WORKER && sebelumnya?.tipe != TipePesanKantor.HASIL_WORKER ->
                    "LAPORAN HASIL WORKER"
                pesan.tipe == TipePesanKantor.DISKUSI &&
                    (sebelumnya == null || sebelumnya.ronde != pesan.ronde || sebelumnya.tipe != TipePesanKantor.DISKUSI) ->
                    if (misi.mode == ModeKantor.DELEGASI_PARALEL) "KOORDINASI LINTAS-PERAN" else "RONDE DISKUSI ${pesan.ronde}"
                else -> null
            }
            if (labelPembatas != null) {
                PembatasBabakRapat(label = labelPembatas)
            }

            KartuPesanKantor(
                pesan = pesan,
                adalahLanjutanBoss = indeks > 0 && pesan.pengirimId == "boss",
                akun = petaAkun[pesan.pengirimId],
                resource = petaResource[pesan.pengirimId],
                adalahMandor = pesan.pengirimId == misi.idMandor,
                jamTeks = if (pesan.waktuMillis > 0L) formatJamPesan.format(Date(pesan.waktuMillis)) else "",
                saatSalin = { saatSalinTeks(pesan.isi) },
            )
        }

        KartuBalasChatRapat(
            sedangBerjalan = misi.status == StatusMisiKantor.BERJALAN,
            teks = balasanTeks,
            hanyaMandor = hanyaMandor,
            saatUbahTeks = saatUbahBalasan,
            saatPilihTarget = saatPilihTargetBalasan,
            saatKirim = saatKirimBalasan,
        )
    }
}

@Composable
private fun KartuBalasChatRapat(
    sedangBerjalan: Boolean,
    teks: String,
    hanyaMandor: Boolean,
    saatUbahTeks: (String) -> Unit,
    saatPilihTarget: (Boolean) -> Unit,
    saatKirim: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentukInput = ingatBentukKoma(potongKananAtas = 10.dp, potongKiriBawah = 10.dp, potongSudutLain = 0.dp)
    KartuPermukaan(jarakDalam = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (sedangBerjalan) "Sisipkan Chat ke Rapat" else "Lanjut Chat di Rapat Ini",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                color = token.teksUtama,
            )
            if (!sedangBerjalan) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PilihanAngkaKecil(
                        teks = "Semua Tim",
                        terpilih = !hanyaMandor,
                        aktif = true,
                        saatKlik = { saatPilihTarget(false) },
                    )
                    PilihanAngkaKecil(
                        teks = "Mandor Saja",
                        terpilih = hanyaMandor,
                        aktif = true,
                        saatKlik = { saatPilihTarget(true) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = teks,
            onValueChange = saatUbahTeks,
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            shape = bentukInput,
            placeholder = {
                Text(
                    text = if (sedangBerjalan) {
                        "Ketik arahan tambahan agar dibaca pembicara berikutnya..."
                    } else {
                        "Tanya lanjutan, koreksi, atau minta detail tambahan tanpa mulai rapat baru..."
                    },
                    color = token.teksSekunder,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = token.kartuSekunder,
                unfocusedContainerColor = token.kartuSekunder,
                focusedBorderColor = token.aksenUtama,
                unfocusedBorderColor = token.tintaPanel,
                focusedTextColor = token.teksUtama,
                unfocusedTextColor = token.teksUtama,
            ),
        )
        Spacer(modifier = Modifier.height(10.dp))
        TombolUtamaMuse(
            teks = if (sedangBerjalan) "Kirim Sisipan ke Rapat" else "Kirim Chat Lanjutan",
            ikon = Icons.AutoMirrored.Rounded.Send,
            aktif = teks.isNotBlank(),
            saatKlik = saatKirim,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PembatasBabakRapat(label: String) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukJajarGenjang(kemiringan = 6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.weight(1f).height(1.dp).background(token.batasHalus))
        Box(
            modifier = Modifier
                .clip(bentuk)
                .background(token.kartuSekunder)
                .border(1.dp, token.tintaPanel, bentuk)
                .padding(horizontal = 10.dp, vertical = 2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                ),
                color = token.teksUtama,
            )
        }
        Box(modifier = Modifier.weight(1f).height(1.dp).background(token.batasHalus))
    }
}

@Composable
private fun KartuPesanKantor(
    pesan: PesanKantor,
    adalahLanjutanBoss: Boolean,
    akun: AkunMuse?,
    resource: InfoResourceMuse?,
    adalahMandor: Boolean,
    jamTeks: String,
    saatSalin: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukKoma(potongKananAtas = 14.dp, potongKiriBawah = 12.dp, potongSudutLain = 2.dp)
    val bentukBadge = ingatBentukJajarGenjang(kemiringan = 5.dp)
    val adalahBoss = pesan.pengirimId == "boss" || pesan.tipe == TipePesanKantor.BRIEF_BOSS
    val adalahFinal = pesan.tipe == TipePesanKantor.HASIL_FINAL
    val finalOrError = adalahFinal || pesan.gagal

    val warnaIdentitas = when {
        pesan.gagal -> token.merahTeks
        adalahBoss -> token.aksenUtama
        adalahFinal -> token.aksenUtama
        akun != null -> Color(akun.warnaPenanda.kodeHex)
        else -> token.tintaPanel
    }
    val warnaLatarKartu = when {
        pesan.gagal -> lerp(token.kartuUtama, token.merahTeks, 0.10f)
        adalahBoss -> token.tintaPanel
        adalahFinal -> token.kartuUtama
        adalahMandor -> token.kartuUtama
        else -> lerp(token.kartuUtama, warnaIdentitas, 0.09f)
    }
    val warnaGaris = when {
        pesan.gagal -> token.merahTeks
        adalahFinal -> token.aksenUtama
        adalahBoss -> token.tintaPanel
        adalahMandor -> token.aksenUtama
        else -> warnaIdentitas
    }
    val teksUtamaKartu = if (adalahBoss) token.kartuUtama else token.teksUtama
    val teksSekunderKartu = if (adalahBoss) token.kartuUtama.copy(alpha = 0.78f) else token.teksSekunder

    val paddingGeser = when {
        adalahBoss -> PaddingValues(start = 26.dp)
        adalahFinal || adalahMandor -> PaddingValues(end = 14.dp)
        else -> PaddingValues(start = 14.dp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(paddingGeser),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .panelManga(
                    bentuk = bentuk,
                    warnaLatar = warnaLatarKartu,
                    warnaGaris = warnaGaris,
                    warnaBayangan = if (adalahFinal) token.aksenUtama else token.bayanganManga,
                    jarakBayangan = if (finalOrError) 4.dp else 3.dp,
                    tebalGaris = if (finalOrError) 2.dp else 1.6.dp,
                    arsirBayangan = false,
                )
                .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(warnaIdentitas),
                    )
                    AvatarAkunMuse(
                        nama = pesan.pengirimAlias,
                        warnaHex = akun?.warnaPenanda?.kodeHex ?: 0xFFDC2626L,
                        aktif = false,
                        pathAvatarLokal = resource?.pathAvatarLokal.orEmpty(),
                        ukuran = 30.dp,
                        warnaBingkai = if (adalahBoss) token.kartuUtama else warnaIdentitas,
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = pesan.pengirimAlias,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                                color = teksUtamaKartu,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (jamTeks.isNotBlank()) {
                                Text(
                                    text = jamTeks,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = teksSekunderKartu,
                                )
                            }
                        }
                        Text(
                            text = if (adalahBoss) "Pemberi Misi • Komando" else pesan.peran.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = teksSekunderKartu,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(bentukBadge)
                            .background(
                                when {
                                    pesan.gagal -> token.merahTeks
                                    adalahFinal || adalahBoss -> token.aksenUtama
                                    else -> warnaIdentitas
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        val labelTipe = when {
                            adalahLanjutanBoss -> "LANJUTAN BOSS"
                            pesan.ronde > 0 && pesan.tipe == TipePesanKantor.DISKUSI ->
                                "R${pesan.ronde} • ${pesan.tipe.label.uppercase()}"
                            else -> pesan.tipe.label.uppercase()
                        }
                        Text(
                            text = labelTipe,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                            ),
                            color = Color.White,
                        )
                    }

                    IconButton(
                        onClick = saatSalin,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Salin pesan",
                            tint = teksSekunderKartu,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            Text(
                text = pesan.isi,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = if (pesan.gagal) token.merahTeks else teksUtamaKartu,
            )
        }
    }
}

@Composable
private fun SeksiRiwayatMisi(
    daftarMisi: List<MisiKantor>,
    idMisiAktif: String?,
    sedangJalan: Boolean,
    saatPilih: (MisiKantor) -> Unit,
    saatHapus: (String) -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukKoma(potongKananAtas = 10.dp, potongKiriBawah = 10.dp, potongSudutLain = 0.dp)
    val formatJam = SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID"))

    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        KartuPermukaan(jarakDalam = PaddingValues(16.dp)) {
            Text(
                text = "Riwayat Misi Kantor (${daftarMisi.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                color = token.teksUtama,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                daftarMisi.take(8).forEach { misi ->
                    val aktif = misi.id == idMisiAktif
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .panelManga(
                                bentuk = bentuk,
                                warnaLatar = if (aktif) token.kartuSekunder else token.kartuUtama,
                                warnaGaris = if (aktif) token.aksenUtama else token.batasHalus,
                                warnaBayangan = Color.Transparent,
                                jarakBayangan = 0.dp,
                                tebalGaris = if (aktif) 1.6.dp else 1.dp,
                                arsirBayangan = false,
                            )
                            .clickable(enabled = !sedangJalan) { saatPilih(misi) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = misi.judul,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = token.teksUtama,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${misi.mode.labelSingkat} • ${misi.status.label} • ${formatJam.format(Date(misi.dibuatPadaMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = token.teksSekunder,
                            )
                        }
                        if (!(sedangJalan && aktif)) {
                            IconButton(
                                onClick = { saatHapus(misi.id) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus riwayat misi",
                                    tint = token.teksSekunder,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeksiStripSkillsWajib(
    daftarSkill: List<SkillKantor>,
    terkunci: Boolean,
    saatToggleSkill: (SkillKantor) -> Unit,
    saatBukaLibrary: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val jumlahAktif = daftarSkill.count { it.aktif }
    val bentukTag = ingatBentukJajarGenjang(kemiringan = 6.dp)
    val bentukChip = ingatBentukKoma(potongKananAtas = 8.dp, potongKiriBawah = 8.dp, potongSudutLain = 0.dp)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SKILLS WAJIB ($jumlahAktif/${daftarSkill.size} AKTIF)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                color = token.teksUtama,
            )
            Row(
                modifier = Modifier
                    .clip(bentukTag)
                    .background(token.tintaPanel)
                    .clickable { saatBukaLibrary() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = "Buka Skills Library",
                    tint = token.kartuUtama,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Skills Library",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = token.kartuUtama,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            daftarSkill.forEach { skill ->
                val bg = if (skill.aktif) token.aksenUtama else token.kartuSekunder
                val fg = if (skill.aktif) token.teksPadaAksen else token.teksUtama
                val garis = if (skill.aktif) token.tintaPanel else token.batasHalus
                Row(
                    modifier = Modifier
                        .panelManga(
                            bentuk = bentukChip,
                            warnaLatar = bg,
                            warnaGaris = garis,
                            warnaBayangan = Color.Transparent,
                            jarakBayangan = 0.dp,
                            tebalGaris = 1.4.dp,
                            arsirBayangan = false,
                        )
                        .clickable(enabled = !terkunci) { saatToggleSkill(skill) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (skill.aktif) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = "${skill.kategori.labelJepang} ${skill.nama}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }

        Text(
            text = "Aturan wajib: setiap eksekusi tim memakai Skill aktif, dan antar-Muse otomatis berkoordinasi sesuai peran.",
            style = MaterialTheme.typography.labelSmall,
            color = token.teksSekunder,
        )
    }
}

@Composable
private fun KontenPerpustakaanSkill(
    daftarSkill: List<SkillKantor>,
    terkunci: Boolean,
    saatToggleSkill: (SkillKantor) -> Unit,
    saatTambahBaru: () -> Unit,
    saatEditSkill: (SkillKantor) -> Unit,
    saatHapusSkill: (String) -> Unit,
    saatPulihkanBawaan: () -> Unit,
    saatTutup: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentukTag = ingatBentukJajarGenjang(kemiringan = 7.dp)
    val bentukPanel = ingatBentukKoma(potongKananAtas = 12.dp, potongKiriBawah = 12.dp, potongSudutLain = 2.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .clip(bentukTag)
                        .background(token.aksenUtama)
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "ライブラリ WAJIB",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        color = token.teksPadaAksen,
                    )
                }
                Text(
                    text = "Skills Library Kantor",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                    color = token.teksUtama,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!terkunci) {
                    IconButton(onClick = saatPulihkanBawaan) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Pulihkan skill bawaan",
                            tint = token.teksUtama,
                        )
                    }
                }
                IconButton(onClick = saatTutup) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup Skills Library",
                        tint = token.teksUtama,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .panelManga(
                    bentuk = bentukPanel,
                    warnaLatar = token.kartuSekunder,
                    warnaGaris = token.tintaPanel,
                    warnaBayangan = Color.Transparent,
                    jarakBayangan = 0.dp,
                    tebalGaris = 1.4.dp,
                    arsirBayangan = false,
                )
                .padding(12.dp),
        ) {
            Text(
                text = "ATURAN WAJIB EKSEKUSI: Minimal 1 Skill harus aktif. Setiap misi Rapat maupun Delegasi akan memaksa Mandor dan pekerja mematuhi SOP Skill yang aktif.",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = token.teksUtama,
            )
        }

        if (!terkunci) {
            TombolUtamaMuse(
                teks = "TAMBAH SKILL CUSTOM",
                ikon = Icons.Rounded.Add,
                saatKlik = saatTambahBaru,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        daftarSkill.forEach { skill ->
            val garis = if (skill.aktif) token.aksenUtama else token.batasHalus
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .panelManga(
                        bentuk = bentukPanel,
                        warnaLatar = token.kartuUtama,
                        warnaGaris = garis,
                        warnaBayangan = token.bayanganManga,
                        jarakBayangan = 3.dp,
                        tebalGaris = if (skill.aktif) 2.dp else 1.3.dp,
                        arsirBayangan = false,
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = skill.nama,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                            color = token.teksUtama,
                        )
                        val targetPeranLabel = skill.targetPeran?.label ?: "Semua Peran"
                        Text(
                            text = "${skill.kategori.labelJepang} ${skill.kategori.label} • $targetPeranLabel" +
                                if (skill.bawaan) " • Bawaan" else " • Custom",
                            style = MaterialTheme.typography.labelSmall,
                            color = token.teksSekunder,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(bentukTag)
                            .background(if (skill.aktif) token.aksenUtama else token.kartuSekunder)
                            .border(1.3.dp, token.tintaPanel, bentukTag)
                            .clickable(enabled = !terkunci) { saatToggleSkill(skill) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (skill.aktif) "WAJIB AKTIF" else "AKTIFKAN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            ),
                            color = if (skill.aktif) token.teksPadaAksen else token.teksUtama,
                        )
                    }
                }

                if (skill.ringkasan.isNotBlank()) {
                    Text(
                        text = skill.ringkasan,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = token.teksUtama,
                    )
                }

                Text(
                    text = skill.instruksi,
                    style = MaterialTheme.typography.bodySmall,
                    color = token.teksSekunder,
                )

                if (!terkunci) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { saatEditSkill(skill) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Ubah skill",
                                tint = token.aksenTint,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Ubah",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = token.aksenTint,
                            )
                        }
                        if (!skill.bawaan) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { saatHapusSkill(skill.id) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus skill",
                                    tint = token.merahTeks,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Hapus",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = token.merahTeks,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogEditorSkill(
    skillAwal: SkillKantor?,
    saatTutup: () -> Unit,
    saatSimpan: (String, KategoriSkill, String, String, PeranKantor?, Boolean) -> Unit,
) {
    val token = LocalTokenMuse.current
    var nama by remember(skillAwal) { mutableStateOf(skillAwal?.nama.orEmpty()) }
    var kategori by remember(skillAwal) { mutableStateOf(skillAwal?.kategori ?: KategoriSkill.EKSEKUSI) }
    var targetPeran by remember(skillAwal) { mutableStateOf<PeranKantor?>(skillAwal?.targetPeran) }
    var ringkasan by remember(skillAwal) { mutableStateOf(skillAwal?.ringkasan.orEmpty()) }
    var instruksi by remember(skillAwal) { mutableStateOf(skillAwal?.instruksi.orEmpty()) }
    val aktifAwal = skillAwal?.aktif ?: true
    val bentuk = ingatBentukKoma(potongKananAtas = 14.dp, potongKiriBawah = 14.dp, potongSudutLain = 2.dp)

    Dialog(onDismissRequest = saatTutup) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .panelManga(
                    bentuk = bentuk,
                    warnaLatar = token.kartuUtama,
                    warnaGaris = token.tintaPanel,
                    warnaBayangan = token.bayanganManga,
                    jarakBayangan = 5.dp,
                    tebalGaris = 2.dp,
                )
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (skillAwal == null) "Skill Baru Wajib" else "Ubah Aturan Skill",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                color = token.teksUtama,
            )

            OutlinedTextField(
                value = nama,
                onValueChange = { nama = it },
                label = { Text("Nama Skill") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Kategori Skill",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = token.teksSekunder,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KategoriSkill.entries.forEach { kat ->
                    val dipilih = kategori == kat
                    PilihanAngkaKecil(
                        teks = "${kat.labelJepang} ${kat.label}",
                        terpilih = dipilih,
                        aktif = true,
                        saatKlik = { kategori = kat },
                    )
                }
            }

            Text(
                text = "Berlaku Untuk Peran",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = token.teksSekunder,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PilihanAngkaKecil(
                    teks = "Semua Peran",
                    terpilih = targetPeran == null,
                    aktif = true,
                    saatKlik = { targetPeran = null },
                )
                PeranKantor.entries.forEach { p ->
                    PilihanAngkaKecil(
                        teks = "${p.labelJepang} ${p.label}",
                        terpilih = targetPeran == p,
                        aktif = true,
                        saatKlik = { targetPeran = p },
                    )
                }
            }

            OutlinedTextField(
                value = ringkasan,
                onValueChange = { ringkasan = it },
                label = { Text("Ringkasan Singkat (opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = instruksi,
                onValueChange = { instruksi = it },
                label = { Text("Instruksi / Aturan Wajib ke Agen") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TombolSekunderMuse(
                    teks = "BATAL",
                    saatKlik = saatTutup,
                    modifier = Modifier.weight(1f),
                )
                TombolUtamaMuse(
                    teks = "SIMPAN SKILL",
                    saatKlik = { saatSimpan(nama, kategori, ringkasan, instruksi, targetPeran, aktifAwal) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
