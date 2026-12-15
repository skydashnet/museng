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
                "sameSite": "lax",
                "expirationDate": 1797209668.5
              },
              {
                "domain": "muse.ai",
                "name": "__Host-csrf",
                "value": "csrf_val",
                "path": "/auth",
                "hostOnly": true,
                "secure": false,
                "sameSite": "strict"
              },
              {
                "domain": ".muse.ai",
                "name": "theme",
                "value": "dark",
                "path": "/",
                "secure": true,
                "sameSite": "unspecified"
              }
            ]
        """.trimIndent()

        val hasil = PenguraiCookieSesi.urai(json)
        assertEquals(3, hasil.size)
        assertEquals("https://muse.ai/", hasil[0].urlOrigin)
        assertTrue(hasil[0].httpOnly)
        assertEquals(1797209668L, hasil[0].kedaluwarsaDetik)
        assertEquals("Lax", hasil[0].sameSite)

        val headerNormal = PenguraiCookieSesi.buatHeaderSetCookie(hasil[0])
        assertTrue(headerNormal.contains("session_id=tok123"))
        assertTrue(headerNormal.contains("Domain=.muse.ai"))
        assertTrue(headerNormal.contains("HttpOnly"))
        assertTrue(headerNormal.contains("Secure"))
        assertTrue(headerNormal.contains("SameSite=Lax"))

        val headerHost = PenguraiCookieSesi.buatHeaderSetCookie(hasil[1])
        assertFalse(headerHost.contains("Domain="))
        assertTrue(headerHost.contains("Path=/"))
        assertTrue(headerHost.contains("Secure"))
        assertTrue(headerHost.contains("SameSite=Strict"))

        val headerTheme = PenguraiCookieSesi.buatHeaderSetCookie(hasil[2])
        assertFalse(headerTheme.contains("SameSite="))
    }

    @Test
    fun uraiNetscapeDanHeaderCookie_menghasilkanEntriValid() {
        val netscape = """
            # Netscape HTTP Cookie File
            #HttpOnly_.meta.com	TRUE	/	TRUE	1797209668.5	datr	abc_datr
            muse.ai	FALSE	/chat	TRUE	0	pref	dark
        """.trimIndent()
        val dariNetscape = PenguraiCookieSesi.urai(netscape)
        assertEquals(2, dariNetscape.size)
        assertTrue(dariNetscape[0].httpOnly)
        assertEquals("https://meta.com/", dariNetscape[0].urlOrigin)
        assertEquals(1797209668L, dariNetscape[0].kedaluwarsaDetik)
        assertEquals("pref", dariNetscape[1].nama)
        assertEquals("https://muse.ai/chat", dariNetscape[1].urlOrigin)
        assertTrue(dariNetscape[1].sesi)

        val dariHeader = PenguraiCookieSesi.urai("Cookie: a=1; b=hello=world")
        assertEquals(2, dariHeader.size)
        assertEquals("1", dariHeader[0].nilai)
        assertEquals("hello=world", dariHeader[1].nilai)
        assertEquals("https://muse.ai/", dariHeader[0].urlOrigin)
        assertFalse(dariHeader[0].hostOnly)
        assertEquals(".muse.ai", dariHeader[0].domain)
    }

    @Test
    fun uraiJsonBomSameSiteNoneDanKedaluwarsa_diperlakukanDenganAman() {
        val json = "\uFEFF" + """
            [
              {
                "domain": ".meta.com",
                "name": "c_cross",
                "value": "val1",
                "path": "/",
                "secure": false,
                "sameSite": "no_restriction",
                "expirationDate": 1830261144000
              },
              {
                "domain": ".muse.ai",
                "name": "lama",
                "value": "old",
                "expirationDate": 1000000
              }
            ]
        """.trimIndent()
        val hasil = PenguraiCookieSesi.urai(json)
        assertEquals(2, hasil.size)
        val headerCross = PenguraiCookieSesi.buatHeaderSetCookie(hasil[0])
        assertTrue(headerCross.contains("Secure"))
        assertTrue(headerCross.contains("SameSite=None"))
        assertEquals(1830261144L, hasil[0].kedaluwarsaDetik)
        assertFalse(PenguraiCookieSesi.apakahKedaluwarsa(hasil[0], sekarangDetik = 1790000000L))
        assertTrue(PenguraiCookieSesi.apakahKedaluwarsa(hasil[1], sekarangDetik = 1790000000L))
    }
}
