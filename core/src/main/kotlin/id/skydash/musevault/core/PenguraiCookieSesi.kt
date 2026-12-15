package id.skydash.musevault.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class EntriCookieSesi(
    val urlOrigin: String,
    val nama: String,
    val nilai: String,
    val domain: String,
    val path: String = "/",
    val aman: Boolean = true,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false,
    val kedaluwarsaDetik: Long? = null,
    val sameSite: String? = null,
    val sesi: Boolean = false,
)

object PenguraiCookieSesi {

    fun urai(masukan: String, urlDefault: String = KonstantaMuse.URL_BAWAAN_MUSE): List<EntriCookieSesi> {
        val mentah = masukan.trimStart('\uFEFF').trim()
        if (mentah.isEmpty()) return emptyList()

        val dariJson = if (mentah.startsWith("[") || mentah.startsWith("{")) {
            uraiJson(mentah, urlDefault)
        } else {
            null
        }
        if (dariJson != null) return dariJson

        val barisNetscape = mentah.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() && (!line.startsWith("#") || line.startsWith("#HttpOnly_", ignoreCase = true))
            }
        val tampakNetscape = barisNetscape.any { line ->
            val tanpaPrefix = if (line.startsWith("#HttpOnly_", ignoreCase = true)) {
                line.substring("#HttpOnly_".length)
            } else {
                line
            }
            tanpaPrefix.count { it == '\t' } >= 5 ||
                tanpaPrefix.split(Regex("\\s+")).filter { it.isNotEmpty() }.size >= 7
        }
        if (tampakNetscape) {
            val hasilNetscape = uraiNetscape(barisNetscape, urlDefault)
            if (hasilNetscape.isNotEmpty()) return hasilNetscape
        }

