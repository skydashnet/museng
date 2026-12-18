package id.skydash.musevault.data.jaringan

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.domain.model.HasilUjiProxy
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.repository.PengujiJaringanProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

@Serializable
private data class ResponIpKeluarDto(
    val success: Boolean = false,
    val ip: String = "",
    val country: String = "",
    val country_code: String = "",
)

class PengujiProxySocket : PengujiJaringanProxy {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun ujiKoneksi(proxy: KonfigurasiProxy): Hasil<HasilUjiProxy> = withContext(Dispatchers.IO) {
        val mulai = System.currentTimeMillis()
        runCatching {
            val tunnelMuseOk = Socket().use { soket ->
                soket.soTimeout = BATAS_WAKTU_MS
                soket.connect(InetSocketAddress(proxy.host, proxy.port), BATAS_WAKTU_MS)
                when (proxy.jenis) {
                    JenisProxy.HTTP -> JembatanProxyLokal.bukaTunnelHttp(soket, "muse.ai", 443, proxy)
                    JenisProxy.SOCKS5 -> JembatanProxyLokal.bukaTunnelSocks5(soket, "muse.ai", 443, proxy)
                    JenisProxy.TANPA_PROXY -> true
                }
            }
            if (!tunnelMuseOk) {
                return@runCatching false to "Proxy menolak tunnel atau username/password salah"
            }

            val infoIp = cekIpKeluarLewatProxy(proxy)
            val teksIp = if (infoIp != null) " | IP keluar: $infoIp" else ""
            true to "Tunnel ${proxy.jenis.label} ke muse.ai berhasil$teksIp"
        }.fold(
            onSuccess = { (sukses, pesan) ->
                val durasi = System.currentTimeMillis() - mulai
                Hasil.Sukses(
                    HasilUjiProxy(
                        berhasil = sukses,
                        latensiMillis = durasi,
                        pesan = "$pesan (${durasi} ms)",
                    ),
                )
            },
            onFailure = { error ->
                Hasil.Gagal(KesalahanAplikasi.Jaringan("Proxy tidak merespon: ${error.message ?: "timeout"}"))
            },
        )
    }

    private fun cekIpKeluarLewatProxy(proxy: KonfigurasiProxy): String? {
        return runCatching {
            Socket().use { soket ->
                soket.soTimeout = BATAS_WAKTU_MS
                soket.connect(InetSocketAddress(proxy.host, proxy.port), BATAS_WAKTU_MS)
                val ok = when (proxy.jenis) {
                    JenisProxy.HTTP -> JembatanProxyLokal.bukaTunnelHttp(soket, "ipwho.is", 443, proxy)
                    JenisProxy.SOCKS5 -> JembatanProxyLokal.bukaTunnelSocks5(soket, "ipwho.is", 443, proxy)
                    JenisProxy.TANPA_PROXY -> false
                }
                if (!ok) return null

                val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val sslSoket = sslFactory.createSocket(soket, "ipwho.is", 443, true) as SSLSocket
                sslSoket.startHandshake()
                val req = "GET /?fields=success,ip,country,country_code HTTP/1.1\r\n" +
                    "Host: ipwho.is\r\n" +
                    "User-Agent: MuseVault/0.2\r\n" +
                    "Connection: close\r\n\r\n"
                sslSoket.getOutputStream().write(req.toByteArray(Charsets.US_ASCII))
                sslSoket.getOutputStream().flush()

                val teks = sslSoket.getInputStream().bufferedReader(Charsets.UTF_8).readText()
                val badan = teks.substringAfter("\r\n\r\n", "").trim()
                val awalJson = badan.indexOf('{')
                val akhirJson = badan.lastIndexOf('}')
                if (awalJson < 0 || akhirJson <= awalJson) return null
                val dto = json.decodeFromString<ResponIpKeluarDto>(badan.substring(awalJson, akhirJson + 1))
                if (!dto.success || dto.ip.isBlank()) return null
                val negara = listOf(dto.country, dto.country_code).filter { it.isNotBlank() }.joinToString(", ")
                if (negara.isNotBlank()) "${dto.ip} ($negara)" else dto.ip
            }
        }.getOrNull()
    }

    companion object {
        private const val BATAS_WAKTU_MS = 7000
    }
}
