package id.skydash.musevault.data.keamanan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.AEADBadTagException

class KriptoCadanganTest {

    @Test
    fun enkripsiDanDekripsiPayload_kembaliSamaPersis() {
        val jsonAsli = """{"versi":1,"daftarAkun":[{"id":"1","alias":"Uji"}]}"""
        val terenkripsi = KriptoCadangan.enkripsiPayload(jsonAsli, "rahasia-kuat")
        val hasilDekripsi = KriptoCadangan.dekripsiPayload(terenkripsi, "rahasia-kuat")
        assertEquals(jsonAsli, hasilDekripsi)
    }

    @Test
    fun dekripsiPayloadDenganSandiSalah_gagalTagAead() {
        val terenkripsi = KriptoCadangan.enkripsiPayload("data-sensitif", "sandi-benar")
        assertThrows(AEADBadTagException::class.java) {
            KriptoCadangan.dekripsiPayload(terenkripsi, "sandi-salah")
        }
    }

    @Test
    fun hashPin_konsistenUntukSaltSamaDanBerbedaUntukSaltLain() {
        val salt1 = KriptoCadangan.buatSaltPin()
        val salt2 = KriptoCadangan.buatSaltPin()
        assertEquals(KriptoCadangan.hitungHashPin("2580", salt1), KriptoCadangan.hitungHashPin("2580", salt1))
        assertNotEquals(KriptoCadangan.hitungHashPin("2580", salt1), KriptoCadangan.hitungHashPin("2580", salt2))
    }
}
