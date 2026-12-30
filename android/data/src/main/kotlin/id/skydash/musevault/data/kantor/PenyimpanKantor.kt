package id.skydash.musevault.data.kantor

import id.skydash.musevault.core.ModeKantor
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.data.keamanan.PenyimpanTerenkripsi
import id.skydash.musevault.domain.model.MisiKantor
import id.skydash.musevault.domain.model.PesanKantor
import id.skydash.musevault.domain.model.StatusMisiKantor
import id.skydash.musevault.domain.model.TipePesanKantor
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

@Serializable
internal data class PesanKantorDto(
    val id: String,
    val idMisi: String,
    val pengirimId: String,
    val pengirimAlias: String,
    val peran: String = PeranKantor.UMUM.name,
    val isi: String,
    val ronde: Int = 1,
    val tipe: String = TipePesanKantor.DISKUSI.name,
    val waktuMillis: Long = 0L,
    val gagal: Boolean = false,
    val daftarMediaUrl: List<String> = emptyList(),
)

@Serializable
internal data class MisiKantorDto(
    val id: String,
    val judul: String,
    val brief: String,
    val mode: String = ModeKantor.DISKUSI_BERGILIR.name,
    val jumlahRonde: Int = 2,
    val maksKonkuren: Int = 2,
    val idMandor: String,
    val daftarIdPeserta: List<String> = emptyList(),
    val daftarIdSkill: List<String> = emptyList(),
    val daftarNamaSkill: List<String> = emptyList(),
    val status: String = StatusMisiKantor.SIAP.name,
    val langkahSekarang: String = "",
    val dibuatPadaMillis: Long = 0L,
    val selesaiPadaMillis: Long = 0L,
    val ringkasanAkhir: String = "",
    val daftarPesan: List<PesanKantorDto> = emptyList(),
)

@Serializable
internal data class ArsipKantorDto(
    val daftarMisi: List<MisiKantorDto> = emptyList(),
)

