package id.skydash.musevault.data.sesi

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.domain.model.AkunMuse
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class CookieWebViewDto(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val secure: Boolean = true,
    val httpOnly: Boolean = false,
    val expirationDate: Long? = null,
)

@Serializable
data class BundelCookieAkunDto(
    val idAkun: String,
    val alias: String,
    val email: String,
    val urlAwal: String,
    val jumlahCookie: Int,
    val cookies: List<CookieWebViewDto>,
)

@Serializable
data class EksporSemuaCookieDto(
    val format: String = "SKYMUSE_COOKIES_V1",
    val dieksporPadaMillis: Long,
    val totalAkun: Int,
    val totalCookie: Int,
    val daftarAkun: List<BundelCookieAkunDto>,
)

object PengekstrakCookieWebView {

    private const val CHROME_EPOCH_OFFSET_DETIK = 11_644_473_600L

    private val jsonRingkas = Json {
        prettyPrint = false
        encodeDefaults = true
    }

    private val jsonRapi = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun bacaCookieAkun(context: Context, idAkun: String): List<CookieWebViewDto> {
        val suffix = KonstantaMuse.buatSuffixDirektori(idAkun)
        val dirWebView = File(context.dataDir, "app_webview_$suffix")
        if (!dirWebView.exists()) return emptyList()

        val kandidatDb = listOf(
            File(dirWebView, "Default/Cookies"),
            File(dirWebView, "Default/Network/Cookies"),
            File(dirWebView, "Cookies"),
        )
        val hasil = LinkedHashMap<String, CookieWebViewDto>()
        for (berkasDb in kandidatDb) {
            if (!berkasDb.exists() || berkasDb.length() <= 0L) continue
            val terbaca = bacaDariSalinanSqlite(context, berkasDb)
            for (c in terbaca) {
                val kunci = "${c.domain}|${c.path}|${c.name}"
                hasil[kunci] = c
            }
        }
        return hasil.values.toList()
    }

    fun ekstrakJsonCookieUntukAkun(context: Context, idAkun: String): String? {
        val daftar = bacaCookieAkun(context, idAkun)
        if (daftar.isEmpty()) return null
        return jsonRingkas.encodeToString(daftar)
    }

    fun buatBundelJsonSemuaAkun(context: Context, daftarAkun: List<AkunMuse>): Pair<String, Int> {
        var totalCookie = 0
        val hasilAkun = daftarAkun.map { akun ->
            val live = bacaCookieAkun(context, akun.id)
            val daftarFinal = if (live.isNotEmpty()) {
                live
            } else {
                uraiFallbackDariTeksMentah(akun)
            }
            totalCookie += daftarFinal.size
            BundelCookieAkunDto(
                idAkun = akun.id,
                alias = akun.alias,
                email = akun.email,
                urlAwal = akun.urlAwal,
                jumlahCookie = daftarFinal.size,
                cookies = daftarFinal,
            )
        }
        val amplop = EksporSemuaCookieDto(
            dieksporPadaMillis = System.currentTimeMillis(),
            totalAkun = hasilAkun.size,
            totalCookie = totalCookie,
            daftarAkun = hasilAkun,
        )
        return jsonRapi.encodeToString(amplop) to totalCookie
    }

    private fun uraiFallbackDariTeksMentah(akun: AkunMuse): List<CookieWebViewDto> {
        if (akun.cookieSesiMentah.isBlank()) return emptyList()
        return id.skydash.musevault.core.PenguraiCookieSesi
            .urai(akun.cookieSesiMentah, akun.urlAwal)
            .map { entri ->
                CookieWebViewDto(
                    name = entri.nama,
                    value = entri.nilai,
                    domain = entri.domain,
                    path = entri.path,
                    secure = entri.aman,
                    httpOnly = entri.httpOnly,
                    expirationDate = entri.kedaluwarsaDetik,
                )
            }
    }

    private fun bacaDariSalinanSqlite(context: Context, sumberDb: File): List<CookieWebViewDto> {
        val dirSementara = File(context.cacheDir, "cookie_ekspor_${UUID.randomUUID()}")
        if (!dirSementara.mkdirs() && !dirSementara.exists()) return emptyList()

        return try {
            val salinanDb = File(dirSementara, "Cookies")
            sumberDb.copyTo(salinanDb, overwrite = true)

            val walSumber = File(sumberDb.parentFile, "${sumberDb.name}-wal")
            if (walSumber.exists()) {
                runCatching { walSumber.copyTo(File(dirSementara, "Cookies-wal"), overwrite = true) }
            }
            val shmSumber = File(sumberDb.parentFile, "${sumberDb.name}-shm")
            if (shmSumber.exists()) {
                runCatching { shmSumber.copyTo(File(dirSementara, "Cookies-shm"), overwrite = true) }
            }

            val keluar = mutableListOf<CookieWebViewDto>()
            SQLiteDatabase.openDatabase(
                salinanDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            ).use { db ->
                db.rawQuery(
                    "SELECT host_key, name, value, path, expires_utc, is_secure, is_httponly FROM cookies WHERE value IS NOT NULL AND value != ''",
                    null,
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val hostKey = cursor.getString(0)?.trim().orEmpty()
                        val nama = cursor.getString(1)?.trim().orEmpty()
                        val nilai = cursor.getString(2).orEmpty()
                        val path = cursor.getString(3)?.ifBlank { "/" } ?: "/"
                        val expiresUtc = cursor.getLong(4)
                        val isSecure = cursor.getInt(5) != 0
                        val isHttpOnly = cursor.getInt(6) != 0

                        if (hostKey.isBlank() || nama.isBlank() || nilai.isBlank()) continue
                        val expDetik = konversiExpiresChrome(expiresUtc)
                        keluar += CookieWebViewDto(
                            name = nama,
                            value = nilai,
                            domain = hostKey,
                            path = path,
                            secure = isSecure,
                            httpOnly = isHttpOnly,
                            expirationDate = expDetik,
                        )
                    }
                }
            }
            keluar
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { dirSementara.deleteRecursively() }
        }
    }

    internal fun konversiExpiresChrome(expiresUtcMikro: Long): Long? {
        if (expiresUtcMikro <= 0L) return null
        val detik = (expiresUtcMikro / 1_000_000L) - CHROME_EPOCH_OFFSET_DETIK
        return if (detik > 0L) detik else null
    }
}
