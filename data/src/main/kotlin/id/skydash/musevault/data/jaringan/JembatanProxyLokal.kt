package id.skydash.musevault.data.jaringan

import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Relay HTTP CONNECT lokal pada loopback IPv4 127.0.0.1 agar WebView Android bisa memakai
 * proxy HTTP maupun SOCKS5 beserta username/password tanpa kebocoran DNS lokal.
 */
class JembatanProxyLokal(
    private val proxyUpstream: KonfigurasiProxy,
    private val saatKesalahanRelay: ((String) -> Unit)? = null,
) {
    @Volatile
    private var berjalan = false

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var executorRelay: ExecutorService? = null

    @Volatile
    var kesalahanTerakhir: String? = null
        private set

    private val daftarSoketAktif = ConcurrentHashMap.newKeySet<Socket>()

    val portLokal: Int
        get() = serverSocket?.localPort ?: 0

    @Synchronized
    fun mulai(): Int {
        val ssAda = serverSocket
        if (berjalan && ssAda != null && !ssAda.isClosed) {
            return ssAda.localPort
        }

        kesalahanTerakhir = null
        val alamatIpv4 = InetAddress.getByAddress("127.0.0.1", byteArrayOf(127, 0, 0, 1))
        val ss = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(alamatIpv4, 0), 128)
        }
        val nomorThread = AtomicInteger(1)
        val executor = Executors.newCachedThreadPool(
            ThreadFactory { tugas ->
                Thread(tugas, "MuseProxyRelay-${nomorThread.getAndIncrement()}").apply {
                    isDaemon = true
                }
            },
        )

        serverSocket = ss
        executorRelay = executor
        berjalan = true

        val sinyalSiap = CountDownLatch(1)
        executor.execute {
            sinyalSiap.countDown()
            while (berjalan && !ss.isClosed) {
                try {
                    val klien = ss.accept()
                    if (!berjalan || ss.isClosed) {
                        tutupDiam(klien)
                        break
                    }
                    executor.execute { tanganiKlien(klien) }
                } catch (error: IOException) {
                    if (berjalan && !ss.isClosed) {
                        kesalahanTerakhir = error.message ?: "Gagal menerima koneksi lokal"
                    }
                } catch (_: Throwable) {
                    if (!berjalan || ss.isClosed) break
                }
            }
        }
        runCatching { sinyalSiap.await(2, TimeUnit.SECONDS) }
        return ss.localPort
    }

    @Synchronized
    fun hentikan() {
        berjalan = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        daftarSoketAktif.forEach { tutupDiam(it) }
        daftarSoketAktif.clear()
        executorRelay?.shutdownNow()
        executorRelay = null
    }

    private fun tanganiKlien(klien: Socket) {
        daftarSoketAktif.add(klien)
        try {
            klien.tcpNoDelay = true
            klien.soTimeout = BATAS_HANDSHAKE_MS
            val masukanKlien = BufferedInputStream(klien.getInputStream())
            val keluaranKlien = klien.getOutputStream()

            val headerMentah = bacaBlokHeaderHttp(masukanKlien) ?: return
            val daftarBaris = headerMentah.split("\r\n")
            val barisPertama = daftarBaris.firstOrNull()?.trim().orEmpty()
            if (barisPertama.isEmpty()) return

            val bagian = barisPertama.split(" ").filter { it.isNotEmpty() }
            if (bagian.size < 3) return
            val metode = bagian[0].uppercase()
            val target = bagian[1]
            val versiHttp = bagian[2]

            if (metode == "CONNECT") {
                val (hostTujuan, portTujuan) = uraiHostPort(target, 443) ?: return
                val hasilUpstream = sambungKeTujuanLewatUpstream(hostTujuan, portTujuan)
                val upstream = hasilUpstream.soket
                if (upstream == null) {
                    val pesanGagal = hasilUpstream.alasanGagal ?: "Gagal membuka tunnel upstream"
                    kesalahanTerakhir = pesanGagal
                    saatKesalahanRelay?.invoke("CONNECT $hostTujuan:$portTujuan gagal: $pesanGagal")
                    runCatching {
                        keluaranKlien.write("$versiHttp 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
                        keluaranKlien.flush()
                    }
                    return
                }
                daftarSoketAktif.add(upstream)
                try {
                    keluaranKlien.write("$versiHttp 200 Connection Established\r\n\r\n".toByteArray())
                    keluaranKlien.flush()
                    klien.soTimeout = 0
                    upstream.soTimeout = 0
                    salinDuaArah(klien, masukanKlien, keluaranKlien, upstream)
                } finally {
                    daftarSoketAktif.remove(upstream)
                    tutupDiam(upstream)
                }
            } else {
                val hostHeader = daftarBaris
                    .firstOrNull { it.startsWith("Host:", ignoreCase = true) }
                    ?.substringAfter(":")?.trim()
                val (hostTujuan, portTujuan) = uraiHostPortDariUrlAtauHost(target, hostHeader) ?: return

                if (proxyUpstream.jenis == JenisProxy.HTTP) {
                    val upstream = Socket().apply {
                        tcpNoDelay = true
                        soTimeout = BATAS_HANDSHAKE_MS
                        connect(InetSocketAddress(proxyUpstream.host, proxyUpstream.port), BATAS_KONEK_MS)
                    }
                    daftarSoketAktif.add(upstream)
                    try {
                        val headerDiteruskan = sisipkanAuthProxyHttp(headerMentah, proxyUpstream)
                        upstream.getOutputStream().write(headerDiteruskan.toByteArray(Charsets.ISO_8859_1))
                        upstream.getOutputStream().flush()
                        klien.soTimeout = 0
                        upstream.soTimeout = 0
                        salinDuaArah(klien, masukanKlien, keluaranKlien, upstream)
                    } finally {
                        daftarSoketAktif.remove(upstream)
                        tutupDiam(upstream)
                    }
                } else {
                    val upstream = sambungKeTujuanLewatUpstream(hostTujuan, portTujuan).soket ?: return
                    daftarSoketAktif.add(upstream)
                    try {
                        val headerRelatif = ubahPermintaanJadiRelatif(headerMentah)
                        upstream.getOutputStream().write(headerRelatif.toByteArray(Charsets.ISO_8859_1))
                        upstream.getOutputStream().flush()
                        klien.soTimeout = 0
                        upstream.soTimeout = 0
                        salinDuaArah(klien, masukanKlien, keluaranKlien, upstream)
                    } finally {
                        daftarSoketAktif.remove(upstream)
                        tutupDiam(upstream)
                    }
                }
            }
        } catch (error: IOException) {
            if (berjalan) {
                val pesan = error.message ?: "Gangguan koneksi relay"
                kesalahanTerakhir = pesan
                saatKesalahanRelay?.invoke("Relay IO error: $pesan")
            }
        } catch (_: Throwable) {
            // Abaikan error tak terduga per koneksi agar loop relay tetap hidup.
        } finally {
            daftarSoketAktif.remove(klien)
            tutupDiam(klien)
        }
    }

    private data class HasilSambungUpstream(
        val soket: Socket? = null,
        val alasanGagal: String? = null,
    )

    private fun sambungKeTujuanLewatUpstream(hostTujuan: String, portTujuan: Int): HasilSambungUpstream {
        val jedaUlangMs = longArrayOf(0L, 250L, 650L, 1200L)
        var alasanTerakhir: String? = null

        for (indeks in jedaUlangMs.indices) {
            if (!berjalan) return HasilSambungUpstream(null, "Relay dihentikan")
            if (jedaUlangMs[indeks] > 0L) {
                runCatching { Thread.sleep(jedaUlangMs[indeks]) }
            }
            var soket: Socket? = null
            try {
                soket = Socket().apply {
                    tcpNoDelay = true
                    soTimeout = BATAS_HANDSHAKE_MS
                    connect(InetSocketAddress(proxyUpstream.host, proxyUpstream.port), BATAS_KONEK_MS)
                }
                when (proxyUpstream.jenis) {
                    JenisProxy.HTTP -> {
                        val status = bukaTunnelHttpDenganStatus(soket, hostTujuan, portTujuan, proxyUpstream)
                        if (status == 200) {
                            return HasilSambungUpstream(soket = soket)
                        }
                        tutupDiam(soket)
                        alasanTerakhir = "Upstream HTTP mengembalikan status $status"
                        if (status != 429 && status != 503) {
                            return HasilSambungUpstream(null, alasanTerakhir)
                        }
                    }
                    JenisProxy.SOCKS5 -> {
                        if (bukaTunnelSocks5(soket, hostTujuan, portTujuan, proxyUpstream)) {
                            return HasilSambungUpstream(soket = soket)
                        }
                        tutupDiam(soket)
                        return HasilSambungUpstream(null, "Upstream SOCKS5 menolak koneksi")
                    }
                    JenisProxy.TANPA_PROXY -> {
                        tutupDiam(soket)
                        return HasilSambungUpstream(null, "Proxy nonaktif")
                    }
                }
            } catch (error: IOException) {
                tutupDiam(soket)
                alasanTerakhir = error.message ?: "Gagal menyambung ke upstream"
            }
        }
        return HasilSambungUpstream(null, alasanTerakhir)
    }

    private fun salinDuaArah(
        soketKlien: Socket,
        masukanKlien: InputStream,
        keluaranKlien: OutputStream,
        soketUpstream: Socket,
    ) {
        val masukanUpstream = soketUpstream.getInputStream()
        val keluaranUpstream = soketUpstream.getOutputStream()
        val executor = executorRelay ?: return
        val selesai = CountDownLatch(2)

        executor.execute {
            try {
                salinAliran(masukanKlien, keluaranUpstream)
                runCatching { soketUpstream.shutdownOutput() }
                runCatching { soketUpstream.soTimeout = 1_500 }
            } catch (_: IOException) {
                tutupDiam(soketUpstream)
            } finally {
                selesai.countDown()
            }
        }

        try {
            salinAliran(masukanUpstream, keluaranKlien)
            runCatching { soketKlien.shutdownOutput() }
            runCatching { soketKlien.soTimeout = 1_500 }
        } catch (_: IOException) {
            tutupDiam(soketKlien)
        } finally {
            selesai.countDown()
        }

        runCatching { selesai.await(2, TimeUnit.SECONDS) }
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

    private fun tutupDiam(soket: Socket?) {
        if (soket != null) {
            runCatching { soket.close() }
        }
    }

    companion object {
        private const val BATAS_KONEK_MS = 10_000
        private const val BATAS_HANDSHAKE_MS = 15_000

        fun bukaTunnelHttp(
            soket: Socket,
            hostTujuan: String,
            portTujuan: Int,
            proxy: KonfigurasiProxy,
        ): Boolean = bukaTunnelHttpDenganStatus(soket, hostTujuan, portTujuan, proxy) == 200

        internal fun bukaTunnelHttpDenganStatus(
            soket: Socket,
            hostTujuan: String,
            portTujuan: Int,
            proxy: KonfigurasiProxy,
        ): Int {
            val keluaran = soket.getOutputStream()
            val headerAuth = buatHeaderProxyAuth(proxy)
            val permintaan = "CONNECT $hostTujuan:$portTujuan HTTP/1.1\r\n" +
                "Host: $hostTujuan:$portTujuan\r\n" +
                headerAuth +
                "\r\n"
            keluaran.write(permintaan.toByteArray(Charsets.ISO_8859_1))
            keluaran.flush()

            val headerBalasan = bacaBlokHeaderHttp(soket.getInputStream()) ?: return 0
            val barisStatus = headerBalasan.substringBefore("\r\n").trim()
            val kode = barisStatus.split(" ").filter { it.isNotEmpty() }.getOrNull(1)?.toIntOrNull()
            return kode ?: if (barisStatus.contains(" 200")) 200 else 0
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