class PenyimpanKantor(
    private val penyimpan: PenyimpanTerenkripsi,
) {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _daftarMisi = MutableStateFlow<List<MisiKantor>>(emptyList())

    init {
        scope.launch {
            muatDariDisk()
        }
    }

    fun amatiSemuaMisi(): Flow<List<MisiKantor>> = _daftarMisi.asStateFlow()

    suspend fun muatDariDisk(): List<MisiKantor> = mutex.withLock {
        val teks = runCatching { penyimpan.bacaTeks(NAMA_BERKAS) }.getOrNull().orEmpty()
        val hasil = if (teks.isBlank()) emptyList() else uraikanDaftar(teks)
        // Misi yang sempat terputus paksa saat proses dimatikan ditandai dibatalkan agar state konsisten.
        val dirapikan = hasil.map { misi ->
            if (misi.status == StatusMisiKantor.BERJALAN) {
                misi.copy(
                    status = StatusMisiKantor.DIBATALKAN,
                    langkahSekarang = "Dihentikan karena aplikasi ditutup",
                )
            } else {
                misi
            }
        }
        _daftarMisi.value = dirapikan
        dirapikan
    }

    suspend fun simpanMisi(misi: MisiKantor) {
        mutex.withLock {
            val sekarang = _daftarMisi.value.toMutableList()
            val indeks = sekarang.indexOfFirst { it.id == misi.id }
            if (indeks >= 0) {
                sekarang[indeks] = misi
            } else {
                sekarang.add(0, misi)
            }
            val terbatas = sekarang.take(MAKS_MISI_TERSIMPAN)
            _daftarMisi.value = terbatas
            runCatching {
                penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(terbatas))
            }
        }
    }

    suspend fun tambahPesan(idMisi: String, pesan: PesanKantor, langkahBaru: String? = null) {
        mutex.withLock {
            val sekarang = _daftarMisi.value.toMutableList()
            val indeks = sekarang.indexOfFirst { it.id == idMisi }
            if (indeks < 0) return
            val lama = sekarang[indeks]
            val baru = lama.copy(
                langkahSekarang = langkahBaru ?: lama.langkahSekarang,
                daftarPesan = lama.daftarPesan + pesan,
            )
            sekarang[indeks] = baru
            _daftarMisi.value = sekarang
            runCatching {
                penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(sekarang))
            }
        }
    }

    suspend fun hapusMisi(idMisi: String) {
        mutex.withLock {
            val sisa = _daftarMisi.value.filterNot { it.id == idMisi }
            _daftarMisi.value = sisa
            runCatching {
                penyimpan.tulisTeks(NAMA_BERKAS, kodekanDaftar(sisa))
            }
        }
    }

    companion object {
        private const val NAMA_BERKAS = "kantor_misi.bin"
        private const val MAKS_MISI_TERSIMPAN = 25

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = false
        }

        internal fun kodekanDaftar(daftar: List<MisiKantor>): String {
            val dto = ArsipKantorDto(daftarMisi = daftar.take(MAKS_MISI_TERSIMPAN).map { it.toDto() })
            return json.encodeToString(dto)
        }

        internal fun uraikanDaftar(teks: String): List<MisiKantor> {
            return runCatching {
                json.decodeFromString<ArsipKantorDto>(teks).daftarMisi.map { it.toDomain() }
            }.getOrDefault(emptyList())
        }

        private fun MisiKantor.toDto(): MisiKantorDto = MisiKantorDto(
            id = id,
            judul = judul,
            brief = brief,
            mode = mode.name,
            jumlahRonde = jumlahRonde,
            maksKonkuren = maksKonkuren,
            idMandor = idMandor,
            daftarIdPeserta = daftarIdPeserta,
            daftarIdSkill = daftarIdSkill,
            daftarNamaSkill = daftarNamaSkill,
            status = status.name,
            langkahSekarang = langkahSekarang,
            dibuatPadaMillis = dibuatPadaMillis,
            selesaiPadaMillis = selesaiPadaMillis,
            ringkasanAkhir = ringkasanAkhir,
            daftarPesan = daftarPesan.map { it.toDto() },
        )

        private fun PesanKantor.toDto(): PesanKantorDto = PesanKantorDto(
            id = id,
            idMisi = idMisi,
            pengirimId = pengirimId,
            pengirimAlias = pengirimAlias,
            peran = peran.name,
            isi = isi,
            ronde = ronde,
            tipe = tipe.name,
            waktuMillis = waktuMillis,
            gagal = gagal,
            daftarMediaUrl = daftarMediaUrl,
        )

        private fun MisiKantorDto.toDomain(): MisiKantor = MisiKantor(
            id = id,
            judul = judul,
            brief = brief,
            mode = runCatching { ModeKantor.valueOf(mode) }.getOrDefault(ModeKantor.DISKUSI_BERGILIR),
            jumlahRonde = if (jumlahRonde <= 0) 0 else jumlahRonde.coerceIn(1, 3),
            maksKonkuren = maksKonkuren.coerceIn(1, 2),
            idMandor = idMandor,
            daftarIdPeserta = daftarIdPeserta,
            daftarIdSkill = daftarIdSkill,
            daftarNamaSkill = daftarNamaSkill,
            status = runCatching { StatusMisiKantor.valueOf(status) }.getOrDefault(StatusMisiKantor.SELESAI),
            langkahSekarang = langkahSekarang,
            dibuatPadaMillis = dibuatPadaMillis,
            selesaiPadaMillis = selesaiPadaMillis,
            ringkasanAkhir = ringkasanAkhir,
            daftarPesan = daftarPesan.map { it.toDomain() },
        )

        private fun PesanKantorDto.toDomain(): PesanKantor = PesanKantor(
            id = id,
            idMisi = idMisi,
            pengirimId = pengirimId,
            pengirimAlias = pengirimAlias,
            peran = runCatching { PeranKantor.valueOf(peran) }.getOrDefault(PeranKantor.UMUM),
            isi = isi,
            ronde = ronde,
            tipe = runCatching { TipePesanKantor.valueOf(tipe) }.getOrDefault(TipePesanKantor.DISKUSI),
            waktuMillis = waktuMillis,
            gagal = gagal,
            daftarMediaUrl = daftarMediaUrl,
        )
    }
}
