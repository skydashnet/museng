package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PenguraiCookieSesiTest {

    @Test
    fun uraiJsonCookieEditor_mengekstrakDomainHttpOnlyDanHostPrefix() {
        val json = """
            [
              {
                "domain": ".muse.ai",
                "name": "session_id",
                "value": "tok123",
                "path": "/",
                "httpOnly": true,
                "secure": true,
                "expirationDate": 1797209668.5
              },
              {
                "domain": "muse.ai",
                "name": "__Host-csrf",
                "value": "csrf_val",
                "path": "/auth",
                "hostOnly": true,
                "secure": false
              }
            ]
        """.trimIndent()

        val hasil = PenguraiCookieSesi.urai(json)
        assertEquals(2, hasil.size)
        assertEquals("https://muse.ai", hasil[0].urlOrigin)
        assertTrue(hasil[0].httpOnly)
        assertEquals(1797209668L, hasil[0].kedaluwarsaDetik)

        val headerNormal = PenguraiCookieSesi.buatHeaderSetCookie(hasil[0])
        assertTrue(headerNormal.contains("session_id=tok123"))
        assertTrue(headerNormal.contains("Domain=.muse.ai"))
        assertTrue(headerNormal.contains("HttpOnly"))
        assertTrue(headerNormal.contains("Secure"))

        val headerHost = PenguraiCookieSesi.buatHeaderSetCookie(hasil[1])
        assertFalse(headerHost.contains("Domain="))
        assertTrue(headerHost.contains("Path=/"))
        assertTrue(headerHost.contains("Secure"))
    }

    @Test
    fun uraiNetscapeDanHeaderCookie_menghasilkanEntriValid() {
        val netscape = """
            # Netscape HTTP Cookie File
            #HttpOnly_.meta.com	TRUE	/	TRUE	1797209668	datr	abc_datr
            muse.ai	FALSE	/chat	TRUE	0	pref	dark
        """.trimIndent()
        val dariNetscape = PenguraiCookieSesi.urai(netscape)
        assertEquals(2, dariNetscape.size)
        assertTrue(dariNetscape[0].httpOnly)
        assertEquals("https://meta.com", dariNetscape[0].urlOrigin)
        assertEquals("pref", dariNetscape[1].nama)

        val dariHeader = PenguraiCookieSesi.urai("Cookie: a=1; b=hello=world")
        assertEquals(2, dariHeader.size)
        assertEquals("1", dariHeader[0].nilai)
        assertEquals("hello=world", dariHeader[1].nilai)
        assertEquals("https://muse.ai", dariHeader[0].urlOrigin)
    }
}
