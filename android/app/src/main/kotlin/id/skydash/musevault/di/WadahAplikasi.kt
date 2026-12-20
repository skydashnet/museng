package id.skydash.musevault.di

import android.content.Context
import id.skydash.musevault.BuildConfig
import id.skydash.musevault.data.jaringan.PengujiProxySocket
import id.skydash.musevault.data.kantor.PenyimpanKantor
import id.skydash.musevault.data.kantor.PenyimpanSkillKantor
import id.skydash.musevault.data.keamanan.PenyimpanTerenkripsi
import id.skydash.musevault.data.pembaruan.PemeriksaPembaruanGithub
import id.skydash.musevault.data.penyimpanan.GudangAkunLokal
import id.skydash.musevault.data.sesi.PelacakProsesSesi
import id.skydash.musevault.data.sesi.PengekstrakCookieWebView
import id.skydash.musevault.data.telemetri.PengelolaTelemetriSistem
import id.skydash.musevault.data.telemetri.PenyimpanLogAutoApprove
import id.skydash.musevault.data.telemetri.PenyimpanResourceMuse
import id.skydash.musevault.domain.usecase.AmatiDaftarAkunUseCase
import id.skydash.musevault.domain.usecase.CekPembaruanUseCase
import id.skydash.musevault.domain.usecase.HapusAkunUseCase
import id.skydash.musevault.domain.usecase.KelolaCadanganUseCase
import id.skydash.musevault.domain.usecase.KelolaPengaturanUseCase
import id.skydash.musevault.domain.usecase.KelolaSesiUseCase
import id.skydash.musevault.domain.usecase.SimpanAkunUseCase
import id.skydash.musevault.domain.usecase.UjiProxyUseCase
import id.skydash.musevault.domain.usecase.UrutkanAkunUseCase
import id.skydash.musevault.sesi.PeluncurSesiAndroid
import id.skydash.musevault.sesi.PengelolaKantor
import id.skydash.musevault.sesi.PengelolaSinkronLatar

class WadahAplikasi(context: Context) {
    val konteksAplikasi: Context = context.applicationContext
    private val penyimpanTerenkripsi = PenyimpanTerenkripsi(konteksAplikasi)
    val gudangAkunLokal = GudangAkunLokal(
        penyimpan = penyimpanTerenkripsi,
        pengekstrakCookieAkun = { akun ->
            PengekstrakCookieWebView.ekstrakJsonCookieUntukAkun(konteksAplikasi, akun.id)
        },
    )
    val pelacakProsesSesi = PelacakProsesSesi(konteksAplikasi)
    val pengelolaTelemetri = PengelolaTelemetriSistem(konteksAplikasi)
    val penyimpanResourceMuse = PenyimpanResourceMuse(konteksAplikasi)
    val penyimpanLogAutoApprove = PenyimpanLogAutoApprove(konteksAplikasi)
    val penyimpanKantor = PenyimpanKantor(penyimpanTerenkripsi)
    val penyimpanSkillKantor = PenyimpanSkillKantor(penyimpanTerenkripsi)
    val pengelolaSinkronLatar = PengelolaSinkronLatar(
        context = konteksAplikasi,
        gudangAkunLokal = gudangAkunLokal,
        pelacakProsesSesi = pelacakProsesSesi,
        penyimpanResourceMuse = penyimpanResourceMuse,
        penyimpanLogAutoApprove = penyimpanLogAutoApprove,
    )
    val pengelolaKantor = PengelolaKantor(
        context = konteksAplikasi,
        gudangAkunLokal = gudangAkunLokal,
        pelacakProsesSesi = pelacakProsesSesi,
        pengelolaSinkronLatar = pengelolaSinkronLatar,
        penyimpanKantor = penyimpanKantor,
        penyimpanSkillKantor = penyimpanSkillKantor,
    )
    private val pengujiProxy = PengujiProxySocket()
    private val pemeriksaPembaruan = PemeriksaPembaruanGithub(
        context = konteksAplikasi,
        pemilikRepo = BuildConfig.GITHUB_PEMILIK,
        namaRepo = BuildConfig.GITHUB_REPO,
    )

    val amatiDaftarAkun = AmatiDaftarAkunUseCase(gudangAkunLokal)
    val simpanAkun = SimpanAkunUseCase(gudangAkunLokal)
    val urutkanAkun = UrutkanAkunUseCase(gudangAkunLokal)
    val hapusAkun = HapusAkunUseCase(gudangAkunLokal, pelacakProsesSesi, penyimpanResourceMuse)
    val ujiProxy = UjiProxyUseCase(pengujiProxy)
    val kelolaSesi = KelolaSesiUseCase(gudangAkunLokal, pelacakProsesSesi, pengelolaTelemetri, penyimpanResourceMuse)
    val kelolaCadangan = KelolaCadanganUseCase(gudangAkunLokal)
    val kelolaPengaturan = KelolaPengaturanUseCase(gudangAkunLokal)
    val cekPembaruan = CekPembaruanUseCase(pemeriksaPembaruan)
    val peluncurSesi = PeluncurSesiAndroid(konteksAplikasi, kelolaSesi, gudangAkunLokal)
}
