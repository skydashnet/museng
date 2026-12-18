package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SimulasiKantorTest {

    private val peserta = listOf(
        PesertaKantorInfo("a1", "Naruto", PeranKantor.MANDOR),
        PesertaKantorInfo("a2", "Kakashi", PeranKantor.RISET),
        PesertaKantorInfo("a3", "Sasuke", PeranKantor.REVIEWER),
    )

    @Test
    fun misiRapatBerjalan_mengarahkanPesertaKeRuangMeetingDanSorotPembicara() {
        var state = MesinSimulasiKantor.buatStateAwal(peserta, zonaPaksa = ZonaKantor.PANTRY)
        repeat(45) {
            state = MesinSimulasiKantor.langkahkanSimulasi(
                daftar = state,
                dtDetik = 0.1f,
                misiBerjalan = true,
                modeMisi = ModeKantor.DISKUSI_BERGILIR,
                langkahSekarang = "Ronde 1/2: Kakashi berpendapat...",
                pesertaMisiIds = setOf("a1", "a2"),
                idMandor = "a1",
                random = Random(42),
            )
        }

        val naruto = state.first { it.idAkun == "a1" }
        val kakashi = state.first { it.idAkun == "a2" }
        assertEquals(ZonaKantor.MEETING, naruto.zonaTujuan)
        assertEquals(ZonaKantor.MEETING, kakashi.zonaTujuan)
        assertTrue(kakashi.sorotAktif)
        assertEquals(AktivitasKarakter.BERBICARA, kakashi.aktivitasSekarang)
        assertFalse(naruto.sorotAktif)
    }

    @Test
    fun misiDelegasiPekerja_mengarahkanWorkerKeMejaKerjaPc() {
        var state = MesinSimulasiKantor.buatStateAwal(peserta, zonaPaksa = ZonaKantor.ISTIRAHAT)
        repeat(50) {
            state = MesinSimulasiKantor.langkahkanSimulasi(
                daftar = state,
                dtDetik = 0.1f,
                misiBerjalan = true,
                modeMisi = ModeKantor.DELEGASI_PARALEL,
                langkahSekarang = "Worker Kakashi (Riset & Ide) mengerjakan tugas...",
                pesertaMisiIds = setOf("a1", "a2", "a3"),
                idMandor = "a1",
                random = Random(7),
            )
        }

        val kakashi = state.first { it.idAkun == "a2" }
        val mandor = state.first { it.idAkun == "a1" }
        assertEquals(ZonaKantor.MEJA_KERJA, kakashi.zonaTujuan)
        assertEquals(AktivitasKarakter.MENGETIK_PC, kakashi.aktivitasSekarang)
        assertTrue(kakashi.sorotAktif)
        assertEquals(ZonaKantor.MEETING, mandor.zonaTujuan)
    }

    @Test
    fun modeBebas_karakterOtomatisIstirahatKetikaTidakAdaMisiDanKucingBisaJalan() {
        var state = MesinSimulasiKantor.buatStateAwal(peserta, zonaPaksa = ZonaKantor.MEJA_KERJA)
        repeat(45) {
            state = MesinSimulasiKantor.langkahkanSimulasi(
                daftar = state,
                dtDetik = 0.1f,
                misiBerjalan = false,
                modeMisi = null,
                langkahSekarang = "",
                pesertaMisiIds = emptySet(),
                idMandor = null,
                random = Random(99),
            )
        }

        assertTrue(state.all { it.zonaTujuan == ZonaKantor.ISTIRAHAT })

        var kucing = MesinSimulasiKantor.buatKucingAwal().copy(sisaDiamDetik = 0.02f)
        kucing = MesinSimulasiKantor.langkahkanKucing(kucing, dtDetik = 0.1f, random = Random(12))
        assertTrue(kucing.sedangBerjalan || kucing.tidur)
    }
}
