package id.skydash.musevault.data.telemetri

import android.content.Context
import id.skydash.musevault.core.BarisTrenKuota
import id.skydash.musevault.core.FiturMuse
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PemformatKuotaToken
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.SnapshotKuotaHarian
import id.skydash.musevault.domain.repository.PengelolaResourceMuse
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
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

@Serializable
private data class ResourceMuseDto(
    val idAkun: String,
    val pathAvatarLokal: String = "",
    val urlAvatarAsal: String = "",
    val idVm: String = "",
    val tipeVm: String = "",
    val statusVm: String = "",
    val labelPlan: String = "",
    val nilaiKuotaPlan: String = "",
    val persenKuotaMingguan: Int? = null,
    val infoResetMingguan: String = "",
    val labelEkstra: String = "",
    val infoKuotaEkstra: String = "",
    val persenKuotaEkstra: Int? = null,
    val totalTokenEkstra: String = "",
    val sisaTokenEkstra: String = "",
    val statusAuth: String = "",
    val sinkronPadaMillis: Long = 0L,
    val limitVideoAktif: Boolean = false,
    val infoLimitVideo: String = "",
    val jumlahTugasTerjadwal: Int = 0,
    val daftarKonektorTerdeteksi: List<String> = emptyList(),
    val izinTerdeteksi: String = "",
    val interestsIklanAktif: Boolean? = null,
    val mediaTerakhirUrl: String = "",
)

@Serializable
private data class TrenKuotaDto(
    val daftar: List<SnapshotKuotaDto> = emptyList(),
)

@Serializable
private data class SnapshotKuotaDto(
    val tanggalIso: String = "",
    val idAkun: String = "",
    val namaAkun: String = "",
    val persenMingguan: Int = -1,
    val persenEkstraSisa: Int = -1,
    val sisaTokenTeks: String = "",
    val limitVideoAktif: Boolean = false,
)

/**
 * Menyimpan cache metadata VM, kuota, dan file avatar lokal per akun secara terisolasi agar
 * proses sesi (:sesi_N) bisa menulis tanpa bersaing mengunci brankas utama terenkripsi.
 */
