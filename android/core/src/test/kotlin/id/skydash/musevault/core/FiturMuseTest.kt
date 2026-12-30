package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import java.util.Base64

class FiturMuseTest {
    @Test
    fun deteksiLimitVideoMultibahasa() {
        assertNotNull(FiturMuse.deteksiLimitVideo("You reached your 7-day video generation limit."))
        assertNotNull(FiturMuse.deteksiLimitVideo("Batas pembuatan video 7 hari tercapai"))
        assertNotNull(FiturMuse.deteksiLimitVideo("视频生成已达上限"))
        assertNotNull(FiturMuse.deteksiLimitVideo("비디오 생성 한도 도달"))
        assertNull(FiturMuse.deteksiLimitVideo("Weekly limit resets on Dec 26"))
    }

    @Test
    fun ekstrakMediaDanCsvDanE2ee() {
        val urls = FiturMuse.ekstrakUrlMediaDariTeks("Output https://cdn.muse.ai/a.png dan https://cdn.muse.ai/b.mp4.")
        assertEquals(2, urls.size)

        val csv = FiturMuse.bangunCsvTrenKuota(
            listOf(BarisTrenKuota("2026-12-30", "1", "Skydash", 93, 98, "21 B", false)),
        )
        assertTrue(csv.contains("2026-12-30,1,\"Skydash\",93,98,\"21 B\",false"))

        val keyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val keyB64 = Base64.getEncoder().encodeToString(keyBytes)
        val enc = FiturMuse.enkripsiPayloadRelayB64("""{"cmd":"segarkan"}""", keyB64)
        val dec = FiturMuse.dekripsiPayloadRelayB64(enc, keyB64)
        assertEquals("""{"cmd":"segarkan"}""", dec)

        val parsed = FiturMuse.uraiUrlPairingRelay("http://192.168.1.10:8787/#k=$keyB64")
        assertNotNull(parsed)
        assertEquals("http://192.168.1.10:8787", parsed!!.first)
        assertEquals(keyB64, parsed.second)
    }
}
