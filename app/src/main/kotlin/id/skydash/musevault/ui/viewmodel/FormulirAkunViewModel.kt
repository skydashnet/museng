package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.WarnaPenandaAkun
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModePeramban
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FormulirAkunUiState(
    val idAkun: String? = null,
    val sedangMemuat: Boolean = false,
    val sedangMenyimpan: Boolean = false,
    val sedangMengujiProxy: Boolean = false,
    val alias: String = "",
    val email: String = "",
    val warnaPenanda: WarnaPenandaAkun = WarnaPenandaAkun.BIRU_CERULEAN,
    val catatan: String = "",
    val urlAwal: String = KonstantaMuse.URL_BAWAAN_MUSE,
    val modePeramban: ModePeramban = ModePeramban.MOBILE,
    val jenisProxy: JenisProxy = JenisProxy.TANPA_PROXY,
    val hostProxy: String = "",
    val portProxy: String = "",
    val penggunaProxy: String = "",
    val sandiProxy: String = "",
    val hasilUjiProxy: String? = null,
    val ujiProxySukses: Boolean? = null,
    val pesanKesalahan: String? = null,
)

class FormulirAkunViewModel(
    private val idAkun: String?,
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FormulirAkunUiState(idAkun = idAkun, sedangMemuat = idAkun != null))
    val uiState: StateFlow<FormulirAkunUiState> = _uiState.asStateFlow()

    private val _selesaiSimpan = MutableSharedFlow<Unit>()
    val selesaiSimpan: SharedFlow<Unit> = _selesaiSimpan.asSharedFlow()

    init {
        if (idAkun != null) {
            muatAkun(idAkun)
        }
    }

    private fun muatAkun(id: String) {
        viewModelScope.launch {
            when (val hasil = wadah.gudangAkunLokal.ambilAkun(id)) {
                is Hasil.Sukses -> {
                    val a = hasil.data
                    _uiState.update {
                        it.copy(
                            sedangMemuat = false,
                            alias = a.alias,
                            email = a.email,
                            warnaPenanda = a.warnaPenanda,
                            catatan = a.catatan,
                            urlAwal = a.urlAwal,
                            modePeramban = a.modePeramban,
                            jenisProxy = a.proxy.jenis,
                            hostProxy = a.proxy.host,
                            portProxy = if (a.proxy.port > 0) a.proxy.port.toString() else "",
                            penggunaProxy = a.proxy.namaPengguna,
                            sandiProxy = a.proxy.kataSandi,
                        )
                    }
                }
                is Hasil.Gagal -> {
                    _uiState.update {
                        it.copy(sedangMemuat = false, pesanKesalahan = hasil.kesalahan.pesan)
                    }
                }
            }
        }
    }

    fun ubahAlias(v: String) = _uiState.update { it.copy(alias = v, pesanKesalahan = null) }
    fun ubahEmail(v: String) = _uiState.update { it.copy(email = v, pesanKesalahan = null) }
    fun pilihWarna(w: WarnaPenandaAkun) = _uiState.update { it.copy(warnaPenanda = w) }
    fun ubahCatatan(v: String) = _uiState.update { it.copy(catatan = v) }
    fun ubahUrlAwal(v: String) = _uiState.update { it.copy(urlAwal = v) }
    fun pilihModePeramban(m: ModePeramban) = _uiState.update { it.copy(modePeramban = m) }
    fun pilihJenisProxy(j: JenisProxy) = _uiState.update {
        it.copy(jenisProxy = j, hasilUjiProxy = null, ujiProxySukses = null, pesanKesalahan = null)
    }

    fun ubahHostProxy(v: String) = _uiState.update { it.copy(hostProxy = v, hasilUjiProxy = null) }
    fun ubahPortProxy(v: String) = _uiState.update {
        it.copy(portProxy = v.filter { ch -> ch.isDigit() }.take(5), hasilUjiProxy = null)
    }

    fun ubahPenggunaProxy(v: String) = _uiState.update { it.copy(penggunaProxy = v, hasilUjiProxy = null) }
    fun ubahSandiProxy(v: String) = _uiState.update { it.copy(sandiProxy = v, hasilUjiProxy = null) }

    fun ujiKoneksiProxy() {
        val state = _uiState.value
        val portAngka = state.portProxy.toIntOrNull() ?: 0
        val proxy = KonfigurasiProxy(
            jenis = state.jenisProxy,
            host = state.hostProxy,
            port = portAngka,
            namaPengguna = state.penggunaProxy,
            kataSandi = state.sandiProxy,
        )
        viewModelScope.launch {
            _uiState.update { it.copy(sedangMengujiProxy = true, hasilUjiProxy = null, ujiProxySukses = null) }
            when (val hasil = wadah.ujiProxy(proxy)) {
                is Hasil.Sukses -> _uiState.update {
                    it.copy(
                        sedangMengujiProxy = false,
                        hasilUjiProxy = hasil.data.pesan,
                        ujiProxySukses = hasil.data.berhasil,
                    )
                }
                is Hasil.Gagal -> _uiState.update {
                    it.copy(
                        sedangMengujiProxy = false,
                        hasilUjiProxy = hasil.kesalahan.pesan,
                        ujiProxySukses = false,
                    )
                }
            }
        }
    }

    fun simpan() {
        val state = _uiState.value
        val portAngka = state.portProxy.toIntOrNull() ?: 0
        val akun = AkunMuse(
            id = state.idAkun.orEmpty(),
            alias = state.alias,
            email = state.email,
            warnaPenanda = state.warnaPenanda,
            catatan = state.catatan,
            urlAwal = state.urlAwal,
            modePeramban = state.modePeramban,
            proxy = KonfigurasiProxy(
                jenis = state.jenisProxy,
                host = state.hostProxy,
                port = portAngka,
                namaPengguna = state.penggunaProxy,
                kataSandi = state.sandiProxy,
            ),
        )
        viewModelScope.launch {
            _uiState.update { it.copy(sedangMenyimpan = true, pesanKesalahan = null) }
            when (val hasil = wadah.simpanAkun(akun)) {
                is Hasil.Sukses -> {
                    _uiState.update { it.copy(sedangMenyimpan = false) }
                    _selesaiSimpan.emit(Unit)
                }
                is Hasil.Gagal -> {
                    _uiState.update { it.copy(sedangMenyimpan = false, pesanKesalahan = hasil.kesalahan.pesan) }
                }
            }
        }
    }

    class Factory(
        private val idAkun: String?,
        private val wadah: WadahAplikasi,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FormulirAkunViewModel(idAkun, wadah) as T
    }
}
