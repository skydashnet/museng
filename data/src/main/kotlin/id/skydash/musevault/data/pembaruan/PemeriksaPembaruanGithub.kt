package id.skydash.musevault.data.pembaruan

import android.content.Context
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.core.PembandingVersiSemantik
import id.skydash.musevault.domain.model.InfoPembaruan
import id.skydash.musevault.domain.model.StatusUnduhanApk
import id.skydash.musevault.domain.repository.PengelolaPembaruan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class RilisGithubDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<AsetGithubDto> = emptyList(),
)

@Serializable
private data class AsetGithubDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

class PemeriksaPembaruanGithub(
    private val context: Context,
    private val pemilikRepo: String,
    private val namaRepo: String,
) : PengelolaPembaruan {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun cekRilisTerbaru(versiSaatIni: String): Hasil<InfoPembaruan> = withContext(Dispatchers.IO) {
        if (pemilikRepo.isBlank() || namaRepo.isBlank()) {
            return@withContext Hasil.Gagal(KesalahanAplikasi.Validasi("Target repository GitHub belum diatur."))
        }
        runCatching {
            val endpoint = "https://api.github.com/repos/$pemilikRepo/$namaRepo/releases/latest"
            val koneksi = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MuseVault-Android/$versiSaatIni")
            }

            try {
                val kode = koneksi.responseCode
                if (kode == 404) {
                    return@withContext Hasil.Gagal(
                        KesalahanAplikasi.TidakDitemukan("Belum ada rilis terpublikasi di repository."),
                    )
                }
                if (kode !in 200..299) {
                    return@withContext Hasil.Gagal(
                        KesalahanAplikasi.Jaringan("GitHub API mengembalikan status $kode."),
                    )
                }

                val isiJson = koneksi.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val rilis = json.decodeFromString<RilisGithubDto>(isiJson)
                val asetApk = rilis.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.startsWith("https://")
                }

                val versiTag = rilis.tagName.trim().ifEmpty { rilis.name.trim() }
                val adaPembaruan = !rilis.draft &&
                    asetApk != null &&
                    PembandingVersiSemantik.apakahLebihBaru(versiTag, versiSaatIni)

                InfoPembaruan(
                    versiTerbaru = versiTag.removePrefix("v").removePrefix("V"),
                    namaRilis = rilis.name.ifBlank { versiTag },
                    catatanRilis = rilis.body.trim(),
                    urlUnduhanApk = asetApk?.browserDownloadUrl.orEmpty(),
                    namaFileApk = asetApk?.name.orEmpty(),
                    ukuranByte = asetApk?.size ?: 0L,
                    adaPembaruan = adaPembaruan,
                )
            } finally {
                koneksi.disconnect()
            }
        }.fold(
            onSuccess = { Hasil.Sukses(it) },
            onFailure = { err ->
                Hasil.Gagal(KesalahanAplikasi.Jaringan("Gagal memeriksa pembaruan: ${err.message ?: "kesalahan jaringan"}"))
            },
        )
    }

    override fun unduhApk(urlUnduhan: String, namaFile: String): Flow<StatusUnduhanApk> = flow {
        if (!urlUnduhan.startsWith("https://")) {
            emit(StatusUnduhanApk.Gagal("URL unduhan harus menggunakan HTTPS."))
            return@flow
        }

        emit(StatusUnduhanApk.Mengunduh(persen = 0, byteDiterima = 0L, totalByte = 0L))

        val namaAman = File(namaFile).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "MuseVault-update.apk" }
        val direktori = File(context.cacheDir, "pembaruan").apply { mkdirs() }
        direktori.listFiles()?.forEach { it.delete() }
        val berkasTujuan = File(direktori, namaAman)

        var koneksi: HttpURLConnection? = null
        try {
            koneksi = (URL(urlUnduhan).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "MuseVault-Android")
            }
            val kode = koneksi.responseCode
            if (kode !in 200..299) {
                emit(StatusUnduhanApk.Gagal("Gagal mengunduh APK (HTTP $kode)."))
                return@flow
            }

            val total = koneksi.contentLengthLong
            val buffer = ByteArray(16 * 1024)
            var diterima = 0L
            var persenTerakhir = -1

            koneksi.inputStream.use { masukan ->
                FileOutputStream(berkasTujuan).use { keluaran ->
                    while (true) {
                        val dibaca = masukan.read(buffer)
                        if (dibaca <= 0) break
                        keluaran.write(buffer, 0, dibaca)
                        diterima += dibaca
                        val persen = if (total > 0L) ((diterima * 100L) / total).toInt().coerceIn(0, 100) else 0
                        if (persen != persenTerakhir) {
                            persenTerakhir = persen
                            emit(StatusUnduhanApk.Mengunduh(persen, diterima, total))
                        }
                    }
                    keluaran.flush()
                }
            }

            emit(StatusUnduhanApk.Selesai(berkasTujuan.absolutePath))
        } catch (err: Exception) {
            berkasTujuan.delete()
            emit(StatusUnduhanApk.Gagal("Unduhan gagal: ${err.message ?: "kesalahan jaringan"}"))
        } finally {
            koneksi?.disconnect()
        }
    }.flowOn(Dispatchers.IO)
}
