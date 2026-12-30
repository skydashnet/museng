package id.skydash.musevault.sesi

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import androidx.core.content.ContextCompat
import id.skydash.musevault.core.FiturMuse
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.core.ModeKantor
import id.skydash.musevault.core.PenguraiKantor
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.core.PesertaKantorInfo
import id.skydash.musevault.core.SkillKantorRingkas
import id.skydash.musevault.core.TranskripRingkas
import id.skydash.musevault.data.jaringan.SinkronWebDavDanGlimmer
import id.skydash.musevault.data.kantor.PenyimpanKantor
import id.skydash.musevault.data.kantor.PenyimpanSkillKantor
import id.skydash.musevault.data.penyimpanan.GudangAkunLokal
import id.skydash.musevault.data.sesi.PelacakProsesSesi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.MisiKantor
import id.skydash.musevault.domain.model.PesanKantor
import id.skydash.musevault.domain.model.StatusMisiKantor
import id.skydash.musevault.domain.model.TipePesanKantor
import id.skydash.musevault.widget.WidgetMuseKantorProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

class PengelolaKantor(
    private val context: Context,
    private val gudangAkunLokal: GudangAkunLokal,
    private val pelacakProsesSesi: PelacakProsesSesi,
    private val pengelolaSinkronLatar: PengelolaSinkronLatar,
    private val penyimpanKantor: PenyimpanKantor,
    private val penyimpanSkillKantor: PenyimpanSkillKantor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutexMisi = Mutex()
    private val mutexKoneksi = Mutex()

    private val _misiAktif = MutableStateFlow<MisiKantor?>(null)
    val misiAktif: StateFlow<MisiKantor?> = _misiAktif.asStateFlow()

    private var jobMisiAktif: Job? = null
    private var receiverTerdaftar: BroadcastReceiver? = null
    private val tungguChatMap = ConcurrentHashMap<String, CompletableDeferred<Pair<Boolean, String>>>()

    private data class IkatanSlotKantor(
        val idAkun: String,
        val slot: Int,
        val messenger: Messenger,
        val conn: ServiceConnection,
        var terakhirDipakaiMillis: Long,
        var sedangDipakai: Boolean,
    )

    private val ikatanSlot = linkedMapOf<String, IkatanSlotKantor>()
    private val akunDibukaKantor = mutableSetOf<String>()
    private var sesiSebelumMisi: Set<String> = emptySet()
    private val pesanSisipanBoss = ConcurrentLinkedQueue<PesanKantor>()

    fun amatiSemuaMisi(): Flow<List<MisiKantor>> = penyimpanKantor.amatiSemuaMisi()

    suspend fun muatRiwayat() {
        val daftar = penyimpanKantor.muatDariDisk()
        if (_misiAktif.value == null && daftar.isNotEmpty()) {
            _misiAktif.value = daftar.first()
        }
    }

    fun pilihMisiUntukDitampilkan(misi: MisiKantor) {
        if (_misiAktif.value?.status == StatusMisiKantor.BERJALAN) return
        _misiAktif.value = misi
    }

    suspend fun hapusMisi(idMisi: String) {
        if (_misiAktif.value?.id == idMisi && _misiAktif.value?.status == StatusMisiKantor.BERJALAN) return
        penyimpanKantor.hapusMisi(idMisi)
        if (_misiAktif.value?.id == idMisi) {
            _misiAktif.value = null
        }
    }

    suspend fun mulaiMisi(
        brief: String,
        mode: ModeKantor,
        jumlahRonde: Int,
        maksKonkuren: Int,
        idMandor: String,
        daftarIdPeserta: List<String>,
        petaPeranOverride: Map<String, PeranKantor>,
    ): Hasil<MisiKantor> = mutexMisi.withLock {
        if (_misiAktif.value?.status == StatusMisiKantor.BERJALAN) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Masih ada sesi Kantor yang sedang berjalan."))
        }
        val briefBersih = brief.trim()
        if (briefBersih.isBlank()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Brief tugas tidak boleh kosong."))
        }

        val semuaAkun = (gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
        val petaAkun = semuaAkun.associateBy { it.id }
        val mandorAkun = petaAkun[idMandor]
            ?: return Hasil.Gagal(KesalahanAplikasi.Validasi("Pilih akun Mandor / Orchestrator terlebih dahulu."))

        val pesertaUnik = daftarIdPeserta.distinct().mapNotNull { petaAkun[it] }
        if (pesertaUnik.isEmpty()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Pilih minimal 1 akun untuk bergabung di ruang Kantor."))
        }

        val skillAktif = penyimpanSkillKantor.ambilSkillAktif()
        if (skillAktif.isEmpty()) {
            return Hasil.Gagal(
                KesalahanAplikasi.Validasi("Aturan wajib: aktifkan minimal 1 Skill di Skills Library sebelum mengeksekusi tugas."),
            )
        }
        val daftarSkillRingkas = skillAktif.map { skill ->
            SkillKantorRingkas(
                id = skill.id,
                nama = skill.nama,
                kategori = skill.kategori,
                aturanWajib = skill.instruksi,
                targetPeran = skill.targetPeran,
            )
        }

        val rondeAman = if (jumlahRonde <= 0) 0 else jumlahRonde.coerceIn(1, 3)
        val konkurenAman = maksKonkuren.coerceIn(1, 2)
        val sekarang = System.currentTimeMillis()
        val idMisi = UUID.randomUUID().toString()
        val judulRingkas = briefBersih.lineSequence().firstOrNull()?.trim()?.take(48).orEmpty()
            .ifBlank { "Misi Kantor" }

        val namaBoss = runCatching {
            gudangAkunLokal.amatiPengaturan().first().namaPemberiMisi.trim().ifBlank { "Boss" }
        }.getOrDefault("Boss")

        val pesanBoss = PesanKantor(
            id = UUID.randomUUID().toString(),
            idMisi = idMisi,
            pengirimId = "boss",
            pengirimAlias = namaBoss,
            peran = PeranKantor.UMUM,
            isi = briefBersih,
            ronde = 0,
            tipe = TipePesanKantor.BRIEF_BOSS,
            waktuMillis = sekarang,
        )

        val misiAwal = MisiKantor(
            id = idMisi,
            judul = judulRingkas,
            brief = briefBersih,
            mode = mode,
            jumlahRonde = rondeAman,
            maksKonkuren = konkurenAman,
            idMandor = mandorAkun.id,
            daftarIdPeserta = pesertaUnik.map { it.id },
            daftarIdSkill = skillAktif.map { it.id },
            daftarNamaSkill = skillAktif.map { it.nama },
            status = StatusMisiKantor.BERJALAN,
            langkahSekarang = "Menyiapkan ruang kerja Kantor...",
            dibuatPadaMillis = sekarang,
            daftarPesan = listOf(pesanBoss),
        )

        _misiAktif.value = misiAwal
        penyimpanKantor.simpanMisi(misiAwal)
        LayananKantorForeground.mulai(context, "Memulai ${mode.label}: $judulRingkas")
        WidgetMuseKantorProvider.perbaruiSemuaWidget(context)

        jobMisiAktif = scope.launch {
            jalankanSiklusMisi(
                misiAwal = misiAwal,
                mandorAkun = mandorAkun,
                pesertaAkun = pesertaUnik,
                petaPeranOverride = petaPeranOverride,
                daftarSkill = daftarSkillRingkas,
            )
        }
        return Hasil.Sukses(misiAwal)
    }

    fun hentikanMisiAktif() {
        val job = jobMisiAktif
        jobMisiAktif = null
        job?.cancel()
        val misi = _misiAktif.value
        if (misi != null && misi.status == StatusMisiKantor.BERJALAN) {
            val namaBoss = misi.daftarPesan.firstOrNull { it.pengirimId == "boss" }
                ?.pengirimAlias
                ?.takeIf { it.isNotBlank() }
                ?: "Boss"
            val berhenti = misi.copy(
                status = StatusMisiKantor.DIBATALKAN,
                langkahSekarang = "Dihentikan oleh $namaBoss",
                selesaiPadaMillis = System.currentTimeMillis(),
            )
            _misiAktif.value = berhenti
            scope.launch {
                penyimpanKantor.simpanMisi(berhenti)
                bersihkanSemuaSlotKantor()
            }
        }
        LayananKantorForeground.hentikan(context)
        WidgetMuseKantorProvider.perbaruiSemuaWidget(context)
    }

    suspend fun kirimBalasanRapat(
        teks: String,
        hanyaMandor: Boolean = false,
        petaPeranOverride: Map<String, PeranKantor> = emptyMap(),
    ): Hasil<Boolean> = mutexMisi.withLock {
        val teksBersih = teks.trim()
        if (teksBersih.isBlank()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Tulis pesan lanjutan rapat terlebih dahulu."))
        }
        val misiSekarang = _misiAktif.value
            ?: return Hasil.Gagal(KesalahanAplikasi.Validasi("Belum ada rapat aktif untuk dibalas."))

        val namaBoss = runCatching {
            gudangAkunLokal.amatiPengaturan().first().namaPemberiMisi.trim().ifBlank { "Boss" }
        }.getOrDefault("Boss")
        val rondeMaks = misiSekarang.daftarPesan.maxOfOrNull { it.ronde } ?: 0
        val sedangBerjalan = misiSekarang.status == StatusMisiKantor.BERJALAN
        val rondePesan = if (sedangBerjalan) rondeMaks.coerceAtLeast(1) else (rondeMaks + 1).coerceAtLeast(1)

        val pesanBoss = PesanKantor(
            id = UUID.randomUUID().toString(),
            idMisi = misiSekarang.id,
            pengirimId = "boss",
            pengirimAlias = namaBoss,
            peran = PeranKantor.UMUM,
            isi = teksBersih,
            ronde = rondePesan,
            tipe = TipePesanKantor.BRIEF_BOSS,
            waktuMillis = System.currentTimeMillis(),
        )

        if (sedangBerjalan) {
            val diperbarui = misiSekarang.copy(
                daftarPesan = misiSekarang.daftarPesan + pesanBoss,
            )
            _misiAktif.value = diperbarui
            penyimpanKantor.simpanMisi(diperbarui)
            pesanSisipanBoss.offer(pesanBoss)
            return Hasil.Sukses(true)
        }

        val semuaAkun = (gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
        val petaAkun = semuaAkun.associateBy { it.id }
        val mandorAkun = petaAkun[misiSekarang.idMandor] ?: semuaAkun.firstOrNull()
            ?: return Hasil.Gagal(KesalahanAplikasi.Validasi("Akun Mandor rapat ini sudah tidak ada di brankas."))

        val pesertaAkun = misiSekarang.daftarIdPeserta
            .distinct()
            .mapNotNull { petaAkun[it] }
            .ifEmpty { listOf(mandorAkun) }

        val skillAktif = penyimpanSkillKantor.ambilSkillAktif()
        if (skillAktif.isEmpty()) {
            return Hasil.Gagal(
                KesalahanAplikasi.Validasi("Aturan wajib: aktifkan minimal 1 Skill di Skills Library sebelum lanjut chat."),
            )
        }
        val daftarSkillRingkas = skillAktif.map { skill ->
            SkillKantorRingkas(
                id = skill.id,
                nama = skill.nama,
                kategori = skill.kategori,
                aturanWajib = skill.instruksi,
                targetPeran = skill.targetPeran,
            )
        }

        val targetInfo = if (hanyaMandor) "${mandorAkun.alias} (Mandor)" else "${pesertaAkun.size} anggota tim"
        val misiLanjut = misiSekarang.copy(
            status = StatusMisiKantor.BERJALAN,
            langkahSekarang = "$namaBoss mengirim lanjutan, menunggu $targetInfo...",
            daftarPesan = misiSekarang.daftarPesan + pesanBoss,
            selesaiPadaMillis = 0L,
        )
        _misiAktif.value = misiLanjut
        penyimpanKantor.simpanMisi(misiLanjut)
        LayananKantorForeground.mulai(context, "Lanjut rapat: ${misiLanjut.judul}")
        WidgetMuseKantorProvider.perbaruiSemuaWidget(context)

        jobMisiAktif = scope.launch {
            jalankanLanjutanMisi(
                misiAwal = misiLanjut,
                pesanLanjutanBoss = teksBersih,
                namaBoss = namaBoss,
                rondeLanjutan = rondePesan,
                hanyaMandor = hanyaMandor,
                mandorAkun = mandorAkun,
                pesertaAkun = pesertaAkun,
                petaPeranOverride = petaPeranOverride,
                daftarSkill = daftarSkillRingkas,
            )
        }
        return Hasil.Sukses(false)
    }

    private suspend fun jalankanLanjutanMisi(
        misiAwal: MisiKantor,
        pesanLanjutanBoss: String,
        namaBoss: String,
        rondeLanjutan: Int,
        hanyaMandor: Boolean,
        mandorAkun: AkunMuse,
        pesertaAkun: List<AkunMuse>,
        petaPeranOverride: Map<String, PeranKantor>,
        daftarSkill: List<SkillKantorRingkas>,
    ) {
        val idMisi = misiAwal.id
        var misi = misiAwal
        pasangReceiverHasilChat()
        sesiSebelumMisi = pelacakProsesSesi.segarkanStatusProses().keys
        akunDibukaKantor.clear()
        pesanSisipanBoss.clear()

        fun infoPeserta(akun: AkunMuse): PesertaKantorInfo {
            val peran = petaPeranOverride[akun.id] ?: akun.peranKantor
            return PesertaKantorInfo(
                idAkun = akun.id,
                alias = akun.alias,
                peran = peran,
                keahlian = akun.keahlianKantor,
            )
        }

        suspend fun catatPesan(
            pengirim: AkunMuse,
            peran: PeranKantor,
            isi: String,
            ronde: Int,
            tipe: TipePesanKantor,
            langkah: String,
            gagal: Boolean = false,
        ) {
            val mediaList = if (!gagal) FiturMuse.ekstrakUrlMediaDariTeks(isi) else emptyList()
            val p = PesanKantor(
                id = UUID.randomUUID().toString(),
                idMisi = idMisi,
                pengirimId = pengirim.id,
                pengirimAlias = pengirim.alias,
                peran = peran,
                isi = isi,
                ronde = ronde,
                tipe = tipe,
                waktuMillis = System.currentTimeMillis(),
                gagal = gagal,
                daftarMediaUrl = mediaList,
            )
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            misi = basis.copy(
                langkahSekarang = langkah,
                daftarPesan = basis.daftarPesan + p,
            )
            _misiAktif.value = misi
            penyimpanKantor.simpanMisi(misi)
        }

        suspend fun perbaruiLangkah(teks: String) {
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            misi = basis.copy(langkahSekarang = teks)
            _misiAktif.value = misi
            LayananKantorForeground.perbarui(context, teks)
            WidgetMuseKantorProvider.perbaruiSemuaWidget(context)
        }

        try {
            val infoMandor = infoPeserta(mandorAkun)
            val semuaInfoPeserta = pesertaAkun.map { it to infoPeserta(it) }
            val daftarInfoSemua = semuaInfoPeserta.map { it.second }
            val batasKonkuren = Semaphore(misi.maksKonkuren)

            val transkrip = misiAwal.daftarPesan
                .filter { !it.gagal && it.isi.isNotBlank() }
                .dropLast(1)
                .map { item ->
                    val peranLabel = if (item.pengirimId == "boss") "Pemberi Misi" else item.peran.label
                    TranskripRingkas(
                        pengirimAlias = item.pengirimAlias,
                        peranLabel = peranLabel,
                        ronde = item.ronde,
                        isi = item.isi,
                    )
                }
                .toMutableList()

            if (hanyaMandor) {
                perbaruiLangkah("${mandorAkun.alias} (Mandor) membalas chat lanjutan...")
                val promptMandor = PenguraiKantor.bangunPromptLanjutanBoss(
                    briefAwal = misi.brief,
                    pesanLanjutanBoss = pesanLanjutanBoss,
                    transkripSebelumnya = transkrip,
                    pesertaSekarang = infoMandor,
                    namaBoss = namaBoss,
                    ronde = rondeLanjutan,
                    adalahMandor = true,
                    daftarSkill = daftarSkill,
                    rekanTim = daftarInfoSemua,
                )
                val (sukses, balasan) = batasKonkuren.withPermit {
                    kirimPromptKeAkun(mandorAkun, promptMandor, misi.maksKonkuren)
                }
                val teksBersih = PenguraiKantor.bersihkanTeksBalasan(balasan)
                catatPesan(
                    pengirim = mandorAkun,
                    peran = infoMandor.peran,
                    isi = teksBersih,
                    ronde = rondeLanjutan,
                    tipe = TipePesanKantor.DISKUSI,
                    langkah = if (sukses) "${mandorAkun.alias} membalas chat lanjutan" else "${mandorAkun.alias} terkendala",
                    gagal = !sukses,
                )
                val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
                misi = basis.copy(
                    status = if (sukses) StatusMisiKantor.SELESAI else StatusMisiKantor.GAGAL,
                    langkahSekarang = if (sukses) "Balasan lanjutan siap dibaca" else "Mandor gagal membalas",
                    ringkasanAkhir = if (sukses) teksBersih else basis.ringkasanAkhir,
                    selesaiPadaMillis = System.currentTimeMillis(),
                )
            } else {
                var adaSukses = false
                for ((akun, info) in semuaInfoPeserta) {
                    while (true) {
                        val sisipan = pesanSisipanBoss.poll() ?: break
                        transkrip.add(
                            TranskripRingkas(
                                pengirimAlias = sisipan.pengirimAlias,
                                peranLabel = "Pesan Tambahan Boss",
                                ronde = sisipan.ronde,
                                isi = sisipan.isi,
                            ),
                        )
                    }
                    perbaruiLangkah("Lanjutan R$rondeLanjutan: ${akun.alias} menanggapi...")
                    val prompt = PenguraiKantor.bangunPromptLanjutanBoss(
                        briefAwal = misi.brief,
                        pesanLanjutanBoss = pesanLanjutanBoss,
                        transkripSebelumnya = transkrip,
                        pesertaSekarang = info,
                        namaBoss = namaBoss,
                        ronde = rondeLanjutan,
                        adalahMandor = akun.id == mandorAkun.id && semuaInfoPeserta.size == 1,
                        daftarSkill = daftarSkill,
                        rekanTim = daftarInfoSemua,
                    )
                    val (sukses, balasan) = batasKonkuren.withPermit {
                        kirimPromptKeAkun(akun, prompt, misi.maksKonkuren)
                    }
                    val teksBersih = PenguraiKantor.bersihkanTeksBalasan(balasan)
                    catatPesan(
                        pengirim = akun,
                        peran = info.peran,
                        isi = teksBersih,
                        ronde = rondeLanjutan,
                        tipe = TipePesanKantor.DISKUSI,
                        langkah = if (sukses) "${akun.alias} selesai menanggapi" else "${akun.alias} terkendala",
                        gagal = !sukses,
                    )
                    if (sukses && teksBersih.isNotBlank()) {
                        adaSukses = true
                        transkrip.add(
                            TranskripRingkas(
                                pengirimAlias = akun.alias,
                                peranLabel = info.peran.label,
                                ronde = rondeLanjutan,
                                isi = teksBersih,
                            ),
                        )
                    }
                }

                if (!adaSukses) {
                    val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
                    misi = basis.copy(
                        status = StatusMisiKantor.GAGAL,
                        langkahSekarang = "Tim gagal merespons pesan lanjutan.",
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                } else if (semuaInfoPeserta.size >= 2) {
                    perbaruiLangkah("${mandorAkun.alias} (Mandor) merangkum keputusan lanjutan...")
                    val promptRingkas = PenguraiKantor.bangunPromptRingkasanMandor(
                        briefUtama = "${misi.brief}\n\nFokus Lanjutan $namaBoss:\n$pesanLanjutanBoss",
                        transkripDiskusi = transkrip,
                        mandor = infoMandor,
                        daftarSkill = daftarSkill,
                    )
                    val (suksesRingkas, teksRingkas) = batasKonkuren.withPermit {
                        kirimPromptKeAkun(mandorAkun, promptRingkas, misi.maksKonkuren)
                    }
                    val ringkasBersih = PenguraiKantor.bersihkanTeksBalasan(teksRingkas)
                    catatPesan(
                        pengirim = mandorAkun,
                        peran = infoMandor.peran,
                        isi = ringkasBersih,
                        ronde = rondeLanjutan,
                        tipe = TipePesanKantor.HASIL_FINAL,
                        langkah = if (suksesRingkas) "Balasan lanjutan selesai" else "Gagal merangkum lanjutan",
                        gagal = !suksesRingkas,
                    )
                    val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
                    misi = basis.copy(
                        status = if (suksesRingkas) StatusMisiKantor.SELESAI else StatusMisiKantor.GAGAL,
                        langkahSekarang = if (suksesRingkas) "Keputusan lanjutan siap dibaca" else "Mandor gagal merangkum lanjutan",
                        ringkasanAkhir = if (suksesRingkas) ringkasBersih else basis.ringkasanAkhir,
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                } else {
                    val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
                    misi = basis.copy(
                        status = StatusMisiKantor.SELESAI,
                        langkahSekarang = "Balasan lanjutan siap dibaca",
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                }
            }

            _misiAktif.value = misi
            penyimpanKantor.simpanMisi(misi)
        } catch (batal: CancellationException) {
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            val dibatalkan = basis.copy(
                status = StatusMisiKantor.DIBATALKAN,
                langkahSekarang = "Dihentikan",
                selesaiPadaMillis = System.currentTimeMillis(),
            )
            _misiAktif.value = dibatalkan
            penyimpanKantor.simpanMisi(dibatalkan)
            throw batal
        } catch (t: Throwable) {
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            val gagalMisi = basis.copy(
                status = StatusMisiKantor.GAGAL,
                langkahSekarang = "Terjadi galat: ${t.message ?: "tidak diketahui"}",
                selesaiPadaMillis = System.currentTimeMillis(),
            )
            _misiAktif.value = gagalMisi
            penyimpanKantor.simpanMisi(gagalMisi)
        } finally {
            pesanSisipanBoss.clear()
            bersihkanSemuaSlotKantor()
            lepasReceiverHasilChat()
            LayananKantorForeground.hentikan(context)
            WidgetMuseKantorProvider.perbaruiSemuaWidget(context)
        }
    }

    private suspend fun jalankanSiklusMisi(
        misiAwal: MisiKantor,
        mandorAkun: AkunMuse,
        pesertaAkun: List<AkunMuse>,
        petaPeranOverride: Map<String, PeranKantor>,
        daftarSkill: List<SkillKantorRingkas>,
    ) {
        val idMisi = misiAwal.id
        var misi = misiAwal
        pasangReceiverHasilChat()
        sesiSebelumMisi = pelacakProsesSesi.segarkanStatusProses().keys
        akunDibukaKantor.clear()
        pesanSisipanBoss.clear()

        fun infoPeserta(akun: AkunMuse): PesertaKantorInfo {
            val peran = petaPeranOverride[akun.id] ?: akun.peranKantor
            return PesertaKantorInfo(
                idAkun = akun.id,
                alias = akun.alias,
                peran = peran,
                keahlian = akun.keahlianKantor,
            )
        }

        suspend fun catatPesan(
            pengirim: AkunMuse,
            peran: PeranKantor,
            isi: String,
            ronde: Int,
            tipe: TipePesanKantor,
            langkah: String,
            gagal: Boolean = false,
        ) {
            val mediaList = if (!gagal) FiturMuse.ekstrakUrlMediaDariTeks(isi) else emptyList()
            val p = PesanKantor(
                id = UUID.randomUUID().toString(),
                idMisi = idMisi,
                pengirimId = pengirim.id,
                pengirimAlias = pengirim.alias,
                peran = peran,
                isi = isi,
                ronde = ronde,
                tipe = tipe,
                waktuMillis = System.currentTimeMillis(),
                gagal = gagal,
                daftarMediaUrl = mediaList,
            )
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            misi = basis.copy(
                langkahSekarang = langkah,
                daftarPesan = basis.daftarPesan + p,
            )
            _misiAktif.value = misi
            penyimpanKantor.simpanMisi(misi)
        }

        suspend fun perbaruiLangkah(teks: String) {
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            misi = basis.copy(langkahSekarang = teks)
            _misiAktif.value = misi
            LayananKantorForeground.perbarui(context, teks)
            WidgetMuseKantorProvider.perbaruiSemuaWidget(context)
        }

        try {
            val infoMandor = infoPeserta(mandorAkun)
            val semuaInfoPeserta = pesertaAkun.map { it to infoPeserta(it) }
            val daftarInfoSemua = semuaInfoPeserta.map { it.second }
            val batasKonkuren = Semaphore(misi.maksKonkuren)

            if (misi.mode == ModeKantor.DISKUSI_BERGILIR) {
                val transkrip = mutableListOf<TranskripRingkas>()
                val takTerbatas = misi.jumlahRonde <= 0
                var ronde = 1
                while (takTerbatas || ronde <= misi.jumlahRonde) {
                    var adaSuksesDiRonde = false
                    for ((akun, info) in semuaInfoPeserta) {
                        while (true) {
                            val sisipan = pesanSisipanBoss.poll() ?: break
                            transkrip.add(
                                TranskripRingkas(
                                    pengirimAlias = sisipan.pengirimAlias,
                                    peranLabel = "Pesan Tambahan Boss",
                                    ronde = sisipan.ronde,
                                    isi = sisipan.isi,
                                ),
                            )
                        }
                        val langkah = if (takTerbatas) {
                            "Ronde $ronde (Unlimited): ${akun.alias} berpendapat..."
                        } else {
                            "Ronde $ronde/${misi.jumlahRonde}: ${akun.alias} berpendapat..."
                        }
                        perbaruiLangkah(langkah)
                        val prompt = PenguraiKantor.bangunPromptDiskusiPeserta(
                            briefUtama = misi.brief,
                            transkripSebelumnya = transkrip,
                            pesertaSekarang = info,
                            ronde = ronde,
                            totalRonde = misi.jumlahRonde,
                            daftarSkill = daftarSkill,
                            rekanTim = daftarInfoSemua,
                        )
                        val (sukses, balasan) = batasKonkuren.withPermit {
                            kirimPromptKeAkun(akun, prompt, misi.maksKonkuren)
                        }
                        val teksBersih = PenguraiKantor.bersihkanTeksBalasan(balasan)
                        catatPesan(
                            pengirim = akun,
                            peran = info.peran,
                            isi = teksBersih,
                            ronde = ronde,
                            tipe = TipePesanKantor.DISKUSI,
                            langkah = if (sukses) "${akun.alias} selesai berbicara" else "${akun.alias} terkendala",
                            gagal = !sukses,
                        )
                        if (sukses && teksBersih.isNotBlank()) {
                            adaSuksesDiRonde = true
                            transkrip.add(
                                TranskripRingkas(
                                    pengirimAlias = akun.alias,
                                    peranLabel = info.peran.label,
                                    ronde = ronde,
                                    isi = teksBersih,
                                ),
                            )
                        }
                    }
                    if (!adaSuksesDiRonde && takTerbatas) {
                        break
                    }
                    ronde++
                }

                if (transkrip.isEmpty()) {
                    misi = misi.copy(
                        status = StatusMisiKantor.GAGAL,
                        langkahSekarang = "Tidak ada anggota tim yang berhasil mengirim balasan.",
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                } else {
                    perbaruiLangkah("${mandorAkun.alias} (Mandor) merangkum keputusan akhir...")
                    val promptRingkas = PenguraiKantor.bangunPromptRingkasanMandor(
                        briefUtama = misi.brief,
                        transkripDiskusi = transkrip,
                        mandor = infoMandor,
                        daftarSkill = daftarSkill,
                    )
                    val (suksesRingkas, teksRingkas) = batasKonkuren.withPermit {
                        kirimPromptKeAkun(mandorAkun, promptRingkas, misi.maksKonkuren)
                    }
                    val ringkasBersih = PenguraiKantor.bersihkanTeksBalasan(teksRingkas)
                    catatPesan(
                        pengirim = mandorAkun,
                        peran = infoMandor.peran,
                        isi = ringkasBersih,
                        ronde = misi.jumlahRonde,
                        tipe = TipePesanKantor.HASIL_FINAL,
                        langkah = if (suksesRingkas) "Rapat selesai" else "Gagal merangkum",
                        gagal = !suksesRingkas,
                    )
                    misi = misi.copy(
                        status = if (suksesRingkas) StatusMisiKantor.SELESAI else StatusMisiKantor.GAGAL,
                        langkahSekarang = if (suksesRingkas) "Keputusan akhir siap dibaca" else "Mandor gagal merangkum",
                        ringkasanAkhir = if (suksesRingkas) ringkasBersih else "",
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                }
            } else {
                val pekerjaPairs = semuaInfoPeserta.filter { it.first.id != mandorAkun.id }
                    .ifEmpty { semuaInfoPeserta }
                val pekerjaInfo = pekerjaPairs.map { it.second }
                val petaPekerjaAkun = pekerjaPairs.associate { it.first.id to it.first }
                val petaPekerjaInfo = pekerjaPairs.associate { it.first.id to it.second }

                perbaruiLangkah("${mandorAkun.alias} (Mandor) memecah tugas tim...")
                val promptRencana = PenguraiKantor.bangunPromptPerencanaanMandor(
                    briefBoss = misi.brief,
                    daftarPekerja = pekerjaInfo,
                    daftarSkill = daftarSkill,
                )
                val (suksesRencana, teksRencana) = batasKonkuren.withPermit {
                    kirimPromptKeAkun(mandorAkun, promptRencana, misi.maksKonkuren)
                }
                val rencanaBersih = PenguraiKantor.bersihkanTeksBalasan(teksRencana)
                catatPesan(
                    pengirim = mandorAkun,
                    peran = infoMandor.peran,
                    isi = rencanaBersih,
                    ronde = 1,
                    tipe = TipePesanKantor.RENCANA_MANDOR,
                    langkah = if (suksesRencana) "Mandor membagikan tugas" else "Mandor terkendala, memakai fallback brief",
                    gagal = !suksesRencana,
                )

                val daftarTugas = PenguraiKantor.uraiTugasDelegasi(
                    teksMandor = if (suksesRencana) rencanaBersih else "",
                    daftarPekerja = pekerjaInfo,
                    briefCadangan = misi.brief,
                )

                perbaruiLangkah("Menjalankan ${daftarTugas.size} pekerja (maks ${misi.maksKonkuren} slot paralel)...")
                val laporanMutex = Mutex()
                val laporanPekerja = mutableListOf<TranskripRingkas>()

                coroutineScope {
                    daftarTugas.map { tugas ->
                        async {
                            val akunPekerja = petaPekerjaAkun[tugas.idAkun] ?: return@async
                            val info = petaPekerjaInfo[tugas.idAkun] ?: return@async
                            val rekan = pekerjaInfo.filter { it.idAkun != akunPekerja.id }
                            val promptKerja = PenguraiKantor.bangunPromptPekerja(
                                briefUtama = misi.brief,
                                instruksiKhusus = tugas.instruksi,
                                pekerja = info,
                                rekanTim = rekan,
                                daftarSkill = daftarSkill,
                            )
                            val (okKerja, hasilKerja) = batasKonkuren.withPermit {
                                perbaruiLangkah("Worker ${akunPekerja.alias} (${info.peran.label}) mengerjakan tugas...")
                                kirimPromptKeAkun(akunPekerja, promptKerja, misi.maksKonkuren)
                            }
                            val bersih = PenguraiKantor.bersihkanTeksBalasan(hasilKerja)
                            laporanMutex.withLock {
                                catatPesan(
                                    pengirim = akunPekerja,
                                    peran = info.peran,
                                    isi = bersih,
                                    ronde = 1,
                                    tipe = TipePesanKantor.HASIL_WORKER,
                                    langkah = "${akunPekerja.alias} selesai laporan",
                                    gagal = !okKerja,
                                )
                                if (okKerja && bersih.isNotBlank()) {
                                    laporanPekerja.add(
                                        TranskripRingkas(
                                            pengirimAlias = akunPekerja.alias,
                                            peranLabel = info.peran.label,
                                            ronde = 1,
                                            isi = bersih,
                                        ),
                                    )
                                }
                            }
                        }
                    }.awaitAll()
                }

                if (laporanPekerja.isEmpty()) {
                    misi = misi.copy(
                        status = StatusMisiKantor.GAGAL,
                        langkahSekarang = "Seluruh worker gagal mengembalikan hasil.",
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                } else {
                    // Koordinasi otomatis lintas-peran agar antar Muse saling mengecek dan menanggapi hasil kerja tanpa disuruh.
                    if (pekerjaPairs.size >= 2) {
                        val urutanKoordinasi = pekerjaPairs.sortedBy { (_, info) ->
                            when (info.peran) {
                                PeranKantor.REVIEWER -> 0
                                PeranKantor.RISET -> 1
                                PeranKantor.EKSEKUTOR -> 2
                                PeranKantor.UMUM -> 3
                                PeranKantor.MANDOR -> 4
                            }
                        }
                        for ((akunKoord, infoKoord) in urutanKoordinasi) {
                            perbaruiLangkah("Koordinasi antar-role: ${akunKoord.alias} (${infoKoord.peran.label}) menanggapi rekan...")
                            val promptObrol = PenguraiKantor.bangunPromptObrolanAntarPeran(
                                briefUtama = misi.brief,
                                laporanDanObrolan = laporanPekerja,
                                pembicara = infoKoord,
                                rekanTim = pekerjaInfo,
                                daftarSkill = daftarSkill,
                            )
                            val (okObrol, teksObrol) = batasKonkuren.withPermit {
                                kirimPromptKeAkun(akunKoord, promptObrol, misi.maksKonkuren)
                            }
                            val obrolBersih = PenguraiKantor.bersihkanTeksBalasan(teksObrol)
                            if (obrolBersih.isNotBlank()) {
                                catatPesan(
                                    pengirim = akunKoord,
                                    peran = infoKoord.peran,
                                    isi = obrolBersih,
                                    ronde = 2,
                                    tipe = TipePesanKantor.DISKUSI,
                                    langkah = if (okObrol) "${akunKoord.alias} berkoordinasi dengan tim" else "${akunKoord.alias} gagal koordinasi",
                                    gagal = !okObrol,
                                )
                                if (okObrol) {
                                    laporanPekerja.add(
                                        TranskripRingkas(
                                            pengirimAlias = akunKoord.alias,
                                            peranLabel = "${infoKoord.peran.label} - Koordinasi",
                                            ronde = 2,
                                            isi = obrolBersih,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    perbaruiLangkah("${mandorAkun.alias} (Mandor) menyatukan hasil tim...")
                    val promptSintesis = PenguraiKantor.bangunPromptSintesisMandor(
                        briefUtama = misi.brief,
                        hasilPekerja = laporanPekerja,
                        daftarSkill = daftarSkill,
                    )
                    val (okSintesis, teksSintesis) = batasKonkuren.withPermit {
                        kirimPromptKeAkun(mandorAkun, promptSintesis, misi.maksKonkuren)
                    }
                    val sintesisBersih = PenguraiKantor.bersihkanTeksBalasan(teksSintesis)
                    catatPesan(
                        pengirim = mandorAkun,
                        peran = infoMandor.peran,
                        isi = sintesisBersih,
                        ronde = 2,
                        tipe = TipePesanKantor.HASIL_FINAL,
                        langkah = if (okSintesis) "Delegasi paralel selesai" else "Sintesis gagal",
                        gagal = !okSintesis,
                    )
                    misi = misi.copy(
                        status = if (okSintesis) StatusMisiKantor.SELESAI else StatusMisiKantor.GAGAL,
                        langkahSekarang = if (okSintesis) "Hasil akhir tim siap digunakan" else "Gagal menyatukan laporan",
                        ringkasanAkhir = if (okSintesis) sintesisBersih else "",
                        selesaiPadaMillis = System.currentTimeMillis(),
                    )
                }
            }

            _misiAktif.value = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            penyimpanKantor.simpanMisi(_misiAktif.value!!)
        } catch (batal: CancellationException) {
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            val dibatalkan = basis.copy(
                status = StatusMisiKantor.DIBATALKAN,
                langkahSekarang = "Dihentikan",
                selesaiPadaMillis = System.currentTimeMillis(),
            )
            _misiAktif.value = dibatalkan
            penyimpanKantor.simpanMisi(dibatalkan)
            throw batal
        } catch (t: Throwable) {
            val basis = (_misiAktif.value?.takeIf { it.id == idMisi } ?: misi)
            val gagalMisi = basis.copy(
                status = StatusMisiKantor.GAGAL,
                langkahSekarang = "Terjadi galat: ${t.message ?: "tidak diketahui"}",
                selesaiPadaMillis = System.currentTimeMillis(),
            )
            _misiAktif.value = gagalMisi
            penyimpanKantor.simpanMisi(gagalMisi)
        } finally {
            pesanSisipanBoss.clear()
            bersihkanSemuaSlotKantor()
            lepasReceiverHasilChat()
            LayananKantorForeground.hentikan(context)
            WidgetMuseKantorProvider.perbaruiSemuaWidget(context)
        }
    }

    private suspend fun kirimPromptKeAkun(
        akun: AkunMuse,
        prompt: String,
        maksIkatanAktif: Int,
    ): Pair<Boolean, String> {
        val mediaRelay = _misiAktif.value?.daftarPesan
            ?.asReversed()
            ?.take(6)
            ?.flatMap { it.daftarMediaUrl }
            ?.distinct()
            ?.take(4)
            .orEmpty()
        val promptFinal = if (mediaRelay.isNotEmpty()) {
            buildString {
                append(prompt)
                append("\n\n[Auto-Relay Media dari giliran sebelumnya]:\n")
                mediaRelay.forEach { append("- ").append(it).append('\n') }
            }
        } else {
            prompt
        }

        val (ok, isi) = kirimPromptKeAkunTunggal(akun, promptFinal, maksIkatanAktif)
        if (ok) return true to isi

        val peng = runCatching { gudangAkunLokal.amatiPengaturan().first() }.getOrNull()
        if (peng?.autoHandoffKuota == true) {
            val butuhVideo = prompt.contains("video", ignoreCase = true)
            val semua = (gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
            val cadangan = semua.firstOrNull { it.id != akun.id }
            if (cadangan != null && !butuhVideo) {
                val (ok2, isi2) = kirimPromptKeAkunTunggal(cadangan, promptFinal, maksIkatanAktif)
                if (ok2) return true to "[Handoff otomatis ${akun.alias} -> ${cadangan.alias}]\n$isi2"
            } else if (cadangan != null) {
                val (ok2, isi2) = kirimPromptKeAkunTunggal(cadangan, promptFinal, maksIkatanAktif)
                if (ok2) return true to "[Handoff video ${akun.alias} -> ${cadangan.alias}]\n$isi2"
            }
        }

        if (peng?.glimmerLokal?.aktif == true && peng.glimmerLokal.gunakanDiKantor) {
            val hasilLokal = SinkronWebDavDanGlimmer.kirimChatGlimmer(peng.glimmerLokal, promptFinal)
            if (hasilLokal is Hasil.Sukses) {
                return true to "[Fallback Lokal ${peng.glimmerLokal.namaModel}]\n${hasilLokal.data}"
            }
        }
        return false to isi
    }

    private suspend fun kirimPromptKeAkunTunggal(
        akun: AkunMuse,
        prompt: String,
        maksIkatanAktif: Int,
    ): Pair<Boolean, String> {
        val ikatan = ambilAtauIkatSlot(akun, maksIkatanAktif)
            ?: return false to "Slot proses WebView tidak tersedia atau penuh."
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Pair<Boolean, String>>()
        tungguChatMap[reqId] = deferred

        val msg = Message.obtain(null, LayananSesiHeadlessMuse.MSG_KIRIM_CHAT_KANTOR).apply {
            data = Bundle().apply {
                putString(LayananSesiHeadlessMuse.KUNCI_ID_AKUN, akun.id)
                putString(LayananSesiHeadlessMuse.KUNCI_PERMINTAAN_ID, reqId)
                putString(LayananSesiHeadlessMuse.KUNCI_PROMPT_CHAT, prompt)
                putBoolean(LayananSesiHeadlessMuse.KUNCI_PAKAI_PROXY, akun.proxy.aktif)
            }
        }

        val terkirim = runCatching {
            ikatan.messenger.send(msg)
            true
        }.getOrDefault(false)

        if (!terkirim) {
            tungguChatMap.remove(reqId)
            lepaskanSatuSlot(akun.id)
            return false to "Gagal mengirim perintah ke proses slot ${akun.alias}."
        }

        return try {
            withTimeoutOrNull(BATAS_BALASAN_MS) {
                deferred.await()
            } ?: (false to "Timeout menunggu jawaban ${akun.alias}.")
        } finally {
            tungguChatMap.remove(reqId)
            tandaiSlotIdle(akun.id)
        }
    }

    private suspend fun ambilAtauIkatSlot(
        akun: AkunMuse,
        maksIkatanAktif: Int,
    ): IkatanSlotKantor? = mutexKoneksi.withLock {
        ikatanSlot[akun.id]?.let { ada ->
            ada.sedangDipakai = true
            ada.terakhirDipakaiMillis = System.currentTimeMillis()
            return@withLock ada
        }

        while (ikatanSlot.size >= maksIkatanAktif) {
            val korban = ikatanSlot.values
                .filter { !it.sedangDipakai }
                .minByOrNull { it.terakhirDipakaiMillis }
                ?: break
            lepaskanSatuSlotLocked(korban.idAkun)
        }

        val hasilSlot = pelacakProsesSesi.bukaSesiAkun(akun.id)
        if (hasilSlot !is Hasil.Sukses) return@withLock null
        val indeksSlot = hasilSlot.data
        if (!sesiSebelumMisi.contains(akun.id)) {
            akunDibukaKantor.add(akun.id)
        }

        val terhubung = CompletableDeferred<Messenger?>()
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val m = service?.let { Messenger(it) }
                if (!terhubung.isCompleted) terhubung.complete(m)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (!terhubung.isCompleted) terhubung.complete(null)
                scope.launch {
                    mutexKoneksi.withLock {
                        ikatanSlot.remove(akun.id)
                    }
                }
            }
        }

        val intent = Intent(context, pengelolaSinkronLatar.kelasServiceSlot(indeksSlot))
        val okBind = withContext(Dispatchers.Main) {
            runCatching {
                context.bindService(intent, conn, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
        }
        if (!okBind) return@withLock null

        val messenger = withTimeoutOrNull(10_000L) { terhubung.await() }
        if (messenger == null) {
            withContext(Dispatchers.Main) { runCatching { context.unbindService(conn) } }
            return@withLock null
        }

        val entri = IkatanSlotKantor(
            idAkun = akun.id,
            slot = indeksSlot,
            messenger = messenger,
            conn = conn,
            terakhirDipakaiMillis = System.currentTimeMillis(),
            sedangDipakai = true,
        )
        ikatanSlot[akun.id] = entri
        entri
    }

    private suspend fun tandaiSlotIdle(idAkun: String) = mutexKoneksi.withLock {
        ikatanSlot[idAkun]?.let {
            it.sedangDipakai = false
            it.terakhirDipakaiMillis = System.currentTimeMillis()
        }
    }

    private suspend fun lepaskanSatuSlot(idAkun: String) = mutexKoneksi.withLock {
        lepaskanSatuSlotLocked(idAkun)
    }

    private suspend fun lepaskanSatuSlotLocked(idAkun: String) {
        val ada = ikatanSlot.remove(idAkun) ?: return
        withContext(Dispatchers.Main) {
            runCatching { context.unbindService(ada.conn) }
        }
        if (akunDibukaKantor.remove(idAkun) && !LayananPenjagaAutoApprove.sedangBerjalanUntuk(idAkun)) {
            pelacakProsesSesi.tidurkanSesiAkun(idAkun)
        }
    }

    private suspend fun bersihkanSemuaSlotKantor() {
        val daftarId = mutexKoneksi.withLock { ikatanSlot.keys.toList() }
        daftarId.forEach { id -> lepaskanSatuSlot(id) }
        val sisaDibuka = akunDibukaKantor.toList()
        akunDibukaKantor.clear()
        for (id in sisaDibuka) {
            if (!LayananPenjagaAutoApprove.sedangBerjalanUntuk(id)) {
                pelacakProsesSesi.tidurkanSesiAkun(id)
            }
        }
        pelacakProsesSesi.segarkanStatusProses()
    }

    private fun pasangReceiverHasilChat() {
        if (receiverTerdaftar != null) return
        val penerima = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val reqId = intent?.getStringExtra(LayananSesiHeadlessMuse.KUNCI_PERMINTAAN_ID) ?: return
                val sukses = intent.getBooleanExtra(LayananSesiHeadlessMuse.KUNCI_SUKSES_CHAT, false)
                val hasil = intent.getStringExtra(LayananSesiHeadlessMuse.KUNCI_HASIL_CHAT).orEmpty()
                val galat = intent.getStringExtra(LayananSesiHeadlessMuse.KUNCI_GALAT_CHAT).orEmpty()
                val isi = if (sukses) hasil else (galat.ifBlank { "Gagal mendapatkan respons Muse." })
                tungguChatMap.remove(reqId)?.complete(sukses to isi)
            }
        }
        ContextCompat.registerReceiver(
            context,
            penerima,
            IntentFilter(LayananSesiHeadlessMuse.AKSI_SIARAN_HASIL_CHAT_KANTOR),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverTerdaftar = penerima
    }

    private fun lepasReceiverHasilChat() {
        receiverTerdaftar?.let { r ->
            runCatching { context.unregisterReceiver(r) }
        }
        receiverTerdaftar = null
        tungguChatMap.clear()
    }

    companion object {
        private const val BATAS_BALASAN_MS = 195_000L
    }
}
