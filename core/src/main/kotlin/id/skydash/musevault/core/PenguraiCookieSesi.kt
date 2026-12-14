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
)

object PenguraiCookieSesi {

    fun urai(masukan: String, urlDefault: String = KonstantaMuse.URL_BAWAAN_MUSE): List<EntriCookieSesi> {
        val mentah = masukan.trim()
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
        if (barisNetscape.any { it.count { ch -> ch == '\t' } >= 6 }) {
            return uraiNetscape(barisNetscape, urlDefault)
        }

        return uraiHeaderCookie(mentah, urlDefault)
    }

    fun buatHeaderSetCookie(entri: EntriCookieSesi): String {
        val namaBersih = entri.nama.replace("\r", "").replace("\n", "").trim()
        val nilaiBersih = entri.nilai.replace("\r", "").replace("\n", "")
        val isHostPrefix = namaBersih.startsWith("__Host-")
        val isSecurePrefix = namaBersih.startsWith("__Secure-")

        val bagian = mutableListOf("$namaBersih=$nilaiBersih")
        val pathFinal = if (isHostPrefix) "/" else entri.path.ifBlank { "/" }
        bagian.add("Path=$pathFinal")

        if (!isHostPrefix && !entri.hostOnly && entri.domain.isNotBlank()) {
            bagian.add("Domain=${entri.domain.trim()}")
        }
        if (isHostPrefix || isSecurePrefix || entri.aman) {
            bagian.add("Secure")
        }
        if (entri.httpOnly) {
            bagian.add("HttpOnly")
        }
        val sameSiteValid = entri.sameSite?.takeIf {
            !it.equals("None", ignoreCase = true) || isHostPrefix || isSecurePrefix || entri.aman
        }
        if (!sameSiteValid.isNullOrBlank()) {
            bagian.add("SameSite=$sameSiteValid")
        }
        val exp = entri.kedaluwarsaDetik
        if (exp != null && exp > 0L) {
            val formatRfc = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            bagian.add("Expires=${formatRfc.format(Date(exp * 1000L))}")
        }
        return bagian.joinToString("; ")
    }

    fun ringkasan(daftar: List<EntriCookieSesi>): String {
        if (daftar.isEmpty()) return "Tidak ada cookie valid"
        val hostUnik = daftar
            .map { it.domain.trim().trimStart('.').ifBlank { "muse.ai" } }
            .distinct()
        val preview = hostUnik.take(3).joinToString(", ")
        val sisa = if (hostUnik.size > 3) ", +${hostUnik.size - 3} lainnya" else ""
        return "${daftar.size} cookie siap diimpor ($preview$sisa)"
    }

    private fun uraiNetscape(daftarBaris: List<String>, urlDefault: String): List<EntriCookieSesi> {
        val hasil = mutableListOf<EntriCookieSesi>()
        for (barisAsli in daftarBaris) {
            val httpOnlyPrefix = barisAsli.startsWith("#HttpOnly_", ignoreCase = true)
            val baris = if (httpOnlyPrefix) barisAsli.substring("#HttpOnly_".length) else barisAsli
            val kolom = baris.split("\t", limit = 7)
            if (kolom.size < 7) continue

            val domain = kolom[0].trim()
            val subDomain = kolom[1].trim().equals("TRUE", ignoreCase = true)
            val path = kolom[2].trim().ifBlank { "/" }
            val secure = kolom[3].trim().equals("TRUE", ignoreCase = true)
            val exp = kolom[4].trim().toLongOrNull()
            val nama = kolom[5].trim()
            val nilai = kolom[6]
            if (nama.isEmpty() || domain.isEmpty()) continue

            hasil.add(
                EntriCookieSesi(
                    urlOrigin = bentukUrlOrigin(domain, secure, urlDefault),
                    nama = nama,
                    nilai = nilai,
                    domain = domain,
                    path = path,
                    aman = secure,
                    httpOnly = httpOnlyPrefix,
                    hostOnly = !subDomain && !domain.startsWith("."),
                    kedaluwarsaDetik = exp,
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
        val originDefault = "https://$hostDefault"

        return bersih.split(";").mapNotNull { segmen ->
            val potong = segmen.trim()
            val idx = potong.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val nama = potong.substring(0, idx).trim()
            val nilai = potong.substring(idx + 1).trim()
            if (nama.isEmpty()) return@mapNotNull null
            EntriCookieSesi(
                urlOrigin = originDefault,
                nama = nama,
                nilai = nilai,
                domain = hostDefault,
                path = "/",
                aman = true,
                httpOnly = false,
                hostOnly = true,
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
                dariCookies ?: listOf(akar.entries.associate { (k, v) -> k.toString() to v })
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
            val domain = domainMentah.ifBlank { ekstrakHost(urlField) }.ifBlank { ekstrakHost(urlDefault) }
            val path = (obj["path"] as? String)?.trim().orEmpty().ifBlank { "/" }
            val secure = (obj["secure"] as? Boolean) ?: true
            val httpOnly = (obj["httpOnly"] as? Boolean) ?: false
            val hostOnly = (obj["hostOnly"] as? Boolean) ?: (!domain.startsWith(".") && domainMentah.isBlank())
            val expRaw = obj["expirationDate"] ?: obj["expires"] ?: obj["expiry"]
            val expDetik = (expRaw as? Number)?.toLong()?.takeIf { it > 0L }
            val sameSite = normalisasiSameSite(obj["sameSite"] as? String)

            val urlOrigin = if (urlField.startsWith("http://") || urlField.startsWith("https://")) {
                urlField
            } else {
                bentukUrlOrigin(domain, secure, urlDefault)
            }

            hasil.add(
                EntriCookieSesi(
                    urlOrigin = urlOrigin,
                    nama = nama,
                    nilai = nilai,
                    domain = domain,
                    path = path,
                    aman = secure,
                    httpOnly = httpOnly,
                    hostOnly = hostOnly,
                    kedaluwarsaDetik = expDetik,
                    sameSite = sameSite,
                ),
            )
        }
        return hasil
    }

    private fun normalisasiSameSite(nilai: String?): String? {
        return when (nilai?.trim()?.lowercase()) {
            "strict" -> "Strict"
            "lax" -> "Lax"
            "none", "no_restriction" -> "None"
            else -> null
        }
    }

    private fun bentukUrlOrigin(domain: String, secure: Boolean, urlDefault: String): String {
        val host = domain.trim().trimStart('.')
        if (host.isEmpty()) return urlDefault
        val skema = if (secure) "https" else "https"
        return "$skema://$host"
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
