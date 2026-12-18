package id.skydash.musevault.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.AktivitasHarian
import id.skydash.musevault.domain.model.CatatanAutoApprove
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.domain.model.TelemetriSistem
import id.skydash.musevault.sesi.LayananPenjagaAutoApprove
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
    val logAutoApprove: List<CatatanAutoApprove> = emptyList(),
    val autoApproveLatarAktif: Boolean = false,
    val sedangMengukur: Boolean = true,
    val sedangSinkronKuota: Boolean = false,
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
        combine(
            wadah.penyimpanLogAutoApprove.amatiLog(),
            wadah.penyimpanLogAutoApprove.amatiStatusLatar(),
            LayananPenjagaAutoApprove.sedangAktif,
            wadah.pengelolaSinkronLatar.sedangSinkronSemua,
            combine(telemetri, sedangMengukur) { dataTelemetri, mengukur -> dataTelemetri to mengukur },
        ) { logAa, flagLatar, layananAktif, sinkronKuota, (dataTelemetri, mengukur) ->
            MonitorExtra(logAa, flagLatar || layananAktif, sinkronKuota, dataTelemetri, mengukur)
        },
    ) { daftarAkun, sesiAktif, petaResource, riwayat, extra ->
        MonitorUiState(
            daftarAkun = daftarAkun,
            sesiAktif = sesiAktif,
            petaResource = petaResource,
            telemetri = extra.telemetri,
            riwayat7Hari = riwayat,
            logAutoApprove = extra.logAutoApprove,
            autoApproveLatarAktif = extra.autoApproveLatarAktif || wadah.penyimpanLogAutoApprove.apakahLatarAktif(),
            sedangMengukur = extra.sedangMengukur,
            sedangSinkronKuota = extra.sedangSinkronKuota,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonitorUiState(),
    )

    init {
        segarkanSemua()
    }

    private data class MonitorExtra(
        val logAutoApprove: List<CatatanAutoApprove>,
        val autoApproveLatarAktif: Boolean,
        val sedangSinkronKuota: Boolean,
        val telemetri: TelemetriSistem,
        val sedangMengukur: Boolean,
    )

    fun segarkanSemua() {
        viewModelScope.launch {
            sedangMengukur.value = true
            wadah.gudangAkunLokal.ambilSemuaAkun()
            wadah.kelolaSesi.segarkanStatus()
            wadah.penyimpanResourceMuse.segarkanDariDisk()
            wadah.penyimpanLogAutoApprove.segarkanDariDisk()
            telemetri.value = wadah.pengelolaTelemetri.ukurTelemetriDanPing()
            sedangMengukur.value = false
        }
    }

    fun segarkanDanSinkronKuota() {
        viewModelScope.launch {
            sedangMengukur.value = true
            wadah.gudangAkunLokal.ambilSemuaAkun()
            wadah.kelolaSesi.segarkanStatus()
            wadah.penyimpanResourceMuse.segarkanDariDisk()
            wadah.penyimpanLogAutoApprove.segarkanDariDisk()
            telemetri.value = wadah.pengelolaTelemetri.ukurTelemetriDanPing()
            sedangMengukur.value = false
            val (sukses, total) = wadah.pengelolaSinkronLatar.sinkronkanSemuaKuotaTanpaBuka()
            if (total > 0) {
                _efek.emit("Sinkronisasi kuota selesai: $sukses/$total akun diperbarui.")
            } else {
                _efek.emit("Belum ada akun dengan cookie/sesi aktif untuk disinkronkan.")
            }
        }
    }

    fun ubahModeAutoApprove(akun: AkunMuse, mode: ModeAutoApprove) {
        viewModelScope.launch {
            when (val hasil = wadah.simpanAkun(akun.copy(modeAutoApprove = mode))) {
                is Hasil.Sukses -> {
                    _efek.emit("Auto-Approve ${akun.alias}: ${mode.label}")
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun alihAutoApproveLatar(context: Context) {
        viewModelScope.launch {
            val aktifSekarang = wadah.penyimpanLogAutoApprove.apakahLatarAktif() ||
                LayananPenjagaAutoApprove.apakahSedangBerjalan(context) ||
                LayananPenjagaAutoApprove.sedangAktif.value
            if (aktifSekarang) {
                wadah.penyimpanLogAutoApprove.aturLatarAktif(false)
                LayananPenjagaAutoApprove.hentikan(context)
                _efek.emit("Auto-Approve latar belakang dihentikan.")
                return@launch
            }
            val semua = (wadah.gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
            val kandidat = semua.filter { it.modeAutoApprove != ModeAutoApprove.MATI }
            if (kandidat.isEmpty()) {
                _efek.emit("Aktifkan Auto-Approve (Terfilter/Penuh) pada minimal satu akun dulu.")
                return@launch
            }
            wadah.penyimpanLogAutoApprove.aturLatarAktif(true)
            LayananPenjagaAutoApprove.mulai(context)
            _efek.emit("Auto-Approve latar belakang dimulai untuk ${kandidat.size} akun.")
        }
    }

    fun bersihkanLogAutoApprove() {
        viewModelScope.launch {
            wadah.penyimpanLogAutoApprove.bersihkanLog()
            _efek.emit("Riwayat Auto-Approve dibersihkan.")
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
