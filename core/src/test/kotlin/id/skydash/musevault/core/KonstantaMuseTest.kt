package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Test

class KonstantaMuseTest {
    @Test
    fun buatSuffixDirektori_membersihkanKarakterTidakValid() {
        assertEquals("muse_akun-1_A", KonstantaMuse.buatSuffixDirektori("akun-1_A!@#"))
        assertEquals("muse_default", KonstantaMuse.buatSuffixDirektori("   "))
    }

    @Test
    fun normalisasiUrlAwal_menambahHttpsSaatKosongAtauTanpaSkema() {
        assertEquals(KonstantaMuse.URL_BAWAAN_MUSE, KonstantaMuse.normalisasiUrlAwal("  "))
        assertEquals("https://muse.ai/chat", KonstantaMuse.normalisasiUrlAwal("muse.ai/chat"))
        assertEquals("https://muse.ai", KonstantaMuse.normalisasiUrlAwal("https://muse.ai"))
    }

    @Test
    fun bersihkanUserAgentWebView_menghapusPenandaWvDanVersion() {
        val asli = "Mozilla/5.0 (Linux; Android 15; 24040RN64Y Build/AP3A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/158.0.0.0 Mobile Safari/537.36"
        val bersih = KonstantaMuse.bersihkanUserAgentWebView(asli)
        assertEquals(
            "Mozilla/5.0 (Linux; Android 15; 24040RN64Y Build/AP3A) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/158.0.0.0 Mobile Safari/537.36",
            bersih,
        )
    }
}
