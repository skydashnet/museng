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
        dalamKunciLintasProses {
            val sekarang = System.currentTimeMillis()
            val prosesAktif = ambilProsesSlotBerjalan()
            val daftarSlot = rekonsiliasiDaftarSlot(prosesAktif, bacaPetaSlotMentah(), sekarang)
            simpanPetaSlotMentah(daftarSlot)
            val petaLive = hitungStatusLive(daftarSlot, prosesAktif)
            _sesiAktif.value = petaLive
            petaLive
        }
    }

    override suspend fun bukaSesiAkun(idAkun: String): Hasil<Int> = mutex.withLock {
        runCatching {
            dalamKunciLintasProses {
                val sekarang = System.currentTimeMillis()
                var prosesAktif = ambilProsesSlotBerjalan()
                val daftarSlot = rekonsiliasiDaftarSlot(prosesAktif, bacaPetaSlotMentah(), sekarang).toMutableList()

                val sudahAda = daftarSlot.firstOrNull { it.idAkun == idAkun }
                if (sudahAda != null) {
                    val diperbarui = daftarSlot.map {
                        if (it.indeksSlot == sudahAda.indeksSlot) it.copy(dibukaPadaMillis = sekarang) else it
                    }
                    simpanPetaSlotMentah(diperbarui)
                    _sesiAktif.value = hitungStatusLive(diperbarui, prosesAktif)
                    return@dalamKunciLintasProses sudahAda.indeksSlot
                }

                val slotTerpakai = daftarSlot.map { it.indeksSlot }.toSet()
                val slotRumah = (idAkun.hashCode() and 0x7fffffff) % KonstantaMuse.JUMLAH_SLOT_PROSES
                val kandidatBebas = (0 until KonstantaMuse.JUMLAH_SLOT_PROSES).filter {
                    it !in slotTerpakai && !prosesAktif.containsKey(it)
                }

                val slotDipilih = when {
                    slotRumah in kandidatBebas -> slotRumah
                    kandidatBebas.isNotEmpty() -> kandidatBebas.first()
                    else -> {
                        val orphan = (0 until KonstantaMuse.JUMLAH_SLOT_PROSES).firstOrNull {
                            it !in slotTerpakai && prosesAktif.containsKey(it)
                        }
                        if (orphan != null) {
                            matikanProsesSlotDanTunggu(orphan, prosesAktif[orphan]?.pid)
                            prosesAktif = ambilProsesSlotBerjalan()
                            orphan
                        } else {
                            // Semua slot penuh: bebaskan proses paling lama agar WebView baru tidak tabrakan.
                            val terlama = daftarSlot.minByOrNull { it.dibukaPadaMillis }
                                ?: error("Tidak ada slot tersedia")
                            matikanProsesSlotDanTunggu(terlama.indeksSlot, prosesAktif[terlama.indeksSlot]?.pid)
                            prosesAktif = ambilProsesSlotBerjalan()
                            daftarSlot.removeAll { it.indeksSlot == terlama.indeksSlot }
                            terlama.indeksSlot
                        }
                    }
                }

                daftarSlot.add(
                    PenugasanSlotDto(
                        indeksSlot = slotDipilih,
                        idAkun = idAkun,
                        dibukaPadaMillis = sekarang,
                    ),
                )
                simpanPetaSlotMentah(daftarSlot)
                _sesiAktif.value = hitungStatusLive(daftarSlot, prosesAktif)
                slotDipilih
            }
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal mengalokasikan slot sesi: ${it.message}")) },
        )
    }

    override suspend fun tidurkanSesiAkun(idAkun: String): Hasil<Unit> = mutex.withLock {
        runCatching {
            dalamKunciLintasProses {
                val sekarang = System.currentTimeMillis()
                val prosesAktif = ambilProsesSlotBerjalan()
                val daftarSlot = rekonsiliasiDaftarSlot(prosesAktif, bacaPetaSlotMentah(), sekarang)
                val targetSlots = daftarSlot.filter { it.idAkun == idAkun }.map { it.indeksSlot }.toMutableSet()
                prosesAktif.forEach { (slot, proc) ->
                    val pemilik = bacaPemilikSlot(slot)
                    if (pemilik != null && pemilik.first == proc.pid && pemilik.second == idAkun) {
                        targetSlots.add(slot)
                    }
                }
                for (slot in targetSlots) {
                    matikanProsesSlotDanTunggu(slot, prosesAktif[slot]?.pid)
                }
                val sisa = daftarSlot.filterNot { it.idAkun == idAkun || it.indeksSlot in targetSlots }
                simpanPetaSlotMentah(sisa)
                _sesiAktif.value = hitungStatusLive(sisa, ambilProsesSlotBerjalan())
            }
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menidurkan sesi akun.")) },
        )
    }

    override suspend fun tidurkanSemuaSesi(): Hasil<Int> = mutex.withLock {
        runCatching {
            dalamKunciLintasProses {
                val prosesAktif = ambilProsesSlotBerjalan()
                var jumlah = 0
                prosesAktif.forEach { (slot, info) ->
                    matikanProsesSlotDanTunggu(slot, info.pid)
                    jumlah++
                }
                for (slot in 0 until KonstantaMuse.JUMLAH_SLOT_PROSES) {
                    hapusPemilikSlot(slot)
                }
                simpanPetaSlotMentah(emptyList())
                _sesiAktif.value = emptyMap()
                jumlah
            }
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal menidurkan seluruh sesi.")) },
        )
    }

    override suspend fun resetCookieAkun(idAkun: String): Hasil<Unit> = mutex.withLock {
        runCatching {
            dalamKunciLintasProses {
                val sekarang = System.currentTimeMillis()
                val prosesAktif = ambilProsesSlotBerjalan()
                val daftarSlot = rekonsiliasiDaftarSlot(prosesAktif, bacaPetaSlotMentah(), sekarang)
                val target = daftarSlot.firstOrNull { it.idAkun == idAkun }
                if (target != null) {
                    matikanProsesSlotDanTunggu(target.indeksSlot, prosesAktif[target.indeksSlot]?.pid)
                }
                val sisa = daftarSlot.filterNot { it.idAkun == idAkun }
                simpanPetaSlotMentah(sisa)
                val suffix = KonstantaMuse.buatSuffixDirektori(idAkun)
                File(context.dataDir, "app_webview_$suffix").deleteRecursively()
                File(context.cacheDir, "WebView/$suffix").deleteRecursively()
                File(direktoriSesi, "cookie_sync_$suffix.txt").delete()
                _sesiAktif.value = hitungStatusLive(sisa, ambilProsesSlotBerjalan())
            }
        }.fold(
            onSuccess = { Hasil.Sukses(Unit) },
            onFailure = { Hasil.Gagal(KesalahanAplikasi.Penyimpanan("Gagal mereset cookie sesi: ${it.message}")) },
        )
    }

    private suspend fun <T> dalamKunciLintasProses(blok: () -> T): T = withContext(Dispatchers.IO) {
        val berkasKunci = File(direktoriSesi, NAMA_FILE_LOCK_TX)
        RandomAccessFile(berkasKunci, "rw").use { raf ->
            raf.channel.lock().use {
                blok()
            }
        }
    }

    private fun matikanProsesSlotDanTunggu(indeksSlot: Int, pid: Int?) {
        hapusPemilikSlot(indeksSlot)
        if (pid == null) return
        Process.killProcess(pid)
        repeat(6) {
            runCatching { Thread.sleep(80L) }
            val masihAda = ambilProsesSlotBerjalan()[indeksSlot]?.pid == pid
            if (!masihAda) return
        }
    }

    private fun rekonsiliasiDaftarSlot(
        prosesAktif: Map<Int, ActivityManager.RunningAppProcessInfo>,
        daftarJson: List<PenugasanSlotDto>,
        sekarang: Long,
    ): List<PenugasanSlotDto> {
        val peta = LinkedHashMap<Int, PenugasanSlotDto>()
        daftarJson.forEach { entri ->
            val hidup = prosesAktif.containsKey(entri.indeksSlot)
            val baruDibuka = (sekarang - entri.dibukaPadaMillis) in 0L..MASA_TENANG_BOOT_MS
            if (hidup || baruDibuka) {
                peta[entri.indeksSlot] = entri
            } else {
                hapusPemilikSlot(entri.indeksSlot)
            }
        }

        // File pemilik per-PID adalah sumber kebenaran jika ada proses :sesi_N hidup di luar JSON.
        prosesAktif.forEach { (slot, info) ->
            val pemilik = bacaPemilikSlot(slot)
            if (pemilik != null && pemilik.first == info.pid && pemilik.second.isNotBlank()) {
                val idNyata = pemilik.second
                val konflikLain = peta.values.filter { it.idAkun == idNyata && it.indeksSlot != slot }
                konflikLain.forEach { peta.remove(it.indeksSlot) }
                peta[slot] = PenugasanSlotDto(
                    indeksSlot = slot,
                    idAkun = idNyata,
                    dibukaPadaMillis = peta[slot]?.dibukaPadaMillis ?: sekarang,
                )
            }
        }
        return peta.values.toList()
    }

    private fun bacaPemilikSlot(indeksSlot: Int): Pair<Int, String>? {
        val berkas = File(direktoriSesi, "slot_owner_$indeksSlot.txt")
        if (!berkas.exists()) return null
        val bagian = runCatching { berkas.readText().trim().split("|", limit = 2) }.getOrNull() ?: return null
        if (bagian.size != 2) return null
        val pid = bagian[0].toIntOrNull() ?: return null
        val idAkun = bagian[1].trim()
        return if (idAkun.isNotBlank()) pid to idAkun else null
    }

    private fun hapusPemilikSlot(indeksSlot: Int) {
        runCatching { File(direktoriSesi, "slot_owner_$indeksSlot.txt").delete() }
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

    private fun bacaPetaSlotMentah(): List<PenugasanSlotDto> {
        val berkas = File(direktoriSesi, NAMA_FILE_SLOT)
        if (!berkas.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<PetaSlotDto>(berkas.readText()).daftarSlot
        }.getOrDefault(emptyList())
    }

    private fun simpanPetaSlotMentah(daftar: List<PenugasanSlotDto>) {
        val berkas = File(direktoriSesi, NAMA_FILE_SLOT)
        val tmp = File(direktoriSesi, "$NAMA_FILE_SLOT.tmp")
        val teks = json.encodeToString(PetaSlotDto(daftarSlot = daftar))
        tmp.writeText(teks)
        if (!tmp.renameTo(berkas)) {
            berkas.writeText(teks)
            tmp.delete()
        }
    }

    companion object {
        private const val NAMA_FILE_SLOT = "slot_sesi.json"
        private const val NAMA_FILE_LOCK_TX = "slot_sesi_tx.lock"
        private const val MASA_TENANG_BOOT_MS = 15_000L
    }
}
