package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.domain.model.TelemetriSistem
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
    AKTIF("Aktif"),
    SIAP_VIDEO("Video"),
    BARU("Baru"),
}

data class BerandaUiState(
    val sedangMemuat: Boolean = true,
    val sedangMenyegarkan: Boolean = false,
    val semuaAkun: List<AkunMuse> = emptyList(),
    val akunTersaring: List<AkunMuse> = emptyList(),
    val sesiAktif: Map<String, StatusSesiAktif> = emptyMap(),
    val petaResource: Map<String, InfoResourceMuse> = emptyMap(),
    val telemetri: TelemetriSistem = TelemetriSistem(),
    val filterAktif: FilterBeranda = FilterBeranda.SEMUA,
    val jumlahAktif: Int = 0,
    val jumlahSiapVideo: Int = 0,
    val jumlahBaru: Int = 0,
    val pesanKesalahan: String? = null,
)

class BerandaViewModel(
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val filterAktif = MutableStateFlow(FilterBeranda.SEMUA)
    private val telemetri = MutableStateFlow(TelemetriSistem())
    private val kesalahanMuat = MutableStateFlow<String?>(null)
    private val sudahMuatAwal = MutableStateFlow(false)
    private val sedangMenyegarkan = MutableStateFlow(false)

    private val _efek = MutableSharedFlow<String>()
    val efek: SharedFlow<String> = _efek.asSharedFlow()

    val uiState: StateFlow<BerandaUiState> = combine(
        wadah.amatiDaftarAkun(),
        wadah.kelolaSesi.amatiSesiAktif(),
        wadah.penyimpanResourceMuse.amatiSemuaResource(),
        filterAktif,
        combine(
            telemetri,
            combine(
                kesalahanMuat,
                sudahMuatAwal,
                combine(sedangMenyegarkan, wadah.pengelolaSinkronLatar.sedangSinkronSemua) { r, s -> r || s },
            ) { err, loaded, refresh ->
                Triple(err, loaded, refresh)
            },
        ) { dataTelemetri, flags -> dataTelemetri to flags },
    ) { daftarAkun, petaSesi, petaResource, filter, (dataTelemetri, flags) ->
        val (err, loaded, refresh) = flags
        val jumlahAktif = daftarAkun.count { petaSesi.containsKey(it.id) }
        val jumlahSiapVideo = daftarAkun.count { akun ->
            val r = petaResource[akun.id]
            r == null || (r.statusAuth != "invalid" && !r.limitVideoAktif)
        }
        val jumlahBaru = daftarAkun.count { it.jumlahDibuka == 0 }
        val tersaring = daftarAkun.filter { akun ->
            when (filter) {
                FilterBeranda.SEMUA -> true
                FilterBeranda.AKTIF -> petaSesi.containsKey(akun.id)
                FilterBeranda.SIAP_VIDEO -> {
                    val r = petaResource[akun.id]
                    r == null || (r.statusAuth != "invalid" && !r.limitVideoAktif)
                }
                FilterBeranda.BARU -> akun.jumlahDibuka == 0
            }
        }
        BerandaUiState(
            sedangMemuat = !loaded,
            sedangMenyegarkan = refresh,
            semuaAkun = daftarAkun,
            akunTersaring = tersaring,
            sesiAktif = petaSesi,
            petaResource = petaResource,
            telemetri = dataTelemetri,
            filterAktif = filter,
            jumlahAktif = jumlahAktif,
            jumlahSiapVideo = jumlahSiapVideo,
            jumlahBaru = jumlahBaru,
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
        segarkanStatusSesi()
    }

    fun muatUlang() {
        viewModelScope.launch {
            sedangMenyegarkan.value = true
            kesalahanMuat.value = null
            when (val hasil = wadah.gudangAkunLokal.ambilSemuaAkun()) {
                is Hasil.Sukses -> {
                    wadah.kelolaSesi.segarkanStatus()
                    wadah.penyimpanResourceMuse.segarkanDariDisk()
                    telemetri.value = wadah.pengelolaTelemetri.ukurTelemetriDanPing()
                    sudahMuatAwal.value = true
                    val (sukses, total) = wadah.pengelolaSinkronLatar.sinkronkanSemuaKuotaTanpaBuka()
                    if (total > 0) {
                        _efek.emit("Kuota tersinkron: $sukses/$total akun.")
                    }
                }
                is Hasil.Gagal -> {
                    kesalahanMuat.value = hasil.kesalahan.pesan
                    sudahMuatAwal.value = true
                }
            }
            sedangMenyegarkan.value = false
        }
    }

    fun segarkanStatusSesi() {
        viewModelScope.launch {
            when (val hasil = wadah.gudangAkunLokal.ambilSemuaAkun()) {
                is Hasil.Sukses -> {
                    wadah.kelolaSesi.segarkanStatus()
                    wadah.penyimpanResourceMuse.segarkanDariDisk()
                    telemetri.value = wadah.pengelolaTelemetri.ukurTelemetriDanPing()
                }
                is Hasil.Gagal -> kesalahanMuat.value = hasil.kesalahan.pesan
            }
            sudahMuatAwal.value = true
        }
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

    fun urutkanAkun(urutanId: List<String>) {
        viewModelScope.launch {
            when (val hasil = wadah.urutkanAkun(urutanId)) {
                is Hasil.Sukses -> Unit
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = BerandaViewModel(wadah) as T
    }
}
