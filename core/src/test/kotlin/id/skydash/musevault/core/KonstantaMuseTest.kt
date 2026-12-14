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
}
