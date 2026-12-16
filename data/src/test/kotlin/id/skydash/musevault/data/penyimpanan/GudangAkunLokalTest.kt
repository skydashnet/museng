package id.skydash.musevault.data.penyimpanan

import id.skydash.musevault.domain.model.AkunMuse
import org.junit.Assert.assertEquals
import org.junit.Test

class GudangAkunLokalTest {

    private fun buatAkun(id: String) = AkunMuse(id = id, alias = "Akun $id")

    @Test
    fun urutkanDaftarAkun_mengubahUrutanLengkapDenganAkurat() {
        val awal = listOf(buatAkun("a"), buatAkun("b"), buatAkun("c"), buatAkun("d"))
        val hasil = GudangAkunLokal.urutkanDaftarAkun(awal, listOf("d", "a", "c", "b"))
        assertEquals(listOf("d", "a", "c", "b"), hasil.map { it.id })
    }

    @Test
    fun urutkanDaftarAkun_menjagaPosisiItemYangTidakIkutTersaring() {
        val awal = listOf(buatAkun("a"), buatAkun("b"), buatAkun("c"), buatAkun("d"))
        val hasil = GudangAkunLokal.urutkanDaftarAkun(awal, listOf("d", "b"))
        assertEquals(listOf("a", "d", "c", "b"), hasil.map { it.id })
    }

    @Test
    fun urutkanDaftarAkun_mengabaikanIdTidakDikenalDanDuplikat() {
        val awal = listOf(buatAkun("a"), buatAkun("b"), buatAkun("c"))
        val hasil = GudangAkunLokal.urutkanDaftarAkun(awal, listOf("c", "tidak-ada", "c", "a", "b"))
        assertEquals(listOf("c", "a", "b"), hasil.map { it.id })
    }
}
