package id.skydash.musevault.data.kantor

import id.skydash.musevault.core.KategoriSkill
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.domain.model.SkillKantor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PenyimpanSkillKantorTest {

    @Test
    fun kodekanDanUraikanDaftarSkill_menjagaSeluruhFieldDanTargetPeran() {
        val asli = PenyimpanSkillKantor.daftarSkillBawaan() + SkillKantor(
            id = "custom-1",
            nama = "Skrip Otomasi VM",
            kategori = KategoriSkill.EKSEKUSI,
            ringkasan = "Validasi exit code perintah shell sebelum lanjut.",
            instruksi = "Setiap menjalankan perintah di VM, periksa exit code dan verifikasi berkas outputnya.",
            aktif = true,
            bawaan = false,
            targetPeran = PeranKantor.EKSEKUTOR,
            diperbaruiPadaMillis = 123456L,
        )

        val jsonTeks = PenyimpanSkillKantor.kodekanDaftar(asli)
        val terurai = PenyimpanSkillKantor.uraikanDaftar(jsonTeks)

        assertEquals(asli.size, terurai.size)
        val custom = terurai.last()
        assertEquals("Skrip Otomasi VM", custom.nama)
        assertEquals(KategoriSkill.EKSEKUSI, custom.kategori)
        assertEquals(PeranKantor.EKSEKUTOR, custom.targetPeran)
        assertTrue(custom.aktif)

        val bawaanUmum = terurai.first()
        assertNull(bawaanUmum.targetPeran)
        assertTrue(bawaanUmum.bawaan)
    }
}
