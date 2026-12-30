package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.data.jaringan.SinkronWebDavDanGlimmer
import id.skydash.musevault.data.sesi.PengekstrakCookieWebView
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal
import id.skydash.musevault.domain.model.KonfigurasiWebDav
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

    fun simpanPengaturanLanjutan(
        autoHandoffKuota: Boolean,
        webdav: KonfigurasiWebDav,
        glimmerLokal: KonfigurasiGlimmerLokal,
        urlRelayLinux: String,
    ) {
        viewModelScope.launch {
            when (val h = wadah.kelolaPengaturan.simpanPengaturanLanjutan(autoHandoffKuota, webdav, glimmerLokal, urlRelayLinux)) {
                is Hasil.Sukses -> _efek.emit("Pengaturan lanjutan disimpan.")
                is Hasil.Gagal -> _efek.emit(h.kesalahan.pesan)
            }
        }
    }

    fun unggahWebDav(cfg: KonfigurasiWebDav, sandiMusebak: String) {
        viewModelScope.launch {
            val exp = withContext(Dispatchers.IO) { wadah.kelolaCadangan.ekspor(sandiMusebak) }
            when (exp) {
                is Hasil.Gagal -> _efek.emit(exp.kesalahan.pesan)
                is Hasil.Sukses -> when (val up = SinkronWebDavDanGlimmer.webdavUnggah(cfg, exp.data)) {
                    is Hasil.Sukses -> _efek.emit(up.data)
                    is Hasil.Gagal -> _efek.emit(up.kesalahan.pesan)
                }
            }
        }
    }

    fun unduhGabungWebDav(cfg: KonfigurasiWebDav, sandiMusebak: String) {
        viewModelScope.launch {
            when (val dl = SinkronWebDavDanGlimmer.webdavUnduh(cfg)) {
                is Hasil.Gagal -> _efek.emit(dl.kesalahan.pesan)
                is Hasil.Sukses -> when (val imp = wadah.kelolaCadangan.impor(dl.data, sandiMusebak, true)) {
                    is Hasil.Sukses -> _efek.emit("${imp.data} akun digabung dari WebDAV.")
                    is Hasil.Gagal -> _efek.emit(imp.kesalahan.pesan)
                }
            }
        }
    }

    fun tesGlimmerLokal(cfg: KonfigurasiGlimmerLokal) {
        viewModelScope.launch {
            when (val h = SinkronWebDavDanGlimmer.ujiEndpointGlimmer(cfg)) {
                is Hasil.Sukses -> _efek.emit(h.data)
                is Hasil.Gagal -> _efek.emit(h.kesalahan.pesan)
            }
        }
    }

    fun cekRelayLinux(urlPairing: String) {
        viewModelScope.launch {
            when (val h = SinkronWebDavDanGlimmer.cekStatusRelayLinux(urlPairing)) {
                is Hasil.Sukses -> _efek.emit(h.data)
                is Hasil.Gagal -> _efek.emit(h.kesalahan.pesan)
            }
        }
    }

    fun switchVideoRelayLinux(urlPairing: String) {
        viewModelScope.launch {
            when (val h = SinkronWebDavDanGlimmer.kirimPerintahRelayLinux(urlPairing, "switch_video_ready")) {
                is Hasil.Sukses -> _efek.emit(h.data)
                is Hasil.Gagal -> _efek.emit(h.kesalahan.pesan)
            }
        }
    }

    suspend fun buatCsvTren14Hari(): String = wadah.penyimpanResourceMuse.bangunCsvTren14Hari()

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PengaturanViewModel(wadah) as T
    }
}
