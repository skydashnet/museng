package id.skydash.musevault.data.telemetri

import android.content.Context
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PemilihMimeWeb
import id.skydash.musevault.domain.model.CatatanAutoApprove
import id.skydash.musevault.domain.repository.PengelolaLogAutoApprove
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.RandomAccessFile

@Serializable
private data class CatatanAutoApproveDto(
    val idAkun: String,
    val namaAkun: String,
    val labelTombol: String,
    val waktuMillis: Long,
)

/**
 * Menyimpan riwayat klik Auto-Approve dan URL chat Muse terakhir secara atomik agar
 * proses sesi (:sesi_N) dan UI utama (:main) bisa berbagi log tanpa mengunci brankas utama.
 */
class PenyimpanLogAutoApprove(
    private val context: Context,
) : PengelolaLogAutoApprove {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _log = MutableStateFlow<List<CatatanAutoApprove>>(emptyList())

    private val dirBrankas: File by lazy {
        File(context.filesDir, "brankas").apply { mkdirs() }
    }
    private val _statusLatar = MutableStateFlow(apakahLatarAktif())

    init {
        scope.launch {
            segarkanDariDisk()
        }
    }

    override fun amatiLog(): Flow<List<CatatanAutoApprove>> = _log.asStateFlow()

    fun amatiStatusLatar(): StateFlow<Boolean> = _statusLatar.asStateFlow()

    override suspend fun segarkanDariDisk(): List<CatatanAutoApprove> = mutex.withLock {
        val hasil = withContext(Dispatchers.IO) { bacaLogInternal() }
        _log.value = hasil
        _statusLatar.value = apakahLatarAktif()
        hasil
    }

    override suspend fun tambahCatatan(daftar: List<CatatanAutoApprove>) {
        if (daftar.isEmpty()) return
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val gabungan = (bacaLogInternal() + daftar)
                    .sortedBy { it.waktuMillis }
                    .takeLast(MAKS_ENTRI_LOG)
                tulisLogInternal(gabungan)
                _log.value = gabungan
            }
        }
    }

    override suspend fun bersihkanLog() {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                tulisLogInternal(emptyList())
                _log.value = emptyList()
            }
        }
    }

    override fun simpanUrlTerakhirMuse(idAkun: String, url: String?) {
        if (url.isNullOrBlank() || !PemilihMimeWeb.apakahOriginMuseDipercaya(url)) return
        runCatching {
            berkasUrlTerakhir(idAkun).writeText(url.trim().take(512))
        }
    }

    override fun ambilUrlTerakhirMuse(idAkun: String): String {
        val berkas = berkasUrlTerakhir(idAkun)
        if (!berkas.exists()) return ""
        return runCatching { berkas.readText().trim() }.getOrDefault("")
    }

    fun aturLatarAktif(aktif: Boolean) {
        runCatching {
            val f = File(dirBrankas, "auto_approve_bg.flag")
            if (aktif) {
                f.writeText("1")
            } else {
                f.delete()
                File(dirBrankas, NAMA_FILE_DIPANTAU).delete()
            }
        }
        _statusLatar.value = aktif
    }

    fun apakahLatarAktif(): Boolean =
        File(dirBrankas, "auto_approve_bg.flag").exists()

    fun simpanDaftarAkunDipantau(ids: Set<String>) {
        runCatching {
            val berkas = File(dirBrankas, NAMA_FILE_DIPANTAU)
            if (ids.isEmpty()) {
                berkas.delete()
                return@runCatching
            }
            val tmp = File(dirBrankas, "$NAMA_FILE_DIPANTAU.tmp")
            tmp.writeText(ids.joinToString("\n"))
            if (!tmp.renameTo(berkas)) {
                berkas.writeText(ids.joinToString("\n"))
                tmp.delete()
            }
        }
    }

    fun apakahAkunDipantau(idAkun: String): Boolean {
        if (!apakahLatarAktif()) return false
        val berkas = File(dirBrankas, NAMA_FILE_DIPANTAU)
        if (!berkas.exists()) return false
        return runCatching {
            berkas.readLines().any { it.trim() == idAkun }
        }.getOrDefault(false)
    }

    private fun bacaLogInternal(): List<CatatanAutoApprove> {
        val berkas = File(dirBrankas, NAMA_FILE_LOG)
        if (!berkas.exists()) return emptyList()
        val berkasKunci = File(dirBrankas, "$NAMA_FILE_LOG.lock")
        return RandomAccessFile(berkasKunci, "rw").use { raf ->
            raf.channel.lock(0L, Long.MAX_VALUE, true).use {
                val daftarDto = runCatching {
                    json.decodeFromString<List<CatatanAutoApproveDto>>(berkas.readText())
                }.getOrDefault(emptyList())
                daftarDto.map {
                    CatatanAutoApprove(
                        idAkun = it.idAkun,
                        namaAkun = it.namaAkun,
                        labelTombol = it.labelTombol,
                        waktuMillis = it.waktuMillis,
                    )
                }
            }
        }
    }

    private fun tulisLogInternal(daftar: List<CatatanAutoApprove>) {
        val berkas = File(dirBrankas, NAMA_FILE_LOG)
        val berkasKunci = File(dirBrankas, "$NAMA_FILE_LOG.lock")
        val teks = json.encodeToString(
            daftar.map {
                CatatanAutoApproveDto(
                    idAkun = it.idAkun,
                    namaAkun = it.namaAkun,
                    labelTombol = it.labelTombol,
                    waktuMillis = it.waktuMillis,
                )
            },
        )
        RandomAccessFile(berkasKunci, "rw").use { raf ->
            raf.channel.lock().use {
                berkas.writeText(teks)
            }
        }
    }

    private fun berkasUrlTerakhir(idAkun: String): File {
        val suffix = KonstantaMuse.buatSuffixDirektori(idAkun)
        return File(dirBrankas, "url_terakhir_$suffix.txt")
    }

    companion object {
        private const val NAMA_FILE_LOG = "log_auto_approve.json"
        private const val NAMA_FILE_DIPANTAU = "auto_approve_watched.txt"
        private const val MAKS_ENTRI_LOG = 50
    }
}
