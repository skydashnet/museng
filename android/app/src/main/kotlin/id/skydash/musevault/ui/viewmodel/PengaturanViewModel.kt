package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.data.sesi.PengekstrakCookieWebView
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import id.skydash.musevault.domain.model.StatusSesiAktif
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PengaturanUiState(
    val pengaturan: PengaturanAplikasi = PengaturanAplikasi(),
    val jumlahSesiAktif: Int = 0,
    val daftarSesiAktif: List<StatusSesiAktif> = emptyList(),
)

class PengaturanViewModel(
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val _efek = MutableSharedFlow<String>()
    val efek: SharedFlow<String> = _efek.asSharedFlow()

    val uiState: StateFlow<PengaturanUiState> = combine(
        wadah.kelolaPengaturan.amati(),
        wadah.kelolaSesi.amatiSesiAktif(),
    ) { pengaturan, petaSesi ->
        PengaturanUiState(
            pengaturan = pengaturan,
            jumlahSesiAktif = petaSesi.size,
            daftarSesiAktif = petaSesi.values.sortedBy { it.indeksSlot },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PengaturanUiState(),
    )

    fun ubahTema(modeTema: ModeTema) {
        viewModelScope.launch {
            wadah.kelolaPengaturan.ubahTema(modeTema)
        }
    }

    fun ubahNamaPemberiMisi(nama: String) {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaPengaturan.ubahNamaPemberiMisi(nama)) {
                is Hasil.Sukses -> {
                    val bersih = nama.trim().replace(Regex("\\s+"), " ").take(32)
                    _efek.emit("Nama Boss kantor disimpan: $bersih")
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun aturPin(pin: String) {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaPengaturan.aturPin(pin)) {
                is Hasil.Sukses -> _efek.emit("PIN privasi berhasil diaktifkan.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun nonaktifkanPin() {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaPengaturan.nonaktifkanPin()) {
                is Hasil.Sukses -> _efek.emit("PIN privasi dinonaktifkan.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun tidurkanSemuaSesi() {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaSesi.tidurkanSemua()) {
                is Hasil.Sukses -> _efek.emit("${hasil.data} proses sesi dihentikan untuk membebaskan RAM.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    suspend fun buatDataCadangan(kataSandi: String): Hasil<ByteArray> =
        withContext(Dispatchers.IO) { wadah.kelolaCadangan.ekspor(kataSandi) }

    suspend fun buatBundelCookieJson(): Hasil<Pair<String, Int>> = withContext(Dispatchers.IO) {
        when (val ambil = wadah.gudangAkunLokal.ambilSemuaAkun()) {
            is Hasil.Sukses -> {
                val (jsonStr, totalCookie) = PengekstrakCookieWebView.buatBundelJsonSemuaAkun(
                    wadah.konteksAplikasi,
                    ambil.data,
                )
                Hasil.Sukses(jsonStr to totalCookie)
            }
            is Hasil.Gagal -> Hasil.Gagal(ambil.kesalahan)
        }
    }

    fun pulihkanCadangan(data: ByteArray, kataSandi: String, gabung: Boolean) {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaCadangan.impor(data, kataSandi, gabung)) {
                is Hasil.Sukses -> _efek.emit("${hasil.data} akun berhasil dipulihkan ke brankas.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PengaturanViewModel(wadah) as T
    }
}
