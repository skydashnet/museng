package id.skydash.musevault.core

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

data class HasilUraiProxy(
    val jenisNama: String,
    val host: String,
    val port: Int,
    val namaPengguna: String,
    val kataSandi: String,
)

object PenguraiUrlProxy {
    fun urai(masukan: String): HasilUraiProxy? {
        val mentah = masukan.trim()
        if (mentah.isEmpty()) return null

        if ("://" in mentah) {
            val uri = runCatching { URI.create(mentah) }.getOrNull() ?: return null
            val skema = uri.scheme?.lowercase(Locale.ROOT) ?: return null
            val jenis = when (skema) {
                "http", "https" -> "HTTP"
                "socks5", "socks", "socks5h" -> "SOCKS5"
                else -> return null
            }
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            val port = uri.port
            if (port !in KonstantaMuse.BATAS_PORT_MIN..KonstantaMuse.BATAS_PORT_MAX) return null

            val userInfo = uri.rawUserInfo.orEmpty()
            val (user, pass) = if (":" in userInfo) {
                val bagian = userInfo.split(":", limit = 2)
                dekodeUrl(bagian[0]) to dekodeUrl(bagian[1])
            } else {
                dekodeUrl(userInfo) to ""
            }
            return HasilUraiProxy(jenis, host, port, user, pass)
        }

        val bagian = mentah.split(":")
        return when (bagian.size) {
            2 -> {
                val host = bagian[0].trim()
                val port = bagian[1].trim().toIntOrNull() ?: return null
                if (host.isEmpty() || port !in 1..65535) null else HasilUraiProxy("HTTP", host, port, "", "")
            }
            4 -> {
                val host = bagian[0].trim()
                val port = bagian[1].trim().toIntOrNull() ?: return null
                val user = bagian[2].trim()
                val pass = bagian[3].trim()
                if (host.isEmpty() || port !in 1..65535) null else HasilUraiProxy("HTTP", host, port, user, pass)
            }
            else -> null
        }
    }

    private fun dekodeUrl(teks: String): String =
        runCatching { URLDecoder.decode(teks, "UTF-8") }.getOrDefault(teks)
}
