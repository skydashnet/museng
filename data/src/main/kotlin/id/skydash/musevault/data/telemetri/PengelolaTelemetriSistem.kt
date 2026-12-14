package id.skydash.musevault.data.telemetri

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import id.skydash.musevault.domain.model.AktivitasHarian
import id.skydash.musevault.domain.model.TelemetriSistem
import id.skydash.musevault.domain.repository.PengelolaTelemetri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Serializable
private data class RiwayatHarianDto(
    val hitunganPerTanggal: Map<String, Int> = emptyMap(),
)

class PengelolaTelemetriSistem(
    private val context: Context,
) : PengelolaTelemetri {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _riwayat7Hari = MutableStateFlow<List<AktivitasHarian>>(bangunDaftar7Hari(emptyMap()))

    private val berkasRiwayat: File by lazy {
        File(context.filesDir, "brankas").apply { mkdirs() }.let { File(it, "riwayat_harian.json") }
    }

    init {
        scope.launch {
            muatRiwayat()
        }
    }

    override fun amatiRiwayat7Hari(): Flow<List<AktivitasHarian>> = _riwayat7Hari.asStateFlow()

    override suspend fun catatPembukaanSesi() {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val peta = bacaPetaMentah().toMutableMap()
                val hariIni = LocalDate.now().toString()
                peta[hariIni] = (peta[hariIni] ?: 0) + 1

                val batasTanggal = LocalDate.now().minusDays(14).toString()
                val terpotong = peta.filterKeys { it >= batasTanggal }
                runCatching {
                    berkasRiwayat.writeText(json.encodeToString(RiwayatHarianDto(terpotong)))
                }
                _riwayat7Hari.value = bangunDaftar7Hari(terpotong)
            }
        }
    }

    override suspend fun ukurTelemetriDanPing(): TelemetriSistem = withContext(Dispatchers.IO) {
        val mulai = System.currentTimeMillis()
        val (terhubung, latensi) = runCatching {
            Socket().use { soket ->
                soket.connect(InetSocketAddress("muse.ai", 443), 4_000)
            }
            true to (System.currentTimeMillis() - mulai)
        }.getOrElse {
            false to null
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val infoMemori = ActivityManager.MemoryInfo()
        var persenRam = 0
        if (am != null) {
            am.getMemoryInfo(infoMemori)
            if (infoMemori.totalMem > 0L) {
                val terpakai = infoMemori.totalMem - infoMemori.availMem
                persenRam = ((terpakai * 100L) / infoMemori.totalMem).toInt().coerceIn(0, 100)
            }
        }

        val debugMem = Debug.MemoryInfo()
        Debug.getMemoryInfo(debugMem)
        val pssMb = debugMem.totalPss / 1024f

        val runtime = Runtime.getRuntime()
        val heapPakaiMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()
        val heapMaksMb = (runtime.maxMemory() / (1024L * 1024L)).toInt()

        val jam = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

        TelemetriSistem(
            latensiMuseMs = latensi,
            terhubungKeMuse = terhubung,
            terakhirDicekJam = jam,
            persenRamPerangkat = persenRam,
            ramTerpakaiAppMb = pssMb,
            ramHeapAppMb = heapPakaiMb,
            ramHeapMaksMb = heapMaksMb,
        )
    }

    private suspend fun muatRiwayat() {
        mutex.withLock {
            val peta = bacaPetaMentah()
            _riwayat7Hari.value = bangunDaftar7Hari(peta)
        }
    }

    private fun bacaPetaMentah(): Map<String, Int> {
        if (!berkasRiwayat.exists()) return emptyMap()
        return runCatching {
            json.decodeFromString<RiwayatHarianDto>(berkasRiwayat.readText()).hitunganPerTanggal
        }.getOrDefault(emptyMap())
    }

    private fun bangunDaftar7Hari(peta: Map<String, Int>): List<AktivitasHarian> {
        val hariIni = LocalDate.now()
        return (6 downTo 0).map { mundur ->
            val tanggal = hariIni.minusDays(mundur.toLong())
            val iso = tanggal.toString()
            AktivitasHarian(
                tanggalIso = iso,
                labelHari = namaHariPendek(tanggal.dayOfWeek),
                jumlahSesi = peta[iso] ?: 0,
            )
        }
    }

    private fun namaHariPendek(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Sen"
        DayOfWeek.TUESDAY -> "Sel"
        DayOfWeek.WEDNESDAY -> "Rab"
        DayOfWeek.THURSDAY -> "Kam"
        DayOfWeek.FRIDAY -> "Jum"
        DayOfWeek.SATURDAY -> "Sab"
        DayOfWeek.SUNDAY -> "Min"
    }
}
