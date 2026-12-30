package id.skydash.musevault.data.penyimpanan

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.data.keamanan.KriptoCadangan
import id.skydash.musevault.data.keamanan.PenyimpanTerenkripsi
import id.skydash.musevault.data.model.BrankasAkunDto
import id.skydash.musevault.data.model.GlimmerLokalDto
import id.skydash.musevault.data.model.PengaturanDto
import id.skydash.musevault.data.model.WebDavDto
import id.skydash.musevault.data.model.toDomain
import id.skydash.musevault.data.model.toDto
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal
import id.skydash.musevault.domain.model.KonfigurasiWebDav
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import id.skydash.musevault.domain.repository.GudangAkun
import id.skydash.musevault.domain.repository.PengelolaCadangan
import id.skydash.musevault.domain.repository.PengelolaPengaturan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID

class GudangAkunLokal(
    private val penyimpan: PenyimpanTerenkripsi,
    private val pengekstrakCookieAkun: ((AkunMuse) -> String?)? = null,
) : GudangAkun, PengelolaPengaturan, PengelolaCadangan {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }
    private val mutexAkun = Mutex()
    private val mutexPengaturan = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _daftarAkun = MutableStateFlow<List<AkunMuse>>(emptyList())
    private val _pengaturan = MutableStateFlow(PengaturanAplikasi())

    init {
        scope.launch {
            mutexAkun.withLock { muatAkunDariDisk() }
            mutexPengaturan.withLock { muatPengaturanDariDisk() }
        }
    }

    override fun amatiDaftarAkun(): Flow<List<AkunMuse>> = _daftarAkun.asStateFlow()

    override fun amatiPengaturan(): Flow<PengaturanAplikasi> = _pengaturan.asStateFlow()

    override suspend fun ambilSemuaAkun(): Hasil<List<AkunMuse>> = mutexAkun.withLock {
        runCatching {
            val daftar = bacaDaftarMentah()
            _daftarAkun.value = daftar
            daftar
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal membaca brankas akun: ${it.message}")) },
        )
    }

    override suspend fun ambilAkun(idAkun: String): Hasil<AkunMuse> {
        val hasil = ambilSemuaAkun()
        return when (hasil) {
            is Hasil.Gagal -> hasil
            is Hasil.Sukses -> hasil.data.firstOrNull { it.id == idAkun }?.let { Hasil.Sukses(it) }
                ?: Hasil.Gagal(KesalahanAplikasi.TidakDitemukan("Akun tidak ditemukan di brankas."))
        }
    }

    override suspend fun simpanAkun(akun: AkunMuse): Hasil<AkunMuse> = mutexAkun.withLock {
        runCatching {
            val sekarang = System.currentTimeMillis()
            val daftarSaatIni = bacaDaftarMentah().toMutableList()
            val indeksAda = daftarSaatIni.indexOfFirst { it.id == akun.id }
            val akunFinal = if (indeksAda >= 0) {
                val lama = daftarSaatIni[indeksAda]
                val versiCookieBaru = when {
                    akun.cookieSesiMentah.isBlank() -> 0L
                    akun.cookieSesiMentah != lama.cookieSesiMentah -> sekarang
                    lama.cookieSesiVersi > 0L -> lama.cookieSesiVersi
                    else -> sekarang
                }
                akun.copy(
                    cookieSesiVersi = versiCookieBaru,
                    dibuatPadaMillis = if (lama.dibuatPadaMillis > 0L) lama.dibuatPadaMillis else sekarang,
                    terakhirDibukaMillis = lama.terakhirDibukaMillis,
                    jumlahDibuka = lama.jumlahDibuka,
                ).also { daftarSaatIni[indeksAda] = it }
            } else {
                val idBaru = akun.id.ifBlank { UUID.randomUUID().toString() }
                akun.copy(
                    id = idBaru,
                    cookieSesiVersi = if (akun.cookieSesiMentah.isNotBlank()) sekarang else 0L,
                    dibuatPadaMillis = if (akun.dibuatPadaMillis > 0L) akun.dibuatPadaMillis else sekarang,
                ).also { daftarSaatIni.add(0, it) }
            }
            simpanDaftarMentah(daftarSaatIni)
            akunFinal
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menyimpan akun: ${it.message}")) },
        )
    }

    override suspend fun hapusAkun(idAkun: String): Hasil<Unit> = mutexAkun.withLock {
        runCatching {
            val daftarBaru = bacaDaftarMentah().filterNot { it.id == idAkun }
            simpanDaftarMentah(daftarBaru)
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menghapus akun: ${it.message}")) },
        )
    }

    override suspend fun tandaiTerakhirDibuka(idAkun: String, waktuMillis: Long): Hasil<Unit> = mutexAkun.withLock {
        runCatching {
            val daftarBaru = bacaDaftarMentah().map {
                if (it.id == idAkun) {
                    it.copy(terakhirDibukaMillis = waktuMillis, jumlahDibuka = it.jumlahDibuka + 1)
                } else {
                    it
                }
            }
            simpanDaftarMentah(daftarBaru)
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal memperbarui riwayat buka akun.")) },
        )
    }

    override suspend fun urutkanUlangAkun(urutanId: List<String>): Hasil<Unit> = mutexAkun.withLock {
        runCatching {
            val daftarSaatIni = bacaDaftarMentah()
            val daftarBaru = urutkanDaftarAkun(daftarSaatIni, urutanId)
            if (daftarBaru != daftarSaatIni) {
                simpanDaftarMentah(daftarBaru)
            }
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menyimpan urutan akun: ${it.message}")) },
        )
    }

    override suspend fun gantiSemuaAkun(daftarBaru: List<AkunMuse>, gabungDenganYangAda: Boolean): Hasil<Int> =
        mutexAkun.withLock {
            runCatching {
                val hasilGabung = if (gabungDenganYangAda) {
                    val peta = bacaDaftarMentah().associateBy { it.id }.toMutableMap()
                    daftarBaru.forEach { peta[it.id] = it }
                    peta.values.sortedByDescending { it.dibuatPadaMillis }
                } else {
                    daftarBaru
                }
                simpanDaftarMentah(hasilGabung)
                daftarBaru.size
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal memulihkan data cadangan.")) },
            )
        }

    override suspend fun ubahModeTema(modeTema: ModeTema): Hasil<Unit> = mutexPengaturan.withLock {
        runCatching {
            val dtoSaatIni = bacaPengaturanMentah()
            simpanPengaturanMentah(dtoSaatIni.copy(modeTema = modeTema.name))
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal mengubah tema aplikasi.")) },
        )
    }

    override suspend fun ubahNamaPemberiMisi(nama: String): Hasil<Unit> = mutexPengaturan.withLock {
        runCatching {
            val dtoSaatIni = bacaPengaturanMentah()
            simpanPengaturanMentah(dtoSaatIni.copy(namaPemberiMisi = nama.trim().ifBlank { "Boss" }))
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menyimpan nama Boss kantor.")) },
        )
    }

    override suspend fun simpanPengaturanLanjutan(
        autoHandoffKuota: Boolean,
        webdav: KonfigurasiWebDav,
        glimmerLokal: KonfigurasiGlimmerLokal,
        urlRelayLinux: String,
    ): Hasil<Unit> = mutexPengaturan.withLock {
        runCatching {
            val dtoSaatIni = bacaPengaturanMentah()
            simpanPengaturanMentah(
                dtoSaatIni.copy(
                    autoHandoffKuota = autoHandoffKuota,
                    webdav = WebDavDto(
                        aktif = webdav.aktif,
                        urlEndpoint = webdav.urlEndpoint.trim(),
                        namaPengguna = webdav.namaPengguna.trim(),
                        kataSandi = webdav.kataSandi,
                        namaFile = webdav.namaFile.trim().ifBlank { "skymuse_backup.musebak" },
                    ),
                    glimmerLokal = GlimmerLokalDto(
                        aktif = glimmerLokal.aktif,
                        urlBase = glimmerLokal.urlBase.trim().ifBlank { "http://127.0.0.1:8080/v1" },
                        namaModel = glimmerLokal.namaModel.trim().ifBlank { "Muse-Glimmer-1.5-30B" },
                        apiKey = glimmerLokal.apiKey,
                        gunakanDiKantor = glimmerLokal.gunakanDiKantor,
                    ),
                    urlRelayLinux = urlRelayLinux.trim(),
                ),
            )
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menyimpan konfigurasi lanjutan.")) },
        )
    }

    override suspend fun aturPinBaru(pin: String): Hasil<Unit> = mutexPengaturan.withLock {
        runCatching {
            val dtoSaatIni = bacaPengaturanMentah()
            val salt = KriptoCadangan.buatSaltPin()
            val hash = KriptoCadangan.hitungHashPin(pin, salt)
            simpanPengaturanMentah(dtoSaatIni.copy(pinHash = hash, pinSalt = salt))
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Keamanan("Gagal menyimpan PIN privasi.")) },
        )
    }

    override suspend fun verifikasiPin(pin: String): Hasil<Boolean> = mutexPengaturan.withLock {
        runCatching {
            val dtoSaatIni = bacaPengaturanMentah()
            val hashTersimpan = dtoSaatIni.pinHash
            val saltTersimpan = dtoSaatIni.pinSalt
            if (hashTersimpan.isNullOrBlank() || saltTersimpan.isNullOrBlank()) {
                true
            } else {
                val hashInput = KriptoCadangan.hitungHashPin(pin, saltTersimpan)
                MessageDigest.isEqual(
                    hashTersimpan.toByteArray(Charsets.UTF_8),
                    hashInput.toByteArray(Charsets.UTF_8),
                )
            }
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Keamanan("Gagal memverifikasi PIN.")) },
        )
    }

    override suspend fun hapusPin(): Hasil<Unit> = mutexPengaturan.withLock {
        runCatching {
            val dtoSaatIni = bacaPengaturanMentah()
            simpanPengaturanMentah(dtoSaatIni.copy(pinHash = null, pinSalt = null))
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Keamanan("Gagal menonaktifkan PIN.")) },
        )
    }

    override suspend fun eksporTerenkripsi(kataSandi: String): Hasil<ByteArray> = runCatching {
        val daftar = when (val ambil = ambilSemuaAkun()) {
            is Hasil.Sukses -> ambil.data
            is Hasil.Gagal -> return Hasil.Gagal(ambil.kesalahan)
        }
        val sekarang = System.currentTimeMillis()
        val daftarDiperkaya = daftar.map { akun ->
            val cookieLive = pengekstrakCookieAkun?.invoke(akun)?.takeIf { it.isNotBlank() }
            if (cookieLive != null) {
                akun.copy(
                    cookieSesiMentah = cookieLive,
                    cookieSesiVersi = maxOf(akun.cookieSesiVersi + 1L, sekarang),
                )
            } else {
                akun
            }
        }
        val dto = BrankasAkunDto(daftarAkun = daftarDiperkaya.map { it.toDto() })
        val teksJson = json.encodeToString(dto)
        KriptoCadangan.enkripsiPayload(teksJson, kataSandi)
    }.fold(
        onSuccess = { Hasil.Sukses(it) },
        onFailure = { Hasil.Gagal(KesalahanAplikasi.Keamanan("Gagal mengenkripsi cadangan: ${it.message}")) },
    )

    override suspend fun imporTerenkripsi(
        dataTerenkripsi: ByteArray,
        kataSandi: String,
        gabungDenganYangAda: Boolean,
    ): Hasil<Int> {
        val teksJson = runCatching {
            KriptoCadangan.dekripsiPayload(dataTerenkripsi, kataSandi)
        }.getOrElse {
            return Hasil.Gagal(KesalahanAplikasi.Keamanan("Kata sandi salah atau file cadangan rusak."))
        }

        val daftarImpor = runCatching {
            json.decodeFromString<BrankasAkunDto>(teksJson).daftarAkun.map { it.toDomain() }
        }.getOrElse {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Isi file cadangan tidak sesuai format."))
        }

        return gantiSemuaAkun(daftarImpor, gabungDenganYangAda)
    }

    private suspend fun muatAkunDariDisk() {
        runCatching {
            _daftarAkun.value = bacaDaftarMentah()
        }
    }

    private suspend fun muatPengaturanDariDisk() {
        runCatching {
            _pengaturan.value = bacaPengaturanMentah().toDomain()
        }
    }

    private suspend fun bacaDaftarMentah(): List<AkunMuse> {
        val teks = penyimpan.bacaTeks(NAMA_FILE_AKUN) ?: return emptyList()
        return json.decodeFromString<BrankasAkunDto>(teks).daftarAkun.map { it.toDomain() }
    }

    private suspend fun simpanDaftarMentah(daftar: List<AkunMuse>) {
        val dto = BrankasAkunDto(daftarAkun = daftar.map { it.toDto() })
        penyimpan.tulisTeks(NAMA_FILE_AKUN, json.encodeToString(dto))
        _daftarAkun.value = daftar
    }

    private suspend fun bacaPengaturanMentah(): PengaturanDto {
        val teks = penyimpan.bacaTeks(NAMA_FILE_PENGATURAN) ?: return PengaturanDto()
        return json.decodeFromString<PengaturanDto>(teks)
    }

    private suspend fun simpanPengaturanMentah(dto: PengaturanDto) {
        penyimpan.tulisTeks(NAMA_FILE_PENGATURAN, json.encodeToString(dto))
        _pengaturan.value = dto.toDomain()
    }

    companion object {
        private const val NAMA_FILE_AKUN = "akun_muse.enc"
        private const val NAMA_FILE_PENGATURAN = "pengaturan.enc"

        internal fun urutkanDaftarAkun(
            daftarSaatIni: List<AkunMuse>,
            urutanId: List<String>,
        ): List<AkunMuse> {
            if (daftarSaatIni.size <= 1 || urutanId.isEmpty()) return daftarSaatIni
            val peta = daftarSaatIni.associateBy { it.id }
            val urutanValid = urutanId.asSequence().filter { it in peta }.distinct().toList()
            if (urutanValid.size <= 1) return daftarSaatIni
            val setDipindah = urutanValid.toHashSet()
            var kursor = 0
            return daftarSaatIni.map { akun ->
                if (akun.id in setDipindah && kursor < urutanValid.size) {
                    peta.getValue(urutanValid[kursor++])
                } else {
                    akun
                }
            }
        }
    }
}
