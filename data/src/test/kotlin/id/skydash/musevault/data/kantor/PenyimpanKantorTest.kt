package id.skydash.musevault.data.kantor

import id.skydash.musevault.core.ModeKantor
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.domain.model.MisiKantor
import id.skydash.musevault.domain.model.PesanKantor
import id.skydash.musevault.domain.model.StatusMisiKantor
import id.skydash.musevault.domain.model.TipePesanKantor
import org.junit.Assert.assertEquals
import org.junit.Test

class PenyimpanKantorTest {

    @Test
    fun kodekanDanUraikanDaftar_menjagaSeluruhFieldDanPesan() {
        val misi = MisiKantor(
            id = "misi-1",
            judul = "Rapat Konten Harian",
            brief = "Susun strategi upload 4 video pendek",
            mode = ModeKantor.DELEGASI_PARALEL,
            jumlahRonde = 2,
            maksKonkuren = 2,
            idMandor = "akun-1",
            daftarIdPeserta = listOf("akun-1", "akun-2"),
            status = StatusMisiKantor.SELESAI,
            langkahSekarang = "Selesai",
            dibuatPadaMillis = 1000L,
            selesaiPadaMillis = 5000L,
            ringkasanAkhir = "Keputusan akhir siap dijalankan.",
            daftarPesan = listOf(
                PesanKantor(
                    id = "p-1",
                    idMisi = "misi-1",
                    pengirimId = "akun-1",
                    pengirimAlias = "Naruto",
                    peran = PeranKantor.MANDOR,
                    isi = "Tugas dibagi ke semua tim.",
                    ronde = 1,
                    tipe = TipePesanKantor.RENCANA_MANDOR,
                    waktuMillis = 2000L,
                ),
            ),
        )

        val json = PenyimpanKantor.kodekanDaftar(listOf(misi))
        val hasil = PenyimpanKantor.uraikanDaftar(json)

        assertEquals(1, hasil.size)
        assertEquals(misi, hasil.first())
    }
}
