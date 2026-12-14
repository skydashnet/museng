package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.StatusSesiAktif
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FilterBeranda(val label: String) {
    SEMUA("Semua"),
    AKTIF("Sesi Hangat"),
    BERPROXY("Pakai Proxy"),
}

data class BerandaUiState(
    val sedangMemuat: Boolean = true,
    val semuaAkun: List<AkunMuse> = emptyList(),
    val akunTersaring: List<AkunMuse> = emptyList(),
    val sesiAktif: Map<String, StatusSesiAktif> = emptyMap(),
    val kueriCari: String = "",
    val filterAktif: FilterBeranda = FilterBeranda.SEMUA,
    val pesanKesalahan: String? = null,
)

class BerandaViewModel(
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val kueriCari = MutableStateFlow("")
    private val filterAktif = MutableStateFlow(FilterBeranda.SEMUA)
    private val kesalahanMuat = MutableStateFlow<String?>(null)
    private val sudahMuatAwal = MutableStateFlow(false)

    private val _efek = MutableSharedFlow<String>()
    val efek: SharedFlow<String> = _efek.asSharedFlow()

    val uiState: StateFlow<BerandaUiState> = combine(
        wadah.amatiDaftarAkun(),
        wadah.kelolaSesi.amatiSesiAktif(),
        kueriCari,
        filterAktif,
        combine(kesalahanMuat, sudahMuatAwal) { err, loaded -> err to loaded },
    ) { daftarAkun, petaSesi, kueri, filter, (err, loaded) ->
        val tersaring = daftarAkun.filter { akun ->
            val cocokKueri = kueri.isBlank() ||
                akun.alias.contains(kueri, ignoreCase = true) ||
                akun.email.contains(kueri, ignoreCase = true) ||
                akun.catatan.contains(kueri, ignoreCase = true)
            val cocokFilter = when (filter) {
                FilterBeranda.SEMUA -> true
                FilterBeranda.AKTIF -> petaSesi.containsKey(akun.id)
                FilterBeranda.BERPROXY -> akun.proxy.aktif
            }
            cocokKueri && cocokFilter
        }
        BerandaUiState(
            sedangMemuat = !loaded,
            semuaAkun = daftarAkun,
            akunTersaring = tersaring,
            sesiAktif = petaSesi,
            kueriCari = kueri,
            filterAktif = filter,
            pesanKesalahan = err,
        )
    }.catch { error ->
        emit(
            BerandaUiState(
                sedangMemuat = false,
                pesanKesalahan = error.message ?: "Gagal memuat daftar akun.",
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BerandaUiState(sedangMemuat = true),
    )

    init {
        muatUlang()
    }

    fun muatUlang() {
        viewModelScope.launch {
            kesalahanMuat.value = null
            when (val hasil = wadah.gudangAkunLokal.ambilSemuaAkun()) {
                is Hasil.Sukses -> {
                    wadah.kelolaSesi.segarkanStatus()
                    sudahMuatAwal.value = true
                }
                is Hasil.Gagal -> {
                    kesalahanMuat.value = hasil.kesalahan.pesan
                    sudahMuatAwal.value = true
                }
            }
        }
    }

    fun segarkanStatusSesi() {
        viewModelScope.launch {
            wadah.kelolaSesi.segarkanStatus()
        }
    }

    fun ubahKueriCari(teks: String) {
        kueriCari.value = teks
    }

    fun pilihFilter(filter: FilterBeranda) {
        filterAktif.value = filter
    }

    fun bukaAkun(idAkun: String) {
        viewModelScope.launch {
            when (val hasil = wadah.peluncurSesi.bukaAkunDiSlotTerisolasi(idAkun)) {
                is Hasil.Sukses -> Unit
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun tidurkanAkun(idAkun: String, alias: String) {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaSesi.tidurkanSesi(idAkun)) {
                is Hasil.Sukses -> _efek.emit("Sesi $alias ditidurkan. Cookie tetap aman tersimpan.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun hapusAkun(idAkun: String, alias: String) {
        viewModelScope.launch {
            when (val hasil = wadah.hapusAkun(idAkun)) {
                is Hasil.Sukses -> _efek.emit("Akun $alias dihapus dari brankas.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = BerandaViewModel(wadah) as T
    }
}
