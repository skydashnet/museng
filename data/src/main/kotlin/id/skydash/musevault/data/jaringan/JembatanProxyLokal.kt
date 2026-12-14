package id.skydash.musevault.data.jaringan

import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Base64

/**
 * Relay HTTP CONNECT lokal pada loopback 127.0.0.1 agar WebView Android bisa memakai
 * proxy HTTP maupun SOCKS5 beserta username/password tanpa kebocoran DNS lokal.
 */
class JembatanProxyLokal(
    private val proxyUpstream: KonfigurasiProxy,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var jobPenerima: Job? = null

    val portLokal: Int
        get() = serverSocket?.localPort ?: 0

    fun mulai(): Int {
        if (serverSocket != null && !serverSocket!!.isClosed) {
            return serverSocket!!.localPort
        }
        val ss = ServerSocket(0, 32, InetAddress.getLoopbackAddress())
        serverSocket = ss
        jobPenerima = scope.launch {
            while (!ss.isClosed) {
                val klien = runCatching { ss.accept() }.getOrNull() ?: break
                scope.launch { tanganiKlien(klien) }
            }
        }
        return ss.localPort
    }

    fun hentikan() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        jobPenerima?.cancel()
        scope.cancel()
    }

    private fun tanganiKlien(klien: Socket) {
        klien.use { soketKlien ->
            soketKlien.soTimeout = 30_000
            val masukanKlien = BufferedInputStream(soketKlien.getInputStream())
            val keluaranKlien = soketKlien.getOutputStream()

            val headerMentah = bacaBlokHeaderHttp(masukanKlien) ?: return
            val daftarBaris = headerMentah.split("\r\n")
            val barisPertama = daftarBaris.firstOrNull()?.trim().orEmpty()
            if (barisPertama.isEmpty()) return

            val bagian = barisPertama.split(" ")
            if (bagian.size < 3) return
            val metode = bagian[0].uppercase()
            val target = bagian[1]
            val versiHttp = bagian[2]

            if (metode == "CONNECT") {
                val (hostTujuan, portTujuan) = uraiHostPort(target, 443) ?: return
                val upstream = sambungKeTujuanLewatUpstream(hostTujuan, portTujuan)
                if (upstream == null) {
                    keluaranKlien.write("$versiHttp 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
                    keluaranKlien.flush()
                    return
                }
                upstream.use { soketUpstream ->
                    keluaranKlien.write("$versiHttp 200 Connection Established\r\n\r\n".toByteArray())
                    keluaranKlien.flush()
                    salinDuaArah(soketKlien, masukanKlien, keluaranKlien, soketUpstream)
                }
            } else {
                val hostHeader = daftarBaris
                    .firstOrNull { it.startsWith("Host:", ignoreCase = true) }
                    ?.substringAfter(":")?.trim()
                val (hostTujuan, portTujuan) = uraiHostPortDariUrlAtauHost(target, hostHeader) ?: return

                if (proxyUpstream.jenis == JenisProxy.HTTP) {
                    val upstream = Socket().apply {
                        soTimeout = 30_000
                        connect(InetSocketAddress(proxyUpstream.host, proxyUpstream.port), 10_000)
                    }
                    upstream.use { soketUpstream ->
                        val headerDiteruskan = sisipkanAuthProxyHttp(headerMentah, proxyUpstream)
                        soketUpstream.getOutputStream().write(headerDiteruskan.toByteArray(Charsets.ISO_8859_1))
                        soketUpstream.getOutputStream().flush()
                        salinDuaArah(soketKlien, masukanKlien, keluaranKlien, soketUpstream)
                    }
                } else {
                    val upstream = sambungKeTujuanLewatUpstream(hostTujuan, portTujuan) ?: return
                    upstream.use { soketUpstream ->
                        val headerRelatif = ubahPermintaanJadiRelatif(headerMentah)
                        soketUpstream.getOutputStream().write(headerRelatif.toByteArray(Charsets.ISO_8859_1))
                        soketUpstream.getOutputStream().flush()
                        salinDuaArah(soketKlien, masukanKlien, keluaranKlien, soketUpstream)
                    }
                }
            }
        }
    }

    private fun sambungKeTujuanLewatUpstream(hostTujuan: String, portTujuan: Int): Socket? {
        return runCatching {
            val soket = Socket()
            soket.soTimeout = 30_000
            soket.connect(InetSocketAddress(proxyUpstream.host, proxyUpstream.port), 10_000)

            val terhubung = when (proxyUpstream.jenis) {
                JenisProxy.HTTP -> bukaTunnelHttp(soket, hostTujuan, portTujuan, proxyUpstream)
                JenisProxy.SOCKS5 -> bukaTunnelSocks5(soket, hostTujuan, portTujuan, proxyUpstream)
                JenisProxy.TANPA_PROXY -> false
            }
            if (!terhubung) {
                soket.close()
                null
            } else {
                soket
            }
        }.getOrNull()
    }

    private fun salinDuaArah(
        soketKlien: Socket,
        masukanKlien: InputStream,
        keluaranKlien: OutputStream,
        soketUpstream: Socket,
    ) {
        val masukanUpstream = soketUpstream.getInputStream()
        val keluaranUpstream = soketUpstream.getOutputStream()

        val jobNaik = scope.launch {
            runCatching {
                salinAliran(masukanKlien, keluaranUpstream)
                runCatching { soketUpstream.shutdownOutput() }
            }
        }
        runCatching {
            salinAliran(masukanUpstream, keluaranKlien)
            runCatching { soketKlien.shutdownOutput() }
        }
        runCatching { jobNaik.cancel() }
    }

    private fun salinAliran(masukan: InputStream, keluaran: OutputStream) {
        val penyangga = ByteArray(16 * 1024)
        while (true) {
            val dibaca = masukan.read(penyangga)
            if (dibaca < 0) break
            if (dibaca > 0) {
                keluaran.write(penyangga, 0, dibaca)
                keluaran.flush()
            }
        }
    }

    companion object {
        fun bukaTunnelHttp(
            soket: Socket,
            hostTujuan: String,
            portTujuan: Int,
            proxy: KonfigurasiProxy,
        ): Boolean {
            val keluaran = soket.getOutputStream()
            val headerAuth = buatHeaderProxyAuth(proxy)
            val permintaan = "CONNECT $hostTujuan:$portTujuan HTTP/1.1\r\n" +
                "Host: $hostTujuan:$portTujuan\r\n" +
                headerAuth +
                "\r\n"
            keluaran.write(permintaan.toByteArray(Charsets.ISO_8859_1))
            keluaran.flush()

            val headerBalasan = bacaBlokHeaderHttp(soket.getInputStream()) ?: return false
            val barisStatus = headerBalasan.substringBefore("\r\n")
            return barisStatus.contains(" 200")
        }

        fun bukaTunnelSocks5(
            soket: Socket,
            hostTujuan: String,
            portTujuan: Int,
            proxy: KonfigurasiProxy,
        ): Boolean {
            val keluaran = soket.getOutputStream()
            val masukan = soket.getInputStream()

            val punyaAuth = proxy.namaPengguna.isNotBlank()
            val salam = if (punyaAuth) byteArrayOf(0x05, 0x02, 0x00, 0x02) else byteArrayOf(0x05, 0x01, 0x00)
            keluaran.write(salam)
            keluaran.flush()

            val balasanSalam = bacaTepat(masukan, 2) ?: return false
            if (balasanSalam[0] != 0x05.toByte()) return false

            when (balasanSalam[1].toInt() and 0xFF) {
                0x00 -> Unit
                0x02 -> {
                    if (!punyaAuth) return false
                    val userBytes = proxy.namaPengguna.toByteArray(Charsets.UTF_8).take(255).toByteArray()
                    val passBytes = proxy.kataSandi.toByteArray(Charsets.UTF_8).take(255).toByteArray()
                    val paketAuth = ByteArray(3 + userBytes.size + passBytes.size)
                    paketAuth[0] = 0x01
                    paketAuth[1] = userBytes.size.toByte()
                    userBytes.copyInto(paketAuth, 2)
                    paketAuth[2 + userBytes.size] = passBytes.size.toByte()
                    passBytes.copyInto(paketAuth, 3 + userBytes.size)
                    keluaran.write(paketAuth)
                    keluaran.flush()

                    val balasanAuth = bacaTepat(masukan, 2) ?: return false
                    if (balasanAuth[1] != 0x00.toByte()) return false
                }
                else -> return false
            }

            // ATYP 0x03 mengirim nama domain langsung agar resolusi DNS dilakukan oleh server proxy.
            val hostBytes = hostTujuan.toByteArray(Charsets.UTF_8).take(255).toByteArray()
            val paketConnect = ByteArray(7 + hostBytes.size)
            paketConnect[0] = 0x05
            paketConnect[1] = 0x01
            paketConnect[2] = 0x00
            paketConnect[3] = 0x03
            paketConnect[4] = hostBytes.size.toByte()
            hostBytes.copyInto(paketConnect, 5)
            paketConnect[5 + hostBytes.size] = ((portTujuan shr 8) and 0xFF).toByte()
            paketConnect[6 + hostBytes.size] = (portTujuan and 0xFF).toByte()

            keluaran.write(paketConnect)
            keluaran.flush()

            val kepala = bacaTepat(masukan, 4) ?: return false
            if (kepala[0] != 0x05.toByte() || kepala[1] != 0x00.toByte()) return false

            val panjangSisa = when (kepala[3].toInt() and 0xFF) {
                0x01 -> 4 + 2
                0x04 -> 16 + 2
                0x03 -> {
                    val lenByte = bacaTepat(masukan, 1) ?: return false
                    (lenByte[0].toInt() and 0xFF) + 2
                }
                else -> return false
            }
            return bacaTepat(masukan, panjangSisa) != null
        }

        private fun buatHeaderProxyAuth(proxy: KonfigurasiProxy): String {
            if (proxy.namaPengguna.isBlank()) return ""
            val kredensial = "${proxy.namaPengguna}:${proxy.kataSandi}".toByteArray(Charsets.UTF_8)
            val encoded = Base64.getEncoder().encodeToString(kredensial)
            return "Proxy-Authorization: Basic $encoded\r\n"
        }

        private fun sisipkanAuthProxyHttp(headerMentah: String, proxy: KonfigurasiProxy): String {
            val barisList = headerMentah.split("\r\n").filter {
                !it.startsWith("Proxy-Connection:", ignoreCase = true) &&
                    !it.startsWith("Connection:", ignoreCase = true) &&
                    !it.startsWith("Proxy-Authorization:", ignoreCase = true)
            }
            if (barisList.isEmpty()) return headerMentah
            val hasil = StringBuilder()
            hasil.append(barisList[0]).append("\r\n")
            val auth = buatHeaderProxyAuth(proxy)
            if (auth.isNotEmpty()) {
                hasil.append(auth)
            }
            hasil.append("Connection: close\r\n")
            for (i in 1 until barisList.size) {
                if (barisList[i].isNotEmpty()) {
                    hasil.append(barisList[i]).append("\r\n")
                }
            }
            hasil.append("\r\n")
            return hasil.toString()
        }

        private fun ubahPermintaanJadiRelatif(headerMentah: String): String {
            val akhirBaris = headerMentah.indexOf("\r\n")
            if (akhirBaris < 0) return headerMentah
            val barisPertama = headerMentah.substring(0, akhirBaris)
            val bagian = barisPertama.split(" ")
            if (bagian.size < 3) return headerMentah
            val url = bagian[1]
            val pathRelatif = runCatching {
                val u = java.net.URI.create(url)
                val p = u.rawPath?.ifEmpty { "/" } ?: "/"
                if (u.rawQuery.isNullOrEmpty()) p else "$p?${u.rawQuery}"
            }.getOrDefault(url)
            return "${bagian[0]} $pathRelatif ${bagian[2]}" + headerMentah.substring(akhirBaris)
        }

        internal fun uraiHostPort(target: String, portDefault: Int): Pair<String, Int>? {
            val bersih = target.trim()
            if (bersih.isEmpty()) return null
            if (bersih.startsWith("[")) {
                val tutup = bersih.indexOf(']')
                if (tutup < 0) return null
                val host = bersih.substring(1, tutup)
                val port = bersih.substring(tutup + 1).removePrefix(":").toIntOrNull() ?: portDefault
                return host to port
            }
            val titikDua = bersih.lastIndexOf(':')
            return if (titikDua > 0) {
                val host = bersih.substring(0, titikDua)
                val port = bersih.substring(titikDua + 1).toIntOrNull() ?: portDefault
                host to port
            } else {
                bersih to portDefault
            }
        }

        private fun uraiHostPortDariUrlAtauHost(target: String, hostHeader: String?): Pair<String, Int>? {
            runCatching {
                val uri = java.net.URI.create(target)
                val host = uri.host
                if (!host.isNullOrBlank()) {
                    val port = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
                    return host to port
                }
            }
            return hostHeader?.let { uraiHostPort(it, 80) }
        }

        private fun bacaBlokHeaderHttp(masukan: InputStream): String? {
            val penyangga = ByteArrayOutputStream()
            var cocok = 0
            while (penyangga.size() < 32 * 1024) {
                val b = masukan.read()
                if (b < 0) return null
                penyangga.write(b)
                cocok = when {
                    b == '\r'.code && (cocok == 0 || cocok == 2) -> cocok + 1
                    b == '\n'.code && (cocok == 1 || cocok == 3) -> cocok + 1
                    b == '\r'.code -> 1
                    else -> 0
                }
                if (cocok == 4) {
                    return penyangga.toString(Charsets.ISO_8859_1.name())
                }
            }
            throw IOException("Header HTTP terlalu panjang")
        }

        private fun bacaTepat(masukan: InputStream, panjang: Int): ByteArray? {
            val hasil = ByteArray(panjang)
            var terisi = 0
            while (terisi < panjang) {
                val n = masukan.read(hasil, terisi, panjang - terisi)
                if (n < 0) return null
                terisi += n
            }
            return hasil
        }
    }
}
