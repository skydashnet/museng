package id.skydash.musevault.domain.model

data class InfoPembaruan(
    val versiTerbaru: String,
    val namaRilis: String,
    val catatanRilis: String,
    val urlUnduhanApk: String,
    val namaFileApk: String,
    val ukuranByte: Long,
    val adaPembaruan: Boolean,
)

sealed interface StatusUnduhanApk {
    data object Siap : StatusUnduhanApk
    data class Mengunduh(
        val persen: Int,
        val byteDiterima: Long,
        val totalByte: Long,
    ) : StatusUnduhanApk
    data class Selesai(val pathBerkasApk: String) : StatusUnduhanApk
    data class Gagal(val pesan: String) : StatusUnduhanApk
}
