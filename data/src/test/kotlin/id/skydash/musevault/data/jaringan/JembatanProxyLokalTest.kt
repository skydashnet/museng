package id.skydash.musevault.data.jaringan

import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class JembatanProxyLokalTest {

    @Test
    fun relayConnectLewatSocks5DenganAuth_meneruskanDataDuaArah() {
        val targetEcho = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val fakeSocks = ServerSocket(0, 1, InetAddress.getLoopbackAddress())

        val threadEcho = thread {
            targetEcho.accept().use { s ->
                val buf = ByteArray(64)
                val n = s.getInputStream().read(buf)
                if (n > 0) {
                    s.getOutputStream().write(buf, 0, n)
                    s.getOutputStream().flush()
                }
            }
        }

        val threadSocks = thread {
            fakeSocks.accept().use { s ->
                val inp = s.getInputStream()
                val out = s.getOutputStream()

                val salam = ByteArray(4)
                inp.read(salam)
                assertEquals(0x05.toByte(), salam[0])
                out.write(byteArrayOf(0x05, 0x02))
                out.flush()

                val authVer = inp.read()
                assertEquals(0x01, authVer)
                val uLen = inp.read()
                val user = ByteArray(uLen).also { inp.read(it) }.toString(Charsets.UTF_8)
                val pLen = inp.read()
                val pass = ByteArray(pLen).also { inp.read(it) }.toString(Charsets.UTF_8)
                assertEquals("skydash", user)
                assertEquals("rahasia", pass)
                out.write(byteArrayOf(0x01, 0x00))
                out.flush()

                val reqHead = ByteArray(4).also { inp.read(it) }
                assertEquals(0x03.toByte(), reqHead[3])
                val domainLen = inp.read()
                val domain = ByteArray(domainLen).also { inp.read(it) }.toString(Charsets.UTF_8)
                val portHi = inp.read()
                val portLo = inp.read()
                val port = (portHi shl 8) or portLo
                assertEquals("muse.test", domain)
                assertEquals(targetEcho.localPort, port)

                out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 0))
                out.flush()

                Socket("127.0.0.1", port).use { realTarget ->
                    val t1 = thread {
                        val b = ByteArray(64)
                        val r = inp.read(b)
                        if (r > 0) {
                            realTarget.getOutputStream().write(b, 0, r)
                            realTarget.getOutputStream().flush()
                        }
                    }
                    val b2 = ByteArray(64)
                    val r2 = realTarget.getInputStream().read(b2)
                    if (r2 > 0) {
                        out.write(b2, 0, r2)
                        out.flush()
                    }
                    t1.join(1000)
                }
            }
        }

        val jembatan = JembatanProxyLokal(
            KonfigurasiProxy(
                jenis = JenisProxy.SOCKS5,
                host = "127.0.0.1",
                port = fakeSocks.localPort,
                namaPengguna = "skydash",
                kataSandi = "rahasia",
            ),
        )
        val portLokal = jembatan.mulai()
        try {
            Socket("127.0.0.1", portLokal).use { klien ->
                klien.soTimeout = 3000
                val out = klien.getOutputStream()
                val inp = klien.getInputStream()
                out.write("CONNECT muse.test:${targetEcho.localPort} HTTP/1.1\r\nHost: muse.test:${targetEcho.localPort}\r\n\r\n".toByteArray())
                out.flush()

                val balasan = ByteArrayOutputStream()
                while (true) {
                    val b = inp.read()
                    if (b < 0) break
                    balasan.write(b)
                    if (balasan.toString(Charsets.ISO_8859_1.name()).endsWith("\r\n\r\n")) break
                }
                assertTrue(balasan.toString().contains("200 Connection Established"))

                out.write("PING_MUSE".toByteArray())
                out.flush()
                val echoBuf = ByteArray(9)
                var total = 0
                while (total < 9) {
                    val r = inp.read(echoBuf, total, 9 - total)
                    if (r < 0) break
                    total += r
                }
                assertEquals("PING_MUSE", String(echoBuf, 0, total))
            }
        } finally {
            jembatan.hentikan()
            threadSocks.join(2000)
            threadEcho.join(2000)
            fakeSocks.close()
            targetEcho.close()
        }
    }

    @Test
    fun relayConnectLewatHttpDenganAuth_mencobaUlangSaatUpstream429DanParalel() {
        val targetEcho = ServerSocket(0, 16, InetAddress.getByAddress("127.0.0.1", byteArrayOf(127, 0, 0, 1)))
        val fakeHttpProxy = ServerSocket(0, 16, InetAddress.getByAddress("127.0.0.1", byteArrayOf(127, 0, 0, 1)))
        val jumlahPercobaan = AtomicInteger(0)
        val aktif = AtomicBoolean(true)

        val threadEcho = thread {
            while (aktif.get()) {
                val klien = runCatching { targetEcho.accept() }.getOrNull() ?: break
                thread {
                    klien.use { s ->
                        val buf = ByteArray(64)
                        val n = s.getInputStream().read(buf)
                        if (n > 0) {
                            s.getOutputStream().write(buf, 0, n)
                            s.getOutputStream().flush()
                        }
                    }
                }
            }
        }

        val threadProxy = thread {
            while (aktif.get()) {
                val klien = runCatching { fakeHttpProxy.accept() }.getOrNull() ?: break
                thread {
                    klien.use { s ->
                        val inp = s.getInputStream()
                        val out = s.getOutputStream()
                        val headerBuf = ByteArrayOutputStream()
                        while (true) {
                            val b = inp.read()
                            if (b < 0) break
                            headerBuf.write(b)
                            if (headerBuf.toString(Charsets.ISO_8859_1.name()).endsWith("\r\n\r\n")) break
                        }
                        val headerText = headerBuf.toString(Charsets.ISO_8859_1.name())
                        assertTrue(headerText.contains("Proxy-Authorization: Basic "))

                        val ke = jumlahPercobaan.incrementAndGet()
                        if (ke == 1) {
                            out.write("HTTP/1.1 429 Too Many Requests\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                            out.flush()
                            return@use
                        }

                        out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                        out.flush()
                        Socket("127.0.0.1", targetEcho.localPort).use { realTarget ->
                            val t1 = thread {
                                runCatching {
                                    val b = ByteArray(64)
                                    while (true) {
                                        val r = inp.read(b)
                                        if (r < 0) break
                                        realTarget.getOutputStream().write(b, 0, r)
                                        realTarget.getOutputStream().flush()
                                    }
                                }
                            }
                            val b2 = ByteArray(64)
                            while (true) {
                                val r2 = realTarget.getInputStream().read(b2)
                                if (r2 < 0) break
                                out.write(b2, 0, r2)
                                out.flush()
                            }
                            t1.join(1000)
                        }
                    }
                }
            }
        }

        val jembatan = JembatanProxyLokal(
            KonfigurasiProxy(
                jenis = JenisProxy.HTTP,
                host = "127.0.0.1",
                port = fakeHttpProxy.localPort,
                namaPengguna = "user_uji",
                kataSandi = "pass_uji",
            ),
        )
        val portLokal = jembatan.mulai()
        try {
            val jumlahKlien = 6
            val latch = CountDownLatch(jumlahKlien)
            val suksesCount = AtomicInteger(0)

            repeat(jumlahKlien) { idx ->
                thread {
                    try {
                        Socket("127.0.0.1", portLokal).use { klien ->
                            klien.soTimeout = 5000
                            val out = klien.getOutputStream()
                            val inp = klien.getInputStream()
                            out.write("CONNECT muse.test:${targetEcho.localPort} HTTP/1.1\r\nHost: muse.test:${targetEcho.localPort}\r\n\r\n".toByteArray())
                            out.flush()

                            val balasan = ByteArrayOutputStream()
                            while (true) {
                                val b = inp.read()
                                if (b < 0) break
                                balasan.write(b)
                                if (balasan.toString(Charsets.ISO_8859_1.name()).endsWith("\r\n\r\n")) break
                            }
                            if (balasan.toString().contains("200 Connection Established")) {
                                val payload = "OK_$idx".toByteArray()
                                out.write(payload)
                                out.flush()
                                val echoBuf = ByteArray(payload.size)
                                var total = 0
                                while (total < payload.size) {
                                    val r = inp.read(echoBuf, total, payload.size - total)
                                    if (r < 0) break
                                    total += r
                                }
                                if (String(echoBuf, 0, total) == "OK_$idx") {
                                    suksesCount.incrementAndGet()
                                }
                            }
                        }
                    } finally {
                        latch.countDown()
                    }
                }
            }

            assertTrue(latch.await(10, TimeUnit.SECONDS))
            assertEquals(jumlahKlien, suksesCount.get())
            assertTrue(jumlahPercobaan.get() >= jumlahKlien + 1)
        } finally {
            aktif.set(false)
            jembatan.hentikan()
            fakeHttpProxy.close()
            targetEcho.close()
            threadProxy.join(2000)
            threadEcho.join(2000)
        }
    }
}