class PenyimpanResourceMuse(
    private val context: Context,
) : PengelolaResourceMuse {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _semua = MutableStateFlow<Map<String, InfoResourceMuse>>(emptyMap())

    private val dirMeta: File by lazy {
        File(context.filesDir, "muse_meta").apply { mkdirs() }
    }
    private val dirAvatar: File by lazy {
        File(context.filesDir, "avatars").apply { mkdirs() }
    }

    init {
        scope.launch {
            segarkanDariDisk()
        }
    }

    override fun amatiSemuaResource(): Flow<Map<String, InfoResourceMuse>> = _semua.asStateFlow()

    override suspend fun segarkanDariDisk(): Map<String, InfoResourceMuse> = mutex.withLock {
        val hasil = withContext(Dispatchers.IO) { bacaSemuaInternal() }
        _semua.value = hasil
        hasil
    }

    override suspend fun ambilResource(idAkun: String): InfoResourceMuse? = mutex.withLock {
        withContext(Dispatchers.IO) { bacaSatuInternal(idAkun) }
    }

    override suspend fun simpanResource(info: InfoResourceMuse) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val sebelumnya = bacaSatuInternal(info.idAkun)
                val pathAvatarValid = when {
                    info.pathAvatarLokal.isNotBlank() && File(info.pathAvatarLokal).exists() -> info.pathAvatarLokal
                    sebelumnya?.pathAvatarLokal?.isNotBlank() == true && File(sebelumnya.pathAvatarLokal).exists() ->
                        sebelumnya.pathAvatarLokal
                    else -> {
                        val defaultFile = berkasAvatar(info.idAkun)
                        if (defaultFile.exists() && defaultFile.length() > 0L) defaultFile.absolutePath else ""
                    }
                }
                val gabungan = InfoResourceMuse(
                    idAkun = info.idAkun,
                    pathAvatarLokal = pathAvatarValid,
                    urlAvatarAsal = info.urlAvatarAsal.ifBlank { sebelumnya?.urlAvatarAsal.orEmpty() },
                    idVm = info.idVm.ifBlank { sebelumnya?.idVm.orEmpty() },
                    tipeVm = info.tipeVm.ifBlank { sebelumnya?.tipeVm.orEmpty() },
                    statusVm = info.statusVm.ifBlank { sebelumnya?.statusVm.orEmpty() },
                    labelPlan = info.labelPlan.ifBlank { sebelumnya?.labelPlan.orEmpty() },
                    nilaiKuotaPlan = info.nilaiKuotaPlan.ifBlank { sebelumnya?.nilaiKuotaPlan.orEmpty() },
                    persenKuotaMingguan = info.persenKuotaMingguan ?: sebelumnya?.persenKuotaMingguan,
                    infoResetMingguan = info.infoResetMingguan.ifBlank { sebelumnya?.infoResetMingguan.orEmpty() },
                    labelEkstra = info.labelEkstra.ifBlank { sebelumnya?.labelEkstra.orEmpty() },
                    infoKuotaEkstra = info.infoKuotaEkstra.ifBlank { sebelumnya?.infoKuotaEkstra.orEmpty() },
                    persenKuotaEkstra = info.persenKuotaEkstra ?: sebelumnya?.persenKuotaEkstra,
                    totalTokenEkstra = info.totalTokenEkstra.ifBlank { sebelumnya?.totalTokenEkstra.orEmpty() },
                    sisaTokenEkstra = info.sisaTokenEkstra.ifBlank { sebelumnya?.sisaTokenEkstra.orEmpty() },
                    statusAuth = info.statusAuth.ifBlank { sebelumnya?.statusAuth.orEmpty() },
                    sinkronPadaMillis = if (info.sinkronPadaMillis > 0L) info.sinkronPadaMillis else (sebelumnya?.sinkronPadaMillis ?: 0L),
                    limitVideoAktif = if (info.infoLimitVideo.isNotBlank() || info.limitVideoAktif) info.limitVideoAktif else (sebelumnya?.limitVideoAktif ?: false),
                    infoLimitVideo = info.infoLimitVideo.ifBlank { sebelumnya?.infoLimitVideo.orEmpty() },
                    jumlahTugasTerjadwal = if (info.jumlahTugasTerjadwal > 0) info.jumlahTugasTerjadwal else (sebelumnya?.jumlahTugasTerjadwal ?: 0),
                    daftarKonektorTerdeteksi = info.daftarKonektorTerdeteksi.ifEmpty { sebelumnya?.daftarKonektorTerdeteksi.orEmpty() },
                    izinTerdeteksi = info.izinTerdeteksi.ifBlank { sebelumnya?.izinTerdeteksi.orEmpty() },
                    interestsIklanAktif = info.interestsIklanAktif ?: sebelumnya?.interestsIklanAktif,
                    mediaTerakhirUrl = info.mediaTerakhirUrl.ifBlank { sebelumnya?.mediaTerakhirUrl.orEmpty() },
                )
                tulisMetaAtomik(gabungan)
                catatSnapshotTrenInternal(gabungan)
                val petaBaru = _semua.value.toMutableMap()
                petaBaru[info.idAkun] = gabungan
                _semua.value = petaBaru
            }
        }
    }

    override suspend fun simpanAvatarByte(idAkun: String, bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > BATAS_AVATAR_BYTE) return null
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val tujuan = berkasAvatar(idAkun)
                val sementara = File(dirAvatar, "${tujuan.name}.tmp")
                runCatching {
                    sementara.writeBytes(bytes)
                    if (!sementara.renameTo(tujuan)) {
                        sementara.copyTo(tujuan, overwrite = true)
                        sementara.delete()
                    }
                    val ada = bacaSatuInternal(idAkun) ?: InfoResourceMuse(idAkun = idAkun)
                    val terbaru = ada.copy(
                        pathAvatarLokal = tujuan.absolutePath,
                        sinkronPadaMillis = maxOf(ada.sinkronPadaMillis, System.currentTimeMillis()),
                    )
                    tulisMetaAtomik(terbaru)
                    val petaBaru = _semua.value.toMutableMap()
                    petaBaru[idAkun] = terbaru
                    _semua.value = petaBaru
                    tujuan.absolutePath
                }.getOrNull()
            }
        }
    }

    override suspend fun hapusResource(idAkun: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                runCatching { berkasMeta(idAkun).delete() }
                runCatching { berkasAvatar(idAkun).delete() }
                val petaBaru = _semua.value.toMutableMap()
                petaBaru.remove(idAkun)
                _semua.value = petaBaru
            }
        }
    }

    private fun bacaSemuaInternal(): Map<String, InfoResourceMuse> {
        val hasil = LinkedHashMap<String, InfoResourceMuse>()
        dirMeta.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.forEach { berkas ->
                val dto = runCatching {
                    json.decodeFromString<ResourceMuseDto>(berkas.readText())
                }.getOrNull() ?: return@forEach
                val avatarPath = when {
                    dto.pathAvatarLokal.isNotBlank() && File(dto.pathAvatarLokal).exists() -> dto.pathAvatarLokal
                    berkasAvatar(dto.idAkun).let { it.exists() && it.length() > 0L } -> berkasAvatar(dto.idAkun).absolutePath
                    else -> ""
                }
                hasil[dto.idAkun] = dto.keDomain(avatarPath)
            }
        return hasil
    }

    private fun bacaSatuInternal(idAkun: String): InfoResourceMuse? {
        val berkas = berkasMeta(idAkun)
        if (!berkas.exists()) {
            val av = berkasAvatar(idAkun)
            return if (av.exists() && av.length() > 0L) {
                InfoResourceMuse(idAkun = idAkun, pathAvatarLokal = av.absolutePath)
            } else {
                null
            }
        }
        val dto = runCatching {
            json.decodeFromString<ResourceMuseDto>(berkas.readText())
        }.getOrNull() ?: return null
        val av = when {
            dto.pathAvatarLokal.isNotBlank() && File(dto.pathAvatarLokal).exists() -> dto.pathAvatarLokal
            berkasAvatar(idAkun).let { it.exists() && it.length() > 0L } -> berkasAvatar(idAkun).absolutePath
            else -> ""
        }
        return dto.keDomain(av)
    }

    private fun ResourceMuseDto.keDomain(avatarPath: String): InfoResourceMuse = InfoResourceMuse(
        idAkun = idAkun,
        pathAvatarLokal = avatarPath,
        urlAvatarAsal = urlAvatarAsal,
        idVm = idVm,
        tipeVm = tipeVm,
        statusVm = statusVm,
        labelPlan = labelPlan,
        nilaiKuotaPlan = nilaiKuotaPlan,
        persenKuotaMingguan = persenKuotaMingguan,
        infoResetMingguan = infoResetMingguan,
        labelEkstra = labelEkstra,
        infoKuotaEkstra = infoKuotaEkstra,
        persenKuotaEkstra = persenKuotaEkstra,
        totalTokenEkstra = totalTokenEkstra,
        sisaTokenEkstra = sisaTokenEkstra,
        statusAuth = statusAuth,
        sinkronPadaMillis = sinkronPadaMillis,
        limitVideoAktif = limitVideoAktif,
        infoLimitVideo = infoLimitVideo,
        jumlahTugasTerjadwal = jumlahTugasTerjadwal,
        daftarKonektorTerdeteksi = daftarKonektorTerdeteksi,
        izinTerdeteksi = izinTerdeteksi,
        interestsIklanAktif = interestsIklanAktif,
        mediaTerakhirUrl = mediaTerakhirUrl,
    )

    private fun tulisMetaAtomik(info: InfoResourceMuse) {
        val tujuan = berkasMeta(info.idAkun)
        val sementara = File(dirMeta, "${tujuan.name}.tmp")
        val dto = ResourceMuseDto(
            idAkun = info.idAkun,
            pathAvatarLokal = info.pathAvatarLokal,
            urlAvatarAsal = info.urlAvatarAsal,
            idVm = info.idVm,
            tipeVm = info.tipeVm,
            statusVm = info.statusVm,
            labelPlan = info.labelPlan,
            nilaiKuotaPlan = info.nilaiKuotaPlan,
            persenKuotaMingguan = info.persenKuotaMingguan,
            infoResetMingguan = info.infoResetMingguan,
            labelEkstra = info.labelEkstra,
            infoKuotaEkstra = info.infoKuotaEkstra,
            persenKuotaEkstra = info.persenKuotaEkstra,
            totalTokenEkstra = info.totalTokenEkstra,
            sisaTokenEkstra = info.sisaTokenEkstra,
            statusAuth = info.statusAuth,
            sinkronPadaMillis = info.sinkronPadaMillis,
            limitVideoAktif = info.limitVideoAktif,
            infoLimitVideo = info.infoLimitVideo,
            jumlahTugasTerjadwal = info.jumlahTugasTerjadwal,
            daftarKonektorTerdeteksi = info.daftarKonektorTerdeteksi,
            izinTerdeteksi = info.izinTerdeteksi,
            interestsIklanAktif = info.interestsIklanAktif,
            mediaTerakhirUrl = info.mediaTerakhirUrl,
        )
        sementara.writeText(json.encodeToString(dto))
        if (!sementara.renameTo(tujuan)) {
            sementara.copyTo(tujuan, overwrite = true)
            sementara.delete()
        }
    }

    private fun catatSnapshotTrenInternal(info: InfoResourceMuse, namaAkun: String = info.idAkun.take(8)) {
        if (info.persenKuotaMingguan == null && info.persenKuotaEkstra == null) return
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val hariIni = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -13)
        val batasHari = fmt.format(cal.time)
        val berkas = File(dirMeta, "tren_kuota.json")
        val lama = runCatching {
            if (berkas.exists()) json.decodeFromString<TrenKuotaDto>(berkas.readText()).daftar else emptyList()
        }.getOrDefault(emptyList())
        val ekstra = PemformatKuotaToken.ringkasanTokenEkstra(
            info.totalTokenEkstra,
            info.sisaTokenEkstra,
            info.infoKuotaEkstra,
            info.persenKuotaEkstra,
        )
        val sisaPctEkstra = ekstra?.persenTerpakai?.let { (100 - it).coerceIn(0, 100) } ?: -1
        val baru = lama.filter {
            it.tanggalIso >= batasHari && !(it.tanggalIso == hariIni && it.idAkun == info.idAkun)
        } + SnapshotKuotaDto(
            tanggalIso = hariIni,
            idAkun = info.idAkun,
            namaAkun = namaAkun,
            persenMingguan = info.persenKuotaMingguan ?: -1,
            persenEkstraSisa = sisaPctEkstra,
            sisaTokenTeks = ekstra?.sisaTeks.orEmpty(),
            limitVideoAktif = info.limitVideoAktif,
        )
        val dirapikan = baru.sortedWith(compareBy({ it.tanggalIso }, { it.namaAkun })).takeLast(280)
        runCatching { berkas.writeText(json.encodeToString(TrenKuotaDto(dirapikan))) }
    }

    suspend fun muatTrenKuota14Hari(): List<SnapshotKuotaHarian> = withContext(Dispatchers.IO) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -13) }
        val batas = fmt.format(cal.time)
        val berkas = File(dirMeta, "tren_kuota.json")
        val daftar = runCatching {
            if (berkas.exists()) json.decodeFromString<TrenKuotaDto>(berkas.readText()).daftar else emptyList()
        }.getOrDefault(emptyList())
        daftar.filter { it.tanggalIso >= batas }.map {
            SnapshotKuotaHarian(
                tanggalIso = it.tanggalIso,
                idAkun = it.idAkun,
                namaAkun = it.namaAkun,
                persenMingguan = it.persenMingguan,
                persenEkstraSisa = it.persenEkstraSisa,
                sisaTokenTeks = it.sisaTokenTeks,
                limitVideoAktif = it.limitVideoAktif,
            )
        }
    }

    suspend fun bangunCsvTren14Hari(): String {
        val rows = muatTrenKuota14Hari().map {
            BarisTrenKuota(it.tanggalIso, it.idAkun, it.namaAkun, it.persenMingguan, it.persenEkstraSisa, it.sisaTokenTeks, it.limitVideoAktif)
        }
        return FiturMuse.bangunCsvTrenKuota(rows)
    }

    suspend fun bangunJsonTren14Hari(): String {
        val rows = muatTrenKuota14Hari().map {
            SnapshotKuotaDto(it.tanggalIso, it.idAkun, it.namaAkun, it.persenMingguan, it.persenEkstraSisa, it.sisaTokenTeks, it.limitVideoAktif)
        }
        return json.encodeToString(TrenKuotaDto(rows))
    }

    private fun berkasMeta(idAkun: String): File {
        val kunci = KonstantaMuse.buatSuffixDirektori(idAkun)
        return File(dirMeta, "$kunci.json")
    }

    private fun berkasAvatar(idAkun: String): File {
        val kunci = KonstantaMuse.buatSuffixDirektori(idAkun)
        return File(dirAvatar, "$kunci.png")
    }

    companion object {
        const val BATAS_AVATAR_BYTE = 768 * 1024
    }
}
