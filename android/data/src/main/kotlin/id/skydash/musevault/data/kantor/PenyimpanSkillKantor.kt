package id.skydash.musevault.data.kantor

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KategoriSkill
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.data.keamanan.PenyimpanTerenkripsi
import id.skydash.musevault.domain.model.SkillKantor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
internal data class SkillKantorDto(
    val id: String,
    val nama: String,
    val kategori: String = KategoriSkill.UMUM.name,
    val ringkasan: String = "",
    val instruksi: String,
    val aktif: Boolean = true,
    val bawaan: Boolean = false,
    val targetPeran: String = "",
    val diperbaruiPadaMillis: Long = 0L,
)

@Serializable
internal data class ArsipSkillKantorDto(
    val daftarSkill: List<SkillKantorDto> = emptyList(),
)

/**
 * Menyimpan pustaka Skills wajib Kantor secara terenkripsi.
 * Minimal 1 skill wajib aktif agar tidak ada misi yang dieksekusi tanpa SOP.
 */
class PenyimpanSkillKantor(
    private val penyimpan: PenyimpanTerenkripsi,
) {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _daftarSkill = MutableStateFlow(daftarSkillBawaan())

    init {
        scope.launch {
            muatDariDisk()
        }
    }

    fun amatiDaftarSkill(): Flow<List<SkillKantor>> = _daftarSkill.asStateFlow()

    suspend fun muatDariDisk(): List<SkillKantor> = mutex.withLock {
        val teks = runCatching { penyimpan.bacaTeks(NAMA_BERKAS) }.getOrNull().orEmpty()
        val hasil = if (teks.isBlank()) {
            val bawaan = daftarSkillBawaan()
            runCatching { penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(bawaan)) }
            bawaan
        } else {
            val terurai = uraikanDaftar(teks)
            if (terurai.isEmpty()) daftarSkillBawaan() else terurai
        }
        val dirapikan = pastikanMinimalSatuAktif(hasil)
        _daftarSkill.value = dirapikan
        dirapikan
    }

    suspend fun ambilSkillAktif(): List<SkillKantor> {
        val semua = muatDariDisk()
        return semua.filter { it.aktif }
    }

    suspend fun simpanSkill(
        id: String?,
        nama: String,
        kategori: KategoriSkill,
        ringkasan: String,
        instruksi: String,
        targetPeran: PeranKantor?,
        aktif: Boolean = true,
    ): Hasil<SkillKantor> = mutex.withLock {
        val namaBersih = nama.trim()
        val instruksiBersih = instruksi.trim()
        if (namaBersih.isBlank()) {
            return@withLock Hasil.Gagal(KesalahanAplikasi.Validasi("Nama skill tidak boleh kosong."))
        }
        if (instruksiBersih.length < 10) {
            return@withLock Hasil.Gagal(KesalahanAplikasi.Validasi("Aturan skill minimal 10 karakter agar jelas dijalankan agen."))
        }

        val sekarangList = _daftarSkill.value.toMutableList()
        val indeks = id?.let { targetId -> sekarangList.indexOfFirst { it.id == targetId } } ?: -1
        val waktu = System.currentTimeMillis()
        val ringkasanAman = ringkasan.trim().ifBlank { instruksiBersih.take(88) }

        val entri = if (indeks >= 0) {
            val lama = sekarangList[indeks]
            lama.copy(
                nama = namaBersih,
                kategori = kategori,
                ringkasan = ringkasanAman,
                instruksi = instruksiBersih,
                targetPeran = targetPeran,
                aktif = if (!aktif && sekarangList.count { it.aktif && it.id != lama.id } == 0) true else aktif,
                diperbaruiPadaMillis = waktu,
            ).also { sekarangList[indeks] = it }
        } else {
            SkillKantor(
                id = "skill-${UUID.randomUUID()}",
                nama = namaBersih,
                kategori = kategori,
                ringkasan = ringkasanAman,
                instruksi = instruksiBersih,
                aktif = aktif,
                bawaan = false,
                targetPeran = targetPeran,
                diperbaruiPadaMillis = waktu,
            ).also { sekarangList.add(0, it) }
        }

        val finalList = pastikanMinimalSatuAktif(sekarangList)
        _daftarSkill.value = finalList
        runCatching { penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(finalList)) }
        Hasil.Sukses(entri)
    }

    suspend fun aturStatusAktif(idSkill: String, aktif: Boolean): Hasil<Unit> = mutex.withLock {
        val sekarang = _daftarSkill.value
        val target = sekarang.firstOrNull { it.id == idSkill }
            ?: return@withLock Hasil.Gagal(KesalahanAplikasi.TidakDitemukan("Skill tidak ditemukan."))
        if (!aktif && target.aktif && sekarang.count { it.aktif } <= 1) {
            return@withLock Hasil.Gagal(
                KesalahanAplikasi.Validasi("Aturan wajib: minimal 1 Skill harus tetap aktif di Kantor."),
            )
        }
        val baru = sekarang.map { if (it.id == idSkill) it.copy(aktif = aktif) else it }
        _daftarSkill.value = baru
        runCatching { penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(baru)) }
        Hasil.Sukses(Unit)
    }

    suspend fun hapusSkill(idSkill: String): Hasil<Unit> = mutex.withLock {
        val sekarang = _daftarSkill.value
        val target = sekarang.firstOrNull { it.id == idSkill }
            ?: return@withLock Hasil.Gagal(KesalahanAplikasi.TidakDitemukan("Skill tidak ditemukan."))
        if (target.bawaan) {
            return@withLock Hasil.Gagal(KesalahanAplikasi.Validasi("Skill bawaan tidak bisa dihapus, cukup matikan atau ubah aturannya."))
        }
        if (sekarang.size <= 1 || (target.aktif && sekarang.count { it.aktif } <= 1)) {
            return@withLock Hasil.Gagal(KesalahanAplikasi.Validasi("Minimal 1 Skill wajib tetap aktif di perpustakaan."))
        }
        val sisa = sekarang.filterNot { it.id == idSkill }
        _daftarSkill.value = sisa
        runCatching { penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(sisa)) }
        Hasil.Sukses(Unit)
    }

    suspend fun pulihkanBawaan(): List<SkillKantor> = mutex.withLock {
        val custom = _daftarSkill.value.filterNot { it.bawaan }
        val gabungan = custom + daftarSkillBawaan()
        _daftarSkill.value = gabungan
        runCatching { penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(gabungan)) }
        gabungan
    }

    companion object {
        private const val NAMA_BERKAS = "kantor_skills.bin"

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = false
        }

        internal fun kodekanDaftar(daftar: List<SkillKantor>): String {
            val dto = ArsipSkillKantorDto(daftarSkill = daftar.map { it.toDto() })
            return json.encodeToString(dto)
        }

        internal fun uraikanDaftar(teks: String): List<SkillKantor> {
            return runCatching {
                json.decodeFromString<ArsipSkillKantorDto>(teks).daftarSkill.map { it.toDomain() }
            }.getOrDefault(emptyList())
        }

        private fun pastikanMinimalSatuAktif(daftar: List<SkillKantor>): List<SkillKantor> {
            if (daftar.isEmpty()) return daftarSkillBawaan()
            if (daftar.any { it.aktif }) return daftar
            return daftar.mapIndexed { index, skill ->
                if (index == 0) skill.copy(aktif = true) else skill
            }
        }

        fun daftarSkillBawaan(): List<SkillKantor> = listOf(
            SkillKantor(
                id = "bawaan-eksekusi-bukti",
                nama = "Eksekusi Berbasis Bukti",
                kategori = KategoriSkill.EKSEKUSI,
                ringkasan = "Anti halusinasi: jangan mengarang angka, path, atau hasil yang belum dicek.",
                instruksi = "Dilarang mengarang fakta, angka, nama alat, atau status selesai. Tandai bagian yang masih asumsi, dan berikan langkah kerja konkret yang langsung bisa dijalankan di perangkat atau proyek.",
                aktif = true,
                bawaan = true,
                targetPeran = null,
            ),
            SkillKantor(
                id = "bawaan-riset-silang",
                nama = "Riset & Sudut Pandang Silang",
                kategori = KategoriSkill.RISET,
                ringkasan = "Bandingkan minimal 2 opsi beserta untung-rugi sebelum memilih strategi.",
                instruksi = "Saat menganalisis topik atau masalah, kumpulkan minimal 2 pendekatan alternatif, bandingkan risiko serta dampaknya secara ringkas, lalu rekomendasikan opsi paling realistis.",
                aktif = true,
                bawaan = true,
                targetPeran = PeranKantor.RISET,
            ),
            SkillKantor(
                id = "bawaan-audit-qa",
                nama = "Audit Celah & Keamanan QA",
                kategori = KategoriSkill.AUDIT,
                ringkasan = "Cek potensi error tersembunyi, kebocoran data sensitif, dan logika cacat.",
                instruksi = "Periksa secara ketat potensi edge-case gagal, inkonsistensi antar jawaban anggota tim, serta pastikan tidak ada kredensial atau data pribadi yang ikut terekspos keluar.",
                aktif = true,
                bawaan = true,
                targetPeran = PeranKantor.REVIEWER,
            ),
            SkillKantor(
                id = "bawaan-sintesis-mandor",
                nama = "Sintesis Eksekutif Mandor",
                kategori = KategoriSkill.UMUM,
                ringkasan = "Kunci keputusan final menjadi kesepakatan inti, risiko, dan aksi berurutan.",
                instruksi = "Satukan masukan seluruh tim tanpa mengulang basa-basi. Wajib tutup dengan format tegas: Kesepakatan Inti, Risiko Utama, dan Daftar Aksi Siap Eksekusi.",
                aktif = true,
                bawaan = true,
                targetPeran = PeranKantor.MANDOR,
            ),
            SkillKantor(
                id = "bawaan-konten-hook",
                nama = "Produksi Konten Hook Kuat",
                kategori = KategoriSkill.KONTEN,
                ringkasan = "Hook 3 detik pertama tajam, alur masalah-aksi-hasil, bebas kalimat AI klise.",
                instruksi = "Buka dengan hook 3 detik pertama yang langsung memancing rasa penasaran, pakai bahasa natural sehari-hari (hindari gaya terjemahan kaku), dan akhiri dengan penutup atau CTA yang jelas.",
                aktif = false,
                bawaan = true,
                targetPeran = null,
            ),
        )

        private fun SkillKantor.toDto(): SkillKantorDto = SkillKantorDto(
            id = id,
            nama = nama,
            kategori = kategori.name,
            ringkasan = ringkasan,
            instruksi = instruksi,
            aktif = aktif,
            bawaan = bawaan,
            targetPeran = targetPeran?.name.orEmpty(),
            diperbaruiPadaMillis = diperbaruiPadaMillis,
        )

        private fun SkillKantorDto.toDomain(): SkillKantor = SkillKantor(
            id = id,
            nama = nama,
            kategori = runCatching { KategoriSkill.valueOf(kategori) }.getOrDefault(KategoriSkill.UMUM),
            ringkasan = ringkasan,
            instruksi = instruksi,
            aktif = aktif,
            bawaan = bawaan,
            targetPeran = targetPeran.takeIf { it.isNotBlank() }?.let { nama ->
                runCatching { PeranKantor.valueOf(nama) }.getOrNull()
            },
            diperbaruiPadaMillis = diperbaruiPadaMillis,
        )
    }
}
