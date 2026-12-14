package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PenguraiUrlProxyTest {
    @Test
    fun urai_mendukungFormatUrlAuthDanHostPortUserPass() {
        val httpAuth = PenguraiUrlProxy.urai("http://user123:pass456@104.167.19.3:3129")
        assertNotNull(httpAuth)
        assertEquals("HTTP", httpAuth!!.jenisNama)
        assertEquals("104.167.19.3", httpAuth.host)
        assertEquals(3129, httpAuth.port)
        assertEquals("user123", httpAuth.namaPengguna)
        assertEquals("pass456", httpAuth.kataSandi)

        val socksAuth = PenguraiUrlProxy.urai("socks5://u:p@127.0.0.1:10808")
        assertNotNull(socksAuth)
        assertEquals("SOCKS5", socksAuth!!.jenisNama)

        val empatBagian = PenguraiUrlProxy.urai("104.167.19.3:3129:user123:pass456")
        assertNotNull(empatBagian)
        assertEquals("HTTP", empatBagian!!.jenisNama)
        assertEquals("user123", empatBagian.namaPengguna)

        assertNull(PenguraiUrlProxy.urai("tidak-valid"))
    }
}
