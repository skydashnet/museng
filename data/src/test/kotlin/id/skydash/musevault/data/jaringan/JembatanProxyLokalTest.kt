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
}
