package id.skydash.musevault.domain.repository

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.AktivitasHarian
import id.skydash.musevault.domain.model.CatatanAutoApprove
import id.skydash.musevault.domain.model.HasilUjiProxy
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.KonfigurasiWebDav
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import id.skydash.musevault.domain.model.StatusSesiAktif
import id.skydash.musevault.domain.model.TelemetriSistem
import kotlinx.coroutines.flow.Flow

interface GudangAkun {
    fun amatiDaftarAkun(): Flow<List<AkunMuse>>
    suspend fun ambilSemuaAkun(): Hasil<List<AkunMuse>>
    suspend fun ambilAkun(idAkun: String): Hasil<AkunMuse>
    suspend fun simpanAkun(akun: AkunMuse): Hasil<AkunMuse>
    suspend fun hapusAkun(idAkun: String): Hasil<Unit>
    suspend fun tandaiTerakhirDibuka(idAkun: String, waktuMillis: Long): Hasil<Unit>
    suspend fun urutkanUlangAkun(urutanId: List<String>): Hasil<Unit>
    suspend fun gantiSemuaAkun(daftarBaru: List<AkunMuse>, gabungDenganYangAda: Boolean): Hasil<Int>
}

interface PengelolaPengaturan {
    fun amatiPengaturan(): Flow<PengaturanAplikasi>
    suspend fun ubahModeTema(modeTema: ModeTema): Hasil<Unit>
    suspend fun ubahNamaPemberiMisi(nama: String): Hasil<Unit>
    suspend fun simpanPengaturanLanjutan(
        autoHandoffKuota: Boolean,
        webdav: KonfigurasiWebDav,
        glimmerLokal: KonfigurasiGlimmerLokal,
        urlRelayLinux: String,
    ): Hasil<Unit>
    suspend fun aturPinBaru(pin: String): Hasil<Unit>
    suspend fun verifikasiPin(pin: String): Hasil<Boolean>
    suspend fun hapusPin(): Hasil<Unit>
}

interface PengelolaSesiProses {
    fun amatiSesiAktif(): Flow<Map<String, StatusSesiAktif>>
    suspend fun segarkanStatusProses(): Map<String, StatusSesiAktif>
    suspend fun bukaSesiAkun(idAkun: String): Hasil<Int>
    suspend fun tidurkanSesiAkun(idAkun: String): Hasil<Unit>
    suspend fun tidurkanSemuaSesi(): Hasil<Int>
    suspend fun resetCookieAkun(idAkun: String): Hasil<Unit>
}

interface PengelolaTelemetri {
    fun amatiRiwayat7Hari(): Flow<List<AktivitasHarian>>
    suspend fun catatPembukaanSesi()
    suspend fun ukurTelemetriDanPing(): TelemetriSistem
}

interface PengelolaResourceMuse {
    fun amatiSemuaResource(): Flow<Map<String, InfoResourceMuse>>
    suspend fun segarkanDariDisk(): Map<String, InfoResourceMuse>
    suspend fun ambilResource(idAkun: String): InfoResourceMuse?
    suspend fun simpanResource(info: InfoResourceMuse)
    suspend fun simpanAvatarByte(idAkun: String, bytes: ByteArray): String?
    suspend fun hapusResource(idAkun: String)
}

interface PengelolaLogAutoApprove {
    fun amatiLog(): Flow<List<CatatanAutoApprove>>
    suspend fun segarkanDariDisk(): List<CatatanAutoApprove>
    suspend fun tambahCatatan(daftar: List<CatatanAutoApprove>)
    suspend fun bersihkanLog()
    fun simpanUrlTerakhirMuse(idAkun: String, url: String?)
    fun ambilUrlTerakhirMuse(idAkun: String): String
}

interface PengujiJaringanProxy {
    suspend fun ujiKoneksi(proxy: KonfigurasiProxy): Hasil<HasilUjiProxy>
}

interface PengelolaCadangan {
    suspend fun eksporTerenkripsi(kataSandi: String): Hasil<ByteArray>
    suspend fun imporTerenkripsi(
        dataTerenkripsi: ByteArray,
        kataSandi: String,
        gabungDenganYangAda: Boolean,
    ): Hasil<Int>
}
