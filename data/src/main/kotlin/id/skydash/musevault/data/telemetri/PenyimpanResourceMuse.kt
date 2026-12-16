package id.skydash.musevault.data.telemetri

import android.content.Context
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.repository.PengelolaResourceMuse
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
                )
                tulisMetaAtomik(gabungan)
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
        )
        sementara.writeText(json.encodeToString(dto))
        if (!sementara.renameTo(tujuan)) {
            sementara.copyTo(tujuan, overwrite = true)
            sementara.delete()
        }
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
