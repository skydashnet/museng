package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PenguraiCookieSesi
import id.skydash.musevault.core.PenguraiUrlProxy
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.core.WarnaPenandaAkun
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModeAutoApprove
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
    val modePeramban: ModePeramban = ModePeramban.DESKTOP,
    val modeAutoApprove: ModeAutoApprove = ModeAutoApprove.MATI,
    val peranKantor: PeranKantor = PeranKantor.UMUM,
    val keahlianKantor: String = "",
    val jenisProxy: JenisProxy = JenisProxy.TANPA_PROXY,
    val hostProxy: String = "",
    val portProxy: String = "",
    val penggunaProxy: String = "",
    val sandiProxy: String = "",
    val hasilUjiProxy: String? = null,
    val ujiProxySukses: Boolean? = null,
    val cookieSesiMentah: String = "",
    val ringkasanCookie: String? = null,
    val cookieValid: Boolean? = null,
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
                            modeAutoApprove = a.modeAutoApprove,
                            peranKantor = a.peranKantor,
                            keahlianKantor = a.keahlianKantor,
                            jenisProxy = a.proxy.jenis,
                            hostProxy = a.proxy.host,
                            portProxy = if (a.proxy.port > 0) a.proxy.port.toString() else "",
                            penggunaProxy = a.proxy.namaPengguna,
                            sandiProxy = a.proxy.kataSandi,
                            cookieSesiMentah = a.cookieSesiMentah,
                            ringkasanCookie = if (a.cookieSesiMentah.isNotBlank()) {
                                val hasilCookie = PenguraiCookieSesi.urai(a.cookieSesiMentah, a.urlAwal)
                                if (hasilCookie.isNotEmpty()) PenguraiCookieSesi.ringkasan(hasilCookie) else null
                            } else {
                                null
                            },
                            cookieValid = if (a.cookieSesiMentah.isNotBlank()) {
                                PenguraiCookieSesi.urai(a.cookieSesiMentah, a.urlAwal).isNotEmpty()
                            } else {
                                null
                            },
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
    fun pilihModeAutoApprove(m: ModeAutoApprove) = _uiState.update { it.copy(modeAutoApprove = m) }
    fun pilihPeranKantor(p: PeranKantor) = _uiState.update { it.copy(peranKantor = p) }
    fun ubahKeahlianKantor(v: String) = _uiState.update { it.copy(keahlianKantor = v) }
    fun pilihJenisProxy(j: JenisProxy) = _uiState.update {
        it.copy(jenisProxy = j, hasilUjiProxy = null, ujiProxySukses = null, pesanKesalahan = null)
    }

    fun ubahHostProxy(v: String) = _uiState.update { it.copy(hostProxy = v, hasilUjiProxy = null) }
    fun ubahPortProxy(v: String) = _uiState.update {
        it.copy(portProxy = v.filter { ch -> ch.isDigit() }.take(5), hasilUjiProxy = null)
    }

    fun ubahPenggunaProxy(v: String) = _uiState.update { it.copy(penggunaProxy = v, hasilUjiProxy = null) }
    fun ubahSandiProxy(v: String) = _uiState.update { it.copy(sandiProxy = v, hasilUjiProxy = null) }

    fun ubahCookieSesi(v: String) {
        val urlNormal = KonstantaMuse.normalisasiUrlAwal(_uiState.value.urlAwal)
        val bersih = v.trim()
        if (bersih.isEmpty()) {
            _uiState.update {
                it.copy(
                    cookieSesiMentah = "",
                    ringkasanCookie = null,
                    cookieValid = null,
                    pesanKesalahan = null,
                )
            }
            return
        }
        val daftar = PenguraiCookieSesi.urai(bersih, urlNormal)
        _uiState.update {
            it.copy(
                cookieSesiMentah = v,
                ringkasanCookie = if (daftar.isNotEmpty()) {
                    PenguraiCookieSesi.ringkasan(daftar)
                } else {
                    "Format cookie belum dikenali. Gunakan JSON Cookie-Editor, Netscape cookies.txt, atau header Cookie."
                },
                cookieValid = daftar.isNotEmpty(),
                pesanKesalahan = null,
            )
        }
    }

    fun tempelCookieDariClipboard(teks: String): Boolean {
        val bersih = teks.trim()
        if (bersih.isEmpty()) {
            _uiState.update {
                it.copy(
                    ringkasanCookie = "Clipboard kosong.",
                    cookieValid = false,
                )
            }
            return false
        }
        ubahCookieSesi(bersih)
        return _uiState.value.cookieValid == true
    }

    fun hapusCookieSesi() = ubahCookieSesi("")

    fun tempelUrlProxy(teks: String): Boolean {
        val hasil = PenguraiUrlProxy.urai(teks)
        if (hasil == null) {
            _uiState.update {
                it.copy(
                    hasilUjiProxy = "Format URL proxy tidak dikenali. Gunakan http://user:pass@host:port atau host:port:user:pass.",
                    ujiProxySukses = false,
                )
            }
            return false
        }
        val jenis = if (hasil.jenisNama == "SOCKS5") JenisProxy.SOCKS5 else JenisProxy.HTTP
        _uiState.update {
            it.copy(
                jenisProxy = jenis,
                hostProxy = hasil.host,
                portProxy = hasil.port.toString(),
                penggunaProxy = hasil.namaPengguna,
                sandiProxy = hasil.kataSandi,
                hasilUjiProxy = "Konfigurasi ${jenis.label} diisi otomatis (${hasil.host}:${hasil.port}).",
                ujiProxySukses = true,
                pesanKesalahan = null,
            )
        }
        return true
    }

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
            modeAutoApprove = state.modeAutoApprove,
            peranKantor = state.peranKantor,
            keahlianKantor = state.keahlianKantor,
            cookieSesiMentah = state.cookieSesiMentah,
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
