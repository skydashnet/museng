package id.skydash.musevault.domain.model

import id.skydash.musevault.core.KategoriSkill
import id.skydash.musevault.core.ModeKantor
import id.skydash.musevault.core.PeranKantor

enum class StatusMisiKantor(val label: String) {
    SIAP("Siap"),
    BERJALAN("Berjalan"),
    SELESAI("Selesai"),
    DIBATALKAN("Dihentikan"),
    GAGAL("Gagal"),
}

enum class TipePesanKantor(val label: String) {
    BRIEF_BOSS("Brief Boss"),
    RENCANA_MANDOR("Rencana Mandor"),
    DISKUSI("Diskusi"),
    TUGAS_WORKER("Tugas"),
    HASIL_WORKER("Laporan Worker"),
    HASIL_FINAL("Keputusan Final"),
    SISTEM("Info Kantor"),
}

data class SkillKantor(
    val id: String,
    val nama: String,
    val kategori: KategoriSkill = KategoriSkill.UMUM,
    val ringkasan: String = "",
    val instruksi: String,
    val aktif: Boolean = true,
    val bawaan: Boolean = false,
    val targetPeran: PeranKantor? = null,
    val diperbaruiPadaMillis: Long = 0L,
)

data class PesanKantor(
    val id: String,
    val idMisi: String,
    val pengirimId: String,
    val pengirimAlias: String,
    val peran: PeranKantor,
    val isi: String,
    val ronde: Int = 1,
    val tipe: TipePesanKantor = TipePesanKantor.DISKUSI,
    val waktuMillis: Long = 0L,
    val gagal: Boolean = false,
    val daftarMediaUrl: List<String> = emptyList(),
)

data class MisiKantor(
    val id: String,
    val judul: String,
    val brief: String,
    val mode: ModeKantor = ModeKantor.DISKUSI_BERGILIR,
    val jumlahRonde: Int = 2,
    val maksKonkuren: Int = 2,
    val idMandor: String,
    val daftarIdPeserta: List<String>,
    val daftarIdSkill: List<String> = emptyList(),
    val daftarNamaSkill: List<String> = emptyList(),
    val status: StatusMisiKantor = StatusMisiKantor.SIAP,
    val langkahSekarang: String = "",
    val dibuatPadaMillis: Long = 0L,
    val selesaiPadaMillis: Long = 0L,
    val ringkasanAkhir: String = "",
    val daftarPesan: List<PesanKantor> = emptyList(),
)
