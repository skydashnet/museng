package id.skydash.musevault.domain.usecase

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PenguraiCookieSesi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.repository.GudangAkun

class SimpanAkunUseCase(
    private val gudangAkun: GudangAkun,
) {
    suspend operator fun invoke(akun: AkunMuse): Hasil<AkunMuse> {
        val aliasBersih = akun.alias.trim()
        if (aliasBersih.isEmpty()) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Nama atau alias akun wajib diisi."))
        }
        if (aliasBersih.length > 48) {
            return Hasil.Gagal(KesalahanAplikasi.Validasi("Alias akun maksimal 48 karakter."))
        }
        val proxy = akun.proxy
        if (proxy.jenis != JenisProxy.TANPA_PROXY) {
            if (proxy.host.trim().isEmpty()) {
                return Hasil.Gagal(KesalahanAplikasi.Validasi("Host proxy wajib diisi jika proxy aktif."))
            }
            if (proxy.port !in KonstantaMuse.BATAS_PORT_MIN..KonstantaMuse.BATAS_PORT_MAX) {
                return Hasil.Gagal(KesalahanAplikasi.Validasi("Port proxy harus berada di antara 1 sampai 65535."))
            }
        }
        val urlNormal = KonstantaMuse.normalisasiUrlAwal(akun.urlAwal)
        val cookieBersih = akun.cookieSesiMentah.trim()
        if (cookieBersih.isNotEmpty() && PenguraiCookieSesi.urai(cookieBersih, urlNormal).isEmpty()) {
            return Hasil.Gagal(
                KesalahanAplikasi.Validasi("Format cookie impor tidak valid. Gunakan JSON Cookie-Editor, Netscape cookies.txt, atau header Cookie."),
            )
        }
        val akunBersih = akun.copy(
            alias = aliasBersih,
            email = akun.email.trim(),
            catatan = akun.catatan.trim(),
            urlAwal = urlNormal,
            cookieSesiMentah = cookieBersih,
            proxy = proxy.copy(
                host = proxy.host.trim(),
                namaPengguna = proxy.namaPengguna.trim(),
            ),
        )
        return gudangAkun.simpanAkun(akunBersih)
    }
}
