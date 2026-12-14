package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.BuildConfig
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.InfoPembaruan
import id.skydash.musevault.domain.model.StatusUnduhanApk
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PembaruanUiState(
    val sedangMemeriksa: Boolean = false,
    val infoPembaruan: InfoPembaruan? = null,
    val statusUnduhan: StatusUnduhanApk = StatusUnduhanApk.Siap,
    val pesanStatus: String? = null,
    val tampilkanDialogPembaruan: Boolean = false,
)

class PembaruanViewModel(
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PembaruanUiState())
    val uiState: StateFlow<PembaruanUiState> = _uiState.asStateFlow()

    private var sudahPeriksaOtomatis = false
    private var pekerjaanUnduh: Job? = null

    fun periksaOtomatisSekali() {
        if (sudahPeriksaOtomatis) return
        sudahPeriksaOtomatis = true
        periksaPembaruan(otomatis = true)
    }

    fun periksaPembaruan(otomatis: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(sedangMemeriksa = true, pesanStatus = null) }
            when (val hasil = wadah.cekPembaruan.periksa(BuildConfig.VERSION_NAME)) {
                is Hasil.Sukses -> {
                    val info = hasil.data
                    _uiState.update {
                        it.copy(
                            sedangMemeriksa = false,
                            infoPembaruan = info,
                            tampilkanDialogPembaruan = info.adaPembaruan || !otomatis,
                            pesanStatus = if (info.adaPembaruan) {
                                "Versi baru v${info.versiTerbaru} tersedia."
                            } else if (!otomatis) {
                                "Aplikasi sudah memakai versi terbaru (v${BuildConfig.VERSION_NAME})."
                            } else {
                                null
                            },
                        )
                    }
                }
                is Hasil.Gagal -> {
                    _uiState.update {
                        it.copy(
                            sedangMemeriksa = false,
                            pesanStatus = if (!otomatis) hasil.kesalahan.pesan else null,
                        )
                    }
                }
            }
        }
    }

    fun mulaiUnduhDanPasang(saatSiapPasang: (String) -> Unit) {
        val info = _uiState.value.infoPembaruan ?: return
        if (info.urlUnduhanApk.isBlank()) return
        pekerjaanUnduh?.cancel()
        pekerjaanUnduh = viewModelScope.launch {
            wadah.cekPembaruan.unduh(info.urlUnduhanApk, info.namaFileApk).collect { status ->
                _uiState.update { it.copy(statusUnduhan = status) }
                if (status is StatusUnduhanApk.Selesai) {
                    saatSiapPasang(status.pathBerkasApk)
                }
            }
        }
    }

    fun tutupDialog() {
        _uiState.update { it.copy(tampilkanDialogPembaruan = false) }
    }

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PembaruanViewModel(wadah) as T
    }
}
