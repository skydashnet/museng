package id.skydash.musevault.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PenguraiKantorTest {

    private val daftarPekerja = listOf(
        PesertaKantorInfo("acc-1", "Skydash AI Agent", PeranKantor.RISET, "Riset tren viral"),
        PesertaKantorInfo("acc-2", "Kakashi", PeranKantor.EKSEKUTOR, "Editing skrip video"),
        PesertaKantorInfo("acc-3", "Sasuke", PeranKantor.REVIEWER),
    )

    @Test
    fun uraiTugasDelegasi_mengekstrakBlokTugasEksplisit() {
        val outputMandor = """
            Berikut pembagian kerja tim:
            [TUGAS:@Skydash AI Agent] Cari 3 hook pembuka terbaik untuk topik AI. [/TUGAS]
            [TUGAS: Kakashi] Tulis naskah berdurasi 45 detik beserta arahan visual. [/TUGAS]
            [TUGAS:@Sasuke] Cek akurasi klaim dan durasi baca naskah. [/TUGAS]
        """.trimIndent()

        val hasil = PenguraiKantor.uraiTugasDelegasi(outputMandor, daftarPekerja, "Buat konten singkat")
        assertEquals(3, hasil.size)
        assertEquals("Cari 3 hook pembuka terbaik untuk topik AI.", hasil[0].instruksi)
        assertEquals("Tulis naskah berdurasi 45 detik beserta arahan visual.", hasil[1].instruksi)
        assertEquals("Cek akurasi klaim dan durasi baca naskah.", hasil[2].instruksi)
    }

    @Test
    fun uraiTugasDelegasi_fallbackMentionDanCadanganJikaTidakLengkap() {
        val outputMandor = """
            - **@Skydash AI Agent**: Kumpulkan 5 referensi studi kasus terbaru.
            - @Kakashi: Siapkan draft final.
        """.trimIndent()

        val hasil = PenguraiKantor.uraiTugasDelegasi(outputMandor, daftarPekerja, "Brief cadangan")
        assertEquals("Kumpulkan 5 referensi studi kasus terbaru.", hasil[0].instruksi)
        assertEquals("Siapkan draft final.", hasil[1].instruksi)
        assertTrue(hasil[2].instruksi.contains("Reviewer"))
        assertTrue(hasil[2].instruksi.contains("Brief cadangan"))
    }

    @Test
    fun bangunPromptDiskusiDanPerencanaan_memuatIdentitasDanDaftarAnggota() {
        val promptMandor = PenguraiKantor.bangunPromptPerencanaanMandor("Strategi upload harian", daftarPekerja)
        assertTrue(promptMandor.contains("@Skydash AI Agent"))
        assertTrue(promptMandor.contains("[TUGAS:@Kakashi]"))

        val promptDiskusi = PenguraiKantor.bangunPromptDiskusiPeserta(
            briefUtama = "Strategi upload harian",
            transkripSebelumnya = listOf(
                TranskripRingkas("Naruto", "Mandor / Orchestrator", 1, "Fokus konsistensi jam tayang."),
            ),
            pesertaSekarang = daftarPekerja[0],
            ronde = 1,
            totalRonde = 2,
        )
        assertTrue(promptDiskusi.contains("RONDE 1/2"))
        assertTrue(promptDiskusi.contains("Naruto"))
        assertTrue(promptDiskusi.contains("Riset tren viral"))
    }

    @Test
    fun pilihDanSisipkanSkillWajib_memfilterSesuaiPeranDenganFallbackSemua() {
        val skills = listOf(
            SkillKantorRingkas(
                id = "s-umum",
                nama = "Bukti Nyata",
                kategori = KategoriSkill.EKSEKUSI,
                aturanWajib = "Jangan mengarang angka tanpa verifikasi.",
                targetPeran = null,
            ),
            SkillKantorRingkas(
                id = "s-audit",
                nama = "Audit Keamanan",
                kategori = KategoriSkill.AUDIT,
                aturanWajib = "Cari celah bocor data dan ambiguitas.",
                targetPeran = PeranKantor.REVIEWER,
            ),
        )
        val promptEksekutor = PenguraiKantor.bangunPromptPekerja(
            briefUtama = "Rilis klip harian",
            instruksiKhusus = "Siapkan draf hook",
            pekerja = daftarPekerja[1],
            rekanTim = daftarPekerja,
            daftarSkill = skills,
        )
        assertTrue(promptEksekutor.contains("[ATURAN WAJIB SKILL]"))
        assertTrue(promptEksekutor.contains("Bukti Nyata"))
        assertTrue(!promptEksekutor.contains("Audit Keamanan"))

        val promptReviewer = PenguraiKantor.bangunPromptDiskusiPeserta(
            briefUtama = "Rilis klip harian",
            transkripSebelumnya = emptyList(),
            pesertaSekarang = daftarPekerja[2],
            ronde = 1,
            totalRonde = 1,
            daftarSkill = skills,
        )
        assertTrue(promptReviewer.contains("Audit Keamanan"))
        assertTrue(promptReviewer.contains("Bukti Nyata"))

        val promptKoordinasi = PenguraiKantor.bangunPromptObrolanAntarPeran(
            briefUtama = "Buat pipeline rilis harian",
            laporanDanObrolan = listOf(
                TranskripRingkas("Kakashi", "Eksekutor / Kreator", 1, "Draft naskah siap."),
            ),
            pembicara = daftarPekerja[2],
            rekanTim = daftarPekerja,
            daftarSkill = skills,
        )
        assertTrue(promptKoordinasi.contains("KOORDINASI LINTAS-PERAN OTOMATIS"))
        assertTrue(promptKoordinasi.contains("@Kakashi"))
        assertTrue(promptKoordinasi.contains("Audit Keamanan"))
    }

    @Test
    fun bangunPromptLanjutanBoss_memuatPesanTerbaruDanTranskripSebelumnya() {
        val promptLanjutan = PenguraiKantor.bangunPromptLanjutanBoss(
            briefAwal = "Riset topik skydashnet",
            pesanLanjutanBoss = "Coba cek juga akun GitHub SKYACS miliknya",
            transkripSebelumnya = listOf(
                TranskripRingkas("Kakashi", "Eksekutor", 1, "Menemukan repo skydashnet."),
            ),
            pesertaSekarang = daftarPekerja[1],
            namaBoss = "Boss Skydash",
            ronde = 2,
            adalahMandor = false,
            rekanTim = daftarPekerja,
        )
        assertTrue(promptLanjutan.contains("LANJUTAN CHAT RAPAT RONDE 2"))
        assertTrue(promptLanjutan.contains("Boss Skydash"))
        assertTrue(promptLanjutan.contains("SKYACS"))
        assertTrue(promptLanjutan.contains("Menemukan repo skydashnet."))
    }
}
