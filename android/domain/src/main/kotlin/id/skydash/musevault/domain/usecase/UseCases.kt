package id.skydash.musevault.domain.usecase

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.HasilUjiProxy
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.domain.repository.GudangAkun
import id.skydash.musevault.domain.repository.PengelolaCadangan
import id.skydash.musevault.domain.repository.PengelolaPengaturan
import id.skydash.musevault.domain.repository.PengelolaResourceMuse
import id.skydash.musevault.domain.repository.PengelolaSesiProses
import id.skydash.musevault.domain.repository.PengelolaTelemetri
import id.skydash.musevault.domain.repository.PengujiJaringanProxy
import kotlinx.coroutines.flow.Flow

class AmatiDaftarAkunUseCase(
    private val gudangAkun: GudangAkun,
) {
    operator fun invoke(): Flow<List<AkunMuse>> = gudangAkun.amatiDaftarAkun()
}

class HapusAkunUseCase(
    private val gudangAkun: GudangAkun,
    private val pengelolaSesiProses: PengelolaSesiProses,
    private val pengelolaResourceMuse: PengelolaResourceMuse? = null,
) {
    suspend operator fun invoke(idAkun: String): Hasil<Unit> {
        pengelolaSesiProses.tidurkanSesiAkun(idAkun)
        pengelolaResourceMuse?.hapusResource(idAkun)
        return gudangAkun.hapusAkun(idAkun)
    }
}

class UjiProxyUseCase(
    private val pengujiJaringanProxy: PengujiJaringanProxy,
) {
    suspend operator fun invoke(proxy: KonfigurasiProxy): Hasil<HasilUjiProxy> {
        if (proxy.jenis == JenisProxy.TANPA_PROXY) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Pilih jenis proxy HTTP atau SOCKS5 terlebih dahulu."))
        }
        if (proxy.host.trim().isEmpty()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Host proxy tidak boleh kosong."))
        }
        if (proxy.port !in KonstantaMuse.BATAS_PORT_MIN..KonstantaMuse.BATAS_PORT_MAX) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Port proxy tidak valid (1 sampai 65535)."))
        }
        return pengujiJaringanProxy.ujiKoneksi(proxy.copy(host = proxy.host.trim()))
    }
}

class KelolaSesiUseCase(
    private val gudangAkun: GudangAkun,
    private val pengelolaSesiProses: PengelolaSesiProses,
    private val pengelolaTelemetri: PengelolaTelemetri? = null,
    private val pengelolaResourceMuse: PengelolaResourceMuse? = null,
) {
    fun amatiSesiAktif(): Flow<Map<String, StatusSesiAktif>> = pengelolaSesiProses.amatiSesiAktif()

    suspend fun segarkanStatus(): Map<String, StatusSesiAktif> = pengelolaSesiProses.segarkanStatusProses()

    suspend fun bukaSesi(idAkun: String, waktuMillis: Long): Hasil<Int> {
        val hasilSlot = pengelolaSesiProses.bukaSesiAkun(idAkun)
        if (hasilSlot is Hasil.Sukses) {
            gudangAkun.tandaiTerakhirDibuka(idAkun, waktuMillis)
            pengelolaTelemetri?.catatPembukaanSesi()
        }
        return hasilSlot
    }

    suspend fun tidurkanSesi(idAkun: String): Hasil<Unit> = pengelolaSesiProses.tidurkanSesiAkun(idAkun)

    suspend fun tidurkanSemua(): Hasil<Int> = pengelolaSesiProses.tidurkanSemuaSesi()

    suspend fun resetCookie(idAkun: String): Hasil<Unit> {
        val hasil = pengelolaSesiProses.resetCookieAkun(idAkun)
        if (hasil is Hasil.Sukses) {
            pengelolaResourceMuse?.hapusResource(idAkun)
        }
        return hasil
    }
}

class KelolaCadanganUseCase(
    private val pengelolaCadangan: PengelolaCadangan,
) {
    suspend fun ekspor(kataSandi: String): Hasil<ByteArray> {
        if (kataSandi.length < 4) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Kata sandi cadangan minimal 4 karakter."))
        }
        return pengelolaCadangan.eksporTerenkripsi(kataSandi)
    }

    suspend fun impor(
        dataTerenkripsi: ByteArray,
        kataSandi: String,
        gabungDenganYangAda: Boolean,
    ): Hasil<Int> {
        if (dataTerenkripsi.isEmpty()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("File cadangan kosong."))
        }
        if (kataSandi.isEmpty()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Masukkan kata sandi untuk membuka cadangan."))
        }
        return pengelolaCadangan.imporTerenkripsi(dataTerenkripsi, kataSandi, gabungDenganYangAda)
    }
}

class KelolaPengaturanUseCase(
    private val pengelolaPengaturan: PengelolaPengaturan,
) {
    fun amati(): Flow<PengaturanAplikasi> = pengelolaPengaturan.amatiPengaturan()

    suspend fun ubahTema(modeTema: ModeTema): Hasil<Unit> = pengelolaPengaturan.ubahModeTema(modeTema)

    suspend fun ubahNamaPemberiMisi(nama: String): Hasil<Unit> {
        val bersih = nama.trim().replace(Regex("\\s+"), " ").take(32)
        if (bersih.isBlank()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Nama Boss / pemberi misi tidak boleh kosong."))
        }
        return pengelolaPengaturan.ubahNamaPemberiMisi(bersih)
    }

    suspend fun simpanPengaturanLanjutan(
        autoHandoffKuota: Boolean,
        webdav: id.skydash.musevault.domain.model.KonfigurasiWebDav,
        glimmerLokal: id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal,
        urlRelayLinux: String,
    ): Hasil<Unit> = pengelolaPengaturan.simpanPengaturanLanjutan(
        autoHandoffKuota = autoHandoffKuota,
        webdav = webdav,
        glimmerLokal = glimmerLokal,
        urlRelayLinux = urlRelayLinux.trim(),
    )

    suspend fun aturPin(pin: String): Hasil<Unit> {
        if (!pin.matches(Regex("^\\d{4,6}$"))) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("PIN harus terdiri dari 4 sampai 6 digit angka."))
        }
        return pengelolaPengaturan.aturPinBaru(pin)
    }

    suspend fun verifikasiPin(pin: String): Hasil<Boolean> = pengelolaPengaturan.verifikasiPin(pin)

    suspend fun nonaktifkanPin(): Hasil<Unit> = pengelolaPengaturan.hapusPin()
}

class UrutkanAkunUseCase(
    private val gudangAkun: GudangAkun,
) {
    suspend operator fun invoke(urutanId: List<String>): Hasil<Unit> {
        if (urutanId.size <= 1) return Hasil.Sukses(Unit)
        return gudangAkun.urutkanUlangAkun(urutanId)
    }
}
