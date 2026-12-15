package id.skydash.musevault.data.sesi

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.data.model.PenugasanSlotDto
import id.skydash.musevault.data.model.PetaSlotDto
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.domain.repository.PengelolaSesiProses
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.RandomAccessFile

class PelacakProsesSesi(
    private val context: Context,
) : PengelolaSesiProses {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val _sesiAktif = MutableStateFlow<Map<String, StatusSesiAktif>>(emptyMap())

    private val direktoriSesi: File by lazy {
        File(context.filesDir, "brankas").apply { mkdirs() }
    }

    override fun amatiSesiAktif(): Flow<Map<String, StatusSesiAktif>> = _sesiAktif.asStateFlow()

    override suspend fun segarkanStatusProses(): Map<String, StatusSesiAktif> = mutex.withLock {
        val petaLive = hitungStatusLive()
        _sesiAktif.value = petaLive
        petaLive
    }

    override suspend fun bukaSesiAkun(idAkun: String): Hasil<Int> = mutex.withLock {
        runCatching {
            val prosesAktif = ambilProsesSlotBerjalan()
            val daftarSlot = bacaPetaSlot().filter { prosesAktif.containsKey(it.indeksSlot) }.toMutableList()

            val sudahAda = daftarSlot.firstOrNull { it.idAkun == idAkun }
            if (sudahAda != null) {
                val diperbarui = daftarSlot.map {
                    if (it.indeksSlot == sudahAda.indeksSlot) it.copy(dibukaPadaMillis = System.currentTimeMillis()) else it
                }
                simpanPetaSlot(diperbarui)
                _sesiAktif.value = hitungStatusLive(diperbarui, prosesAktif)
                return@runCatching sudahAda.indeksSlot
            }

            val slotTerpakai = daftarSlot.map { it.indeksSlot }.toSet()
            val slotKosong = (0 until KonstantaMuse.JUMLAH_SLOT_PROSES).firstOrNull { it !in slotTerpakai }

            val slotDipilih = if (slotKosong != null) {
                slotKosong
            } else {
                // Jika semua 10 slot penuh, matikan proses paling lama agar direktori WebView baru bisa diinisialisasi bersih.
                val terlama = daftarSlot.minByOrNull { it.dibukaPadaMillis }
                    ?: error("Tidak ada slot tersedia")
                prosesAktif[terlama.indeksSlot]?.let {
                    Process.killProcess(it.pid)
                    delay(150)
                }
                daftarSlot.removeAll { it.indeksSlot == terlama.indeksSlot }
                terlama.indeksSlot
            }

            daftarSlot.add(
                PenugasanSlotDto(
                    indeksSlot = slotDipilih,
                    idAkun = idAkun,
                    dibukaPadaMillis = System.currentTimeMillis(),
                ),
            )
            simpanPetaSlot(daftarSlot)
            _sesiAktif.value = hitungStatusLive(daftarSlot, prosesAktif)
            slotDipilih
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal mengalokasikan slot sesi: ${it.message}")) },
        )
    }

    override suspend fun tidurkanSesiAkun(idAkun: String): Hasil<Unit> = mutex.withLock {
        runCatching {
            val prosesAktif = ambilProsesSlotBerjalan()
            val daftarSlot = bacaPetaSlot()
            val target = daftarSlot.firstOrNull { it.idAkun == idAkun }
            if (target != null) {
                prosesAktif[target.indeksSlot]?.let {
                    Process.killProcess(it.pid)
                    delay(120)
                }
            }
            val sisa = daftarSlot.filterNot { it.idAkun == idAkun }
            simpanPetaSlot(sisa)
            _sesiAktif.value = hitungStatusLive(sisa, ambilProsesSlotBerjalan())
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menidurkan sesi akun.")) },
        )
    }

    override suspend fun tidurkanSemuaSesi(): Hasil<Int> = mutex.withLock {
        runCatching {
            val prosesAktif = ambilProsesSlotBerjalan()
            var jumlah = 0
            prosesAktif.values.forEach { info ->
                Process.killProcess(info.pid)
                jumlah++
            }
            simpanPetaSlot(emptyList())
            _sesiAktif.value = emptyMap()
            jumlah
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menidurkan seluruh sesi.")) },
        )
    }

    override suspend fun resetCookieAkun(idAkun: String): Hasil<Unit> = mutex.withLock {
        runCatching {
            val prosesAktif = ambilProsesSlotBerjalan()
            val daftarSlot = bacaPetaSlot()
            val target = daftarSlot.firstOrNull { it.idAkun == idAkun }
            if (target != null) {
                prosesAktif[target.indeksSlot]?.let { Process.killProcess(it.pid) }
                simpanPetaSlot(daftarSlot.filterNot { it.idAkun == idAkun })
            }
            val suffix = KonstantaMuse.buatSuffixDirektori(idAkun)
            withContext(Dispatchers.IO) {
                File(context.dataDir, "app_webview_$suffix").deleteRecursively()
                File(context.cacheDir, "WebView/$suffix").deleteRecursively()
                File(direktoriSesi, "cookie_sync_$suffix.txt").delete()
            }
            _sesiAktif.value = hitungStatusLive(bacaPetaSlot(), ambilProsesSlotBerjalan())
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal mereset cookie sesi: ${it.message}")) },
        )
    }

    private suspend fun hitungStatusLive(): Map<String, StatusSesiAktif> {
        val prosesAktif = ambilProsesSlotBerjalan()
        val daftarSlot = bacaPetaSlot().filter { prosesAktif.containsKey(it.indeksSlot) }
        simpanPetaSlot(daftarSlot)
        return hitungStatusLive(daftarSlot, prosesAktif)
    }

    private fun hitungStatusLive(
        daftarSlot: List<PenugasanSlotDto>,
        prosesAktif: Map<Int, ActivityManager.RunningAppProcessInfo>,
    ): Map<String, StatusSesiAktif> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val hasil = LinkedHashMap<String, StatusSesiAktif>()
        daftarSlot.forEach { slot ->
            val infoProses = prosesAktif[slot.indeksSlot] ?: return@forEach
            val memMb = runCatching {
                val infos = am?.getProcessMemoryInfo(intArrayOf(infoProses.pid))
                val pssKb = infos?.firstOrNull()?.totalPss ?: 0
                if (pssKb > 0) pssKb / 1024f else 0f
            }.getOrDefault(0f)
            hasil[slot.idAkun] = StatusSesiAktif(
                idAkun = slot.idAkun,
                indeksSlot = slot.indeksSlot,
                pid = infoProses.pid,
                namaProses = infoProses.processName,
                dibukaPadaMillis = slot.dibukaPadaMillis,
                ramPssMb = memMb,
            )
        }
        return hasil
    }

    private fun ambilProsesSlotBerjalan(): Map<Int, ActivityManager.RunningAppProcessInfo> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return emptyMap()
        val prefix = "${context.packageName}:sesi_"
        val peta = HashMap<Int, ActivityManager.RunningAppProcessInfo>()
        am.runningAppProcesses.orEmpty().forEach { proc ->
            if (proc.processName.startsWith(prefix)) {
                val indeks = proc.processName.removePrefix(prefix).toIntOrNull()
                if (indeks != null && indeks in 0 until KonstantaMuse.JUMLAH_SLOT_PROSES) {
                    peta[indeks] = proc
                }
            }
        }
        return peta
    }

    private suspend fun bacaPetaSlot(): List<PenugasanSlotDto> = withContext(Dispatchers.IO) {
        val berkas = File(direktoriSesi, NAMA_FILE_SLOT)
        if (!berkas.exists()) return@withContext emptyList()
        val berkasKunci = File(direktoriSesi, "$NAMA_FILE_SLOT.lock")
        RandomAccessFile(berkasKunci, "rw").use { raf ->
            raf.channel.lock(0L, Long.MAX_VALUE, true).use {
                runCatching {
                    json.decodeFromString<PetaSlotDto>(berkas.readText()).daftarSlot
                }.getOrDefault(emptyList())
            }
        }
    }

    private suspend fun simpanPetaSlot(daftar: List<PenugasanSlotDto>) = withContext(Dispatchers.IO) {
        val berkas = File(direktoriSesi, NAMA_FILE_SLOT)
        val berkasKunci = File(direktoriSesi, "$NAMA_FILE_SLOT.lock")
        val teks = json.encodeToString(PetaSlotDto(daftarSlot = daftar))
        RandomAccessFile(berkasKunci, "rw").use { raf ->
            raf.channel.lock().use {
                berkas.writeText(teks)
            }
        }
    }

    companion object {
        private const val NAMA_FILE_SLOT = "slot_sesi.json"
    }
}
