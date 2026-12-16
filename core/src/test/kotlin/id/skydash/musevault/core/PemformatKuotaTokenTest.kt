package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PemformatKuotaTokenTest {

    @Test
    fun ringkasanTokenEkstra_memakaiDataLangsungJikaKonsistenDanFormatIndonesia() {
        val hasil = PemformatKuotaToken.ringkasanTokenEkstra(
            totalTokenEkstra = "21.4 M",
            sisaTokenEkstra = "21 M",
            infoKuotaEkstra = "2% digunakan (sisa 21 M token)",
            persenKuotaEkstra = 2,
        )
        assertEquals("21.4 Jt", hasil?.totalTeks)
        assertEquals("21 Jt", hasil?.sisaTeks)
        assertEquals(2, hasil?.persenTerpakai)
    }

    @Test
    fun ringkasanTokenEkstra_memprioritaskanTeksUiSaatFieldMentahBedaSkalaJauh() {
        val hasil = PemformatKuotaToken.ringkasanTokenEkstra(
            totalTokenEkstra = "520 M",
            sisaTokenEkstra = "520 M",
            infoKuotaEkstra = "0% digunakan (sisa 13 M token)",
            persenKuotaEkstra = 0,
        )
        assertEquals("13 Jt", hasil?.totalTeks)
        assertEquals("13 Jt", hasil?.sisaTeks)
        assertEquals(0, hasil?.persenTerpakai)
    }

    @Test
    fun ringkasanTokenEkstra_mendukungSatuanMiliarB() {
        val hasil = PemformatKuotaToken.ringkasanTokenEkstra(
            totalTokenEkstra = "13000 M",
            sisaTokenEkstra = "12.5 B",
            infoKuotaEkstra = "",
            persenKuotaEkstra = 4,
        )
        assertEquals("13 B", hasil?.totalTeks)
        assertEquals("12.5 B", hasil?.sisaTeks)
    }

    @Test
    fun ringkasanTokenEkstra_menguraiTeksIndonesiaDanMenghitungTotalSaatNolPersen() {
        val hasil = PemformatKuotaToken.ringkasanTokenEkstra(
            totalTokenEkstra = "",
            sisaTokenEkstra = "",
            infoKuotaEkstra = "0% digunakan (sisa 1 M token)",
            persenKuotaEkstra = 0,
        )
        assertEquals("1 Jt", hasil?.totalTeks)
        assertEquals("1 Jt", hasil?.sisaTeks)
        assertEquals(0, hasil?.persenTerpakai)
    }

    @Test
    fun ringkasanTokenEkstra_menghitungTotalDariSisaDanPersenTerpakai() {
        val hasil = PemformatKuotaToken.ringkasanTokenEkstra(
            totalTokenEkstra = "",
            sisaTokenEkstra = "",
            infoKuotaEkstra = "25% used (750 K tokens left)",
            persenKuotaEkstra = 25,
        )
        assertEquals("1 Jt", hasil?.totalTeks)
        assertEquals("750 Rb", hasil?.sisaTeks)
    }

    @Test
    fun formatTeksIndonesia_mengubahSatuanInggrisTanpaMengubahKonteks() {
        assertEquals(
            "0% digunakan (sisa 13 Jt token)",
            PemformatKuotaToken.formatTeksIndonesia("0% digunakan (sisa 13 M token)"),
        )
        assertEquals(
            "25% used (750 Rb tokens left)",
            PemformatKuotaToken.formatTeksIndonesia("25% used (750 K tokens left)"),
        )
    }

    @Test
    fun ringkasanTokenEkstra_mengembalikanNullSaatSemuaKosong() {
        assertNull(
            PemformatKuotaToken.ringkasanTokenEkstra("", "", "", null),
        )
    }
}
