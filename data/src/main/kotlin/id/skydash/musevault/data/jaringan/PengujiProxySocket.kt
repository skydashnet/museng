package id.skydash.musevault.data.jaringan

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.domain.model.HasilUjiProxy
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.repository.PengujiJaringanProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Base64

class PengujiProxySocket : PengujiJaringanProxy {

    override suspend fun ujiKoneksi(proxy: KonfigurasiProxy): Hasil<HasilUjiProxy> = withContext(Dispatchers.IO) {
        val mulai = System.currentTimeMillis()
        runCatching {
            Socket().use { soket ->
                soket.soTimeout = BATAS_WAKTU_MS
                soket.connect(InetSocketAddress(proxy.host, proxy.port), BATAS_WAKTU_MS)

                when (proxy.jenis) {
                    JenisProxy.HTTP -> ujiTunnelHttp(soket, proxy)
                    JenisProxy.SOCKS5 -> ujiHandshakeSocks5(soket, proxy)
                    JenisProxy.TANPA_PROXY -> Pair(true, "Koneksi langsung siap.")
                }
            }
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

    private fun ujiTunnelHttp(soket: Socket, proxy: KonfigurasiProxy): Pair<Boolean, String> {
        val headerAuth = if (proxy.namaPengguna.isNotBlank()) {
            val kredensial = "${proxy.namaPengguna}:${proxy.kataSandi}".toByteArray(Charsets.UTF_8)
            val encoded = Base64.getEncoder().encodeToString(kredensial)
            "Proxy-Authorization: Basic $encoded\r\n"
        } else {
            ""
        }
        val permintaan = "CONNECT muse.ai:443 HTTP/1.1\r\nHost: muse.ai:443\r\n$headerAuth\r\n"
        soket.getOutputStream().write(permintaan.toByteArray(Charsets.US_ASCII))
        soket.getOutputStream().flush()

        val pembaca = BufferedReader(InputStreamReader(soket.getInputStream()))
        val barisStatus = pembaca.readLine() ?: return Pair(false, "Proxy HTTP tidak mengembalikan status.")
        return when {
            barisStatus.contains("200") -> Pair(true, "Tunnel HTTP ke muse.ai berhasil")
            barisStatus.contains("407") -> Pair(false, "Proxy HTTP membutuhkan username atau password yang benar")
            else -> Pair(false, "Proxy HTTP menolak tunnel: $barisStatus")
        }
    }

    private fun ujiHandshakeSocks5(soket: Socket, proxy: KonfigurasiProxy): Pair<Boolean, String> {
        val keluaran = soket.getOutputStream()
        val masukan = soket.getInputStream()

        val pakaiAuth = proxy.namaPengguna.isNotBlank()
        val salam = if (pakaiAuth) byteArrayOf(0x05, 0x02, 0x00, 0x02) else byteArrayOf(0x05, 0x01, 0x00)
        keluaran.write(salam)
        keluaran.flush()

        val responSalam = ByteArray(2)
        if (masukan.read(responSalam) < 2 || responSalam[0] != 0x05.toByte()) {
            return Pair(false, "Server bukan proxy SOCKS5 yang valid")
        }

        return when (responSalam[1].toInt() and 0xFF) {
            0x00 -> Pair(true, "Handshake SOCKS5 berhasil (tanpa autentikasi)")
            0x02 -> {
                if (!pakaiAuth) {
                    Pair(false, "Proxy SOCKS5 meminta username dan password")
                } else {
                    kirimAuthSocks5(keluaran, masukan, proxy.namaPengguna, proxy.kataSandi)
                }
            }
            0xFF -> Pair(false, "Metode autentikasi SOCKS5 ditolak server")
            else -> Pair(false, "Respon metode SOCKS5 tidak dikenali")
        }
    }

    private fun kirimAuthSocks5(
        keluaran: java.io.OutputStream,
        masukan: java.io.InputStream,
        user: String,
        pass: String,
    ): Pair<Boolean, String> {
        val userBytes = user.toByteArray(Charsets.UTF_8).take(255).toByteArray()
        val passBytes = pass.toByteArray(Charsets.UTF_8).take(255).toByteArray()
        val paket = ByteArray(3 + userBytes.size + passBytes.size)
        paket[0] = 0x01
        paket[1] = userBytes.size.toByte()
        userBytes.copyInto(paket, 2)
        paket[2 + userBytes.size] = passBytes.size.toByte()
        passBytes.copyInto(paket, 3 + userBytes.size)

        keluaran.write(paket)
        keluaran.flush()

        val hasil = ByteArray(2)
        if (masukan.read(hasil) < 2) return Pair(false, "Gagal membaca respon autentikasi SOCKS5")
        return if (hasil[1] == 0x00.toByte()) {
            Pair(
                true,
                "Auth SOCKS5 valid (catatan: WebView Android ProxyController mungkin memerlukan SOCKS5 tanpa password)",
            )
        } else {
            Pair(false, "Username atau password SOCKS5 ditolak")
        }
    }

    companion object {
        private const val BATAS_WAKTU_MS = 6000
    }
}
