package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PemilihMimeWebTest {
    @Test
    fun normalisasiMimeFileChooser_mengatasiTipeCampuranDanKosong() {
        assertEquals("*/*", PemilihMimeWeb.normalisasiMimeFileChooser(null))
        assertEquals("*/*", PemilihMimeWeb.normalisasiMimeFileChooser(arrayOf("image/*", ".pdf", ".docx")))
        assertEquals("image/*", PemilihMimeWeb.normalisasiMimeFileChooser(arrayOf("image/png, .jpg")))
        assertEquals("video/*", PemilihMimeWeb.normalisasiMimeFileChooser(arrayOf("video/mp4", ".mov")))
        assertEquals("audio/*", PemilihMimeWeb.normalisasiMimeFileChooser(arrayOf(".mp3", "audio/wav")))
    }

    @Test
    fun apakahSkemaInternal_danOriginMuse_bekerjaSesuaiAturan() {
        assertTrue(PemilihMimeWeb.apakahSkemaInternal("https"))
        assertTrue(PemilihMimeWeb.apakahSkemaInternal("blob"))
        assertTrue(PemilihMimeWeb.apakahSkemaInternal("about"))
        assertFalse(PemilihMimeWeb.apakahSkemaInternal("intent"))

        assertTrue(PemilihMimeWeb.apakahOriginMuseDipercaya("https://muse.ai"))
        assertTrue(PemilihMimeWeb.apakahOriginMuseDipercaya("https://chat.muse.ai/thread/1"))
        assertFalse(PemilihMimeWeb.apakahOriginMuseDipercaya("http://muse.ai"))
        assertFalse(PemilihMimeWeb.apakahOriginMuseDipercaya("https://evil-muse.ai"))

        assertTrue(PemilihMimeWeb.apakahHostDalamAplikasi("https://muse.ai/login"))
        assertTrue(PemilihMimeWeb.apakahHostDalamAplikasi("https://accounts.google.com/o/oauth2"))
        assertTrue(PemilihMimeWeb.apakahHostDalamAplikasi("https://m.facebook.com/login.php"))
        assertTrue(PemilihMimeWeb.apakahHostDalamAplikasi("https://challenges.cloudflare.com/cdn-cgi"))
        assertTrue(PemilihMimeWeb.apakahHostDalamAplikasi("blob:https://muse.ai/1234"))
        assertFalse(PemilihMimeWeb.apakahHostDalamAplikasi("https://github.com/fallahibagaskara"))
        assertFalse(PemilihMimeWeb.apakahHostDalamAplikasi("intent://scan/#Intent;end"))
    }
}