        return uraiHeaderCookie(mentah, urlDefault)
    }

    fun apakahKedaluwarsa(
        entri: EntriCookieSesi,
        sekarangDetik: Long = System.currentTimeMillis() / 1000L,
    ): Boolean {
        if (entri.sesi) return false
        val exp = entri.kedaluwarsaDetik ?: return false
        return exp in 1L..sekarangDetik
    }

    fun buatHeaderSetCookie(entri: EntriCookieSesi): String {
        val namaBersih = entri.nama.replace("\r", "").replace("\n", "").trim()
        val nilaiBersih = entri.nilai.replace("\r", "").replace("\n", "")
        val isHostPrefix = namaBersih.startsWith("__Host-")
        val isSecurePrefix = namaBersih.startsWith("__Secure-")
        val sameSiteValid = normalisasiSameSite(entri.sameSite)
        val wajibAman = entri.aman || isHostPrefix || isSecurePrefix || sameSiteValid.equals("None", ignoreCase = true)

        val bagian = mutableListOf("$namaBersih=$nilaiBersih")
        val pathFinal = if (isHostPrefix) "/" else entri.path.ifBlank { "/" }
        bagian.add("Path=$pathFinal")

        if (!isHostPrefix && !entri.hostOnly && entri.domain.isNotBlank()) {
            bagian.add("Domain=${entri.domain.trim()}")
        }
        if (wajibAman) {
            bagian.add("Secure")
        }
        if (entri.httpOnly) {
            bagian.add("HttpOnly")
        }
        if (!sameSiteValid.isNullOrBlank()) {
            bagian.add("SameSite=$sameSiteValid")
        }
        val exp = if (entri.sesi) null else entri.kedaluwarsaDetik
        if (exp != null && exp > 0L) {
            val formatRfc = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
            }
            bagian.add("Expires=${formatRfc.format(Date(exp * 1000L))}")
        }
        return bagian.joinToString("; ")
    }

    fun ringkasan(daftar: List<EntriCookieSesi>): String {
        if (daftar.isEmpty()) return "Tidak ada cookie valid"
        val aktif = daftar.count { !apakahKedaluwarsa(it) }
        val expired = daftar.size - aktif
        val hostUnik = daftar
            .map { it.domain.trim().trimStart('.').ifBlank { "muse.ai" } }
            .distinct()
        val preview = hostUnik.take(3).joinToString(", ")
        val sisa = if (hostUnik.size > 3) ", +${hostUnik.size - 3} lainnya" else ""
        return if (expired > 0) {
            "$aktif/${daftar.size} cookie aktif siap diimpor ($expired kedaluwarsa) ($preview$sisa)"
        } else {
            "${daftar.size} cookie siap diimpor ($preview$sisa)"
        }
    }

    private fun uraiNetscape(daftarBaris: List<String>, urlDefault: String): List<EntriCookieSesi> {
        val hasil = mutableListOf<EntriCookieSesi>()
        for (barisAsli in daftarBaris) {
            val httpOnlyPrefix = barisAsli.startsWith("#HttpOnly_", ignoreCase = true)
            val baris = if (httpOnlyPrefix) barisAsli.substring("#HttpOnly_".length) else barisAsli
            val kolom = if (baris.count { it == '\t' } >= 5) {
                baris.split("\t", limit = 7)
            } else {
                baris.split(Regex("\\s+"), limit = 7)
            }
            if (kolom.size < 7) continue

            val domain = kolom[0].trim()
            val subDomain = kolom[1].trim().equals("TRUE", ignoreCase = true)
            val path = kolom[2].trim().ifBlank { "/" }
            val secure = kolom[3].trim().equals("TRUE", ignoreCase = true)
            val expRaw = kolom[4].trim().toDoubleOrNull()?.toLong()
            val exp = normalisasiDetikKedaluwarsa(expRaw)
            val nama = kolom[5].trim()
            val nilai = kolom[6].trimEnd('\r', '\n')
            if (nama.isEmpty() || domain.isEmpty()) continue

            hasil.add(
                EntriCookieSesi(
                    urlOrigin = bentukUrlOrigin(domain, path, urlDefault),
                    nama = nama,
                    nilai = nilai,
                    domain = domain,
                    path = path,
                    aman = secure,
                    httpOnly = httpOnlyPrefix,
                    hostOnly = !subDomain,
                    kedaluwarsaDetik = exp,
                    sesi = exp == null,
                ),
            )
        }
        return hasil
    }

    private fun uraiHeaderCookie(masukan: String, urlDefault: String): List<EntriCookieSesi> {
        val bersih = masukan
            .removePrefix("Cookie:")
            .removePrefix("cookie:")
            .trim()
        val hostDefault = ekstrakHost(urlDefault).ifBlank { "muse.ai" }
        val domainDefault = if (hostDefault.startsWith(".")) hostDefault else ".$hostDefault"

        return bersih.split(";").mapNotNull { segmen ->
            val potong = segmen.trim()
            val idx = potong.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val nama = potong.substring(0, idx).trim()
            val nilai = potong.substring(idx + 1).trim()
            if (nama.isEmpty()) return@mapNotNull null
            val isHost = nama.startsWith("__Host-")
            EntriCookieSesi(
                urlOrigin = bentukUrlOrigin(hostDefault, "/", urlDefault),
                nama = nama,
                nilai = nilai,
                domain = if (isHost) hostDefault else domainDefault,
                path = "/",
                aman = true,
                httpOnly = false,
                hostOnly = isHost,
            )
        }
    }

    private fun uraiJson(masukan: String, urlDefault: String): List<EntriCookieSesi>? {
        val pembaca = PembacaJsonSederhana(masukan)
        val akar = runCatching { pembaca.bacaNilai() }.getOrNull() ?: return null
        val daftarObjek: List<Map<String, Any?>> = when (akar) {
            is List<*> -> akar.filterIsInstance<Map<String, Any?>>()
            is Map<*, *> -> {
                val dariCookies = (akar["cookies"] as? List<*>)?.filterIsInstance<Map<String, Any?>>()
                val dariBackupSwitcher = (akar["accounts"] as? List<*>)
                    ?.filterIsInstance<Map<*, *>>()
                    ?.firstOrNull()
                    ?.let { it["cookies"] as? List<*> }
                    ?.filterIsInstance<Map<String, Any?>>()
                dariCookies ?: dariBackupSwitcher ?: listOf(akar.entries.associate { (k, v) -> k.toString() to v })
            }
            else -> return null
        }

        val hasil = mutableListOf<EntriCookieSesi>()
        for (obj in daftarObjek) {
            val nama = (obj["name"] as? String)?.trim().orEmpty()
            val nilai = (obj["value"] as? String).orEmpty()
            if (nama.isEmpty()) continue

            val domainMentah = (obj["domain"] as? String)?.trim().orEmpty()
            val urlField = (obj["url"] as? String)?.trim().orEmpty()
            val domain = domainMentah.ifBlank { ekstrakHost(urlField) }.ifBlank { ".${ekstrakHost(urlDefault).ifBlank { "muse.ai" }}" }
            val path = (obj["path"] as? String)?.trim().orEmpty().ifBlank { "/" }
            val sameSite = normalisasiSameSite(obj["sameSite"] as? String)
            val secure = (obj["secure"] as? Boolean) ?: true
            val isSesi = (obj["session"] as? Boolean) ?: false
            val hostOnly = (obj["hostOnly"] as? Boolean) ?: false
            val expRaw = obj["expirationDate"] ?: obj["expires"] ?: obj["expiry"]
            val expAngka = when (expRaw) {
                is Number -> expRaw.toLong()
                is String -> expRaw.trim().toDoubleOrNull()?.toLong()
                else -> null
            }
            val expDetik = if (isSesi) null else normalisasiDetikKedaluwarsa(expAngka)

            val pathOrigin = if (nama.startsWith("__Host-")) "/" else path
            val urlOrigin = if (urlField.startsWith("https://") || urlField.startsWith("http://")) {
                urlField
            } else {
                bentukUrlOrigin(domain, pathOrigin, urlDefault)
            }

            hasil.add(
                EntriCookieSesi(
                    urlOrigin = urlOrigin,
                    nama = nama,
                    nilai = nilai,
                    domain = domain,
                    path = path,
                    aman = secure,
                    httpOnly = (obj["httpOnly"] as? Boolean) ?: false,
                    hostOnly = hostOnly,
                    kedaluwarsaDetik = expDetik,
                    sameSite = sameSite,
                    sesi = isSesi || expDetik == null,
                ),
            )
        }
        return hasil
    }

    private fun normalisasiDetikKedaluwarsa(nilai: Long?): Long? {
        if (nilai == null || nilai <= 0L) return null
        return if (nilai > 10_000_000_000L) nilai / 1000L else nilai
    }

    private fun normalisasiSameSite(nilai: String?): String? {
        return when (nilai?.trim()?.lowercase(Locale.ROOT)) {
            "strict" -> "Strict"
            "lax" -> "Lax"
            "none", "no_restriction" -> "None"
            else -> null
        }
    }

    private fun bentukUrlOrigin(domain: String, path: String, urlDefault: String): String {
        val host = domain.trim().trimStart('.')
        if (host.isEmpty()) return urlDefault
        val pathBersih = if (path.startsWith("/")) path else "/$path"
        return "https://$host$pathBersih"
    }

    private fun ekstrakHost(url: String): String {
        return runCatching {
            val bersih = url.trim()
            if (bersih.isEmpty()) "" else java.net.URI.create(bersih).host.orEmpty()
        }.getOrDefault("")
    }

    private class PembacaJsonSederhana(private val src: String) {
        private var pos = 0

        fun bacaNilai(): Any? {
            lewatiSpasi()
            if (pos >= src.length) throw IllegalArgumentException("JSON tidak lengkap")
            return when (src[pos]) {
                '{' -> bacaObjek()
                '[' -> bacaArray()
                '"' -> bacaString()
                't', 'f' -> bacaBoolean()
                'n' -> bacaNull()
                '-', in '0'..'9' -> bacaAngka()
                else -> throw IllegalArgumentException("Token JSON tidak valid di posisi $pos")
            }
        }

        private fun bacaObjek(): Map<String, Any?> {
            pos++
            val map = linkedMapOf<String, Any?>()
            lewatiSpasi()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                lewatiSpasi()
                val kunci = bacaString()
                lewatiSpasi()
                harapkan(':')
                val nilai = bacaNilai()
                map[kunci] = nilai
                lewatiSpasi()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                } else {
                    throw IllegalArgumentException("Objek JSON rusak di $pos")
                }
            }
            throw IllegalArgumentException("Objek JSON belum ditutup")
        }

        private fun bacaArray(): List<Any?> {
            pos++
            val list = mutableListOf<Any?>()
            lewatiSpasi()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(bacaNilai())
                lewatiSpasi()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                } else {
                    throw IllegalArgumentException("Array JSON rusak di $pos")
                }
            }
            throw IllegalArgumentException("Array JSON belum ditutup")
        }

        private fun bacaString(): String {
            harapkan('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Escape tidak lengkap")
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, (pos + 4).coerceAtMost(src.length))
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("String JSON belum ditutup")
        }

        private fun bacaBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Boolean tidak valid")
            }
        }

        private fun bacaNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Null tidak valid")
        }

        private fun bacaAngka(): Number {
            val awal = pos
            while (pos < src.length && src[pos] in "-+0123456789.eE") {
                pos++
            }
            val token = src.substring(awal, pos)
            return if ('.' in token || 'e' in token || 'E' in token) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun lewatiSpasi() {
            while (pos < src.length && src[pos].isWhitespace()) {
                pos++
            }
        }

        private fun harapkan(ch: Char) {
            if (pos >= src.length || src[pos] != ch) {
                throw IllegalArgumentException("Diharapkan '$ch' di posisi $pos")
            }
            pos++
        }
    }
}
