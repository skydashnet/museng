package id.skydash.musevault.core

sealed interface KesalahanAplikasi {
    val pesan: String

    data class Validasi(override val pesan: String) : KesalahanAplikasi
    data class Penyimpanan(override val pesan: String) : KesalahanAplikasi
    data class Jaringan(override val pesan: String) : KesalahanAplikasi
    data class Keamanan(override val pesan: String) : KesalahanAplikasi
    data class TidakDitemukan(override val pesan: String) : KesalahanAplikasi
}

sealed interface Hasil<out T> {
    data class Sukses<T>(val data: T) : Hasil<T>
    data class Gagal(val kesalahan: KesalahanAplikasi) : Hasil<Nothing>
}

inline fun <T, R> Hasil<T>.petakan(transformasi: (T) -> R): Hasil<R> = when (this) {
    is Hasil.Sukses -> Hasil.Sukses(transformasi(data))
    is Hasil.Gagal -> this
}
