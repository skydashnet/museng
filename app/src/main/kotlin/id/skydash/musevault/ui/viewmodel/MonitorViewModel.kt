package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.AktivitasHarian
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.domain.model.TelemetriSistem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MonitorUiState(
    val daftarAkun: List<AkunMuse> = emptyList(),
    val sesiAktif: Map<String, StatusSesiAktif> = emptyMap(),
    val petaResource: Map<String, InfoResourceMuse> = emptyMap(),
    val telemetri: TelemetriSistem = TelemetriSistem(),
    val riwayat7Hari: List<AktivitasHarian> = emptyList(),
    val sedangMengukur: Boolean = true,
)

class MonitorViewModel(
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val telemetri = MutableStateFlow(TelemetriSistem())
    private val sedangMengukur = MutableStateFlow(true)
    private val _efek = MutableSharedFlow<String>()
    val efek: SharedFlow<String> = _efek.asSharedFlow()

    val uiState: StateFlow<MonitorUiState> = combine(
        wadah.amatiDaftarAkun(),
        wadah.kelolaSesi.amatiSesiAktif(),
        wadah.penyimpanResourceMuse.amatiSemuaResource(),
        wadah.pengelolaTelemetri.amatiRiwayat7Hari(),
        combine(telemetri, sedangMengukur) { dataTelemetri, mengukur -> dataTelemetri to mengukur },
    ) { daftarAkun, sesiAktif, petaResource, riwayat, (dataTelemetri, mengukur) ->
        MonitorUiState(
            daftarAkun = daftarAkun,
            sesiAktif = sesiAktif,
            petaResource = petaResource,
            telemetri = dataTelemetri,
            riwayat7Hari = riwayat,
            sedangMengukur = mengukur,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonitorUiState(),
    )

    init {
        segarkanSemua()
    }

    fun segarkanSemua() {
        viewModelScope.launch {
            sedangMengukur.value = true
            wadah.gudangAkunLokal.ambilSemuaAkun()
            wadah.kelolaSesi.segarkanStatus()
            wadah.penyimpanResourceMuse.segarkanDariDisk()
            telemetri.value = wadah.pengelolaTelemetri.ukurTelemetriDanPing()
            sedangMengukur.value = false
        }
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
                is Hasil.Sukses -> {
                    segarkanSemua()
                    _efek.emit("Sesi $alias ditutup dari RAM.")
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun tidurkanSemua() {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaSesi.tidurkanSemua()) {
                is Hasil.Sukses -> {
                    segarkanSemua()
                    _efek.emit("${hasil.data} tab sesi dibebaskan dari RAM.")
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun resetCookieAkun(idAkun: String, alias: String) {
        viewModelScope.launch {
            when (val hasil = wadah.kelolaSesi.resetCookie(idAkun)) {
                is Hasil.Sukses -> {
                    segarkanSemua()
                    _efek.emit("Cookie dan data WebView untuk $alias telah direset.")
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MonitorViewModel(wadah) as T
    }
}
