package id.skydash.musevault.data.model

import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.core.WarnaPenandaAkun
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.KonfigurasiWebDav
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.ModePeramban
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import kotlinx.serialization.Serializable

@Serializable
data class ProxyDto(
    val jenis: String = JenisProxy.TANPA_PROXY.name,
    val host: String = "",
    val port: Int = 0,
    val namaPengguna: String = "",
    val kataSandi: String = "",
)

@Serializable
data class AkunMuseDto(
    val id: String,
    val alias: String,
    val email: String = "",
    val warnaPenanda: String = WarnaPenandaAkun.BIRU_CERULEAN.name,
    val catatan: String = "",
    val urlAwal: String = KonstantaMuse.URL_BAWAAN_MUSE,
    val modePeramban: String = ModePeramban.DESKTOP.name,
    val modeAutoApprove: String = ModeAutoApprove.MATI.name,
    val peranKantor: String = PeranKantor.UMUM.name,
    val keahlianKantor: String = "",
    val proxy: ProxyDto = ProxyDto(),
    val cookieSesiMentah: String = "",
    val cookieSesiVersi: Long = 0L,
    val dibuatPadaMillis: Long = 0L,
    val terakhirDibukaMillis: Long = 0L,
    val jumlahDibuka: Int = 0,
)

@Serializable
data class BrankasAkunDto(
    val versi: Int = 1,
    val daftarAkun: List<AkunMuseDto> = emptyList(),
)

@Serializable
data class WebDavDto(
    val aktif: Boolean = false,
    val urlEndpoint: String = "",
    val namaPengguna: String = "",
    val kataSandi: String = "",
    val namaFile: String = "skymuse_backup.musebak",
)

@Serializable
data class GlimmerLokalDto(
    val aktif: Boolean = false,
    val urlBase: String = "http://127.0.0.1:8080/v1",
    val namaModel: String = "Muse-Glimmer-1.5-30B",
    val apiKey: String = "",
    val gunakanDiKantor: Boolean = false,
)

@Serializable
data class PengaturanDto(
    val modeTema: String = ModeTema.SISTEM.name,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val namaPemberiMisi: String = "Boss",
    val autoHandoffKuota: Boolean = true,
    val webdav: WebDavDto = WebDavDto(),
    val glimmerLokal: GlimmerLokalDto = GlimmerLokalDto(),
    val urlRelayLinux: String = "",
)

@Serializable
data class PenugasanSlotDto(
    val indeksSlot: Int,
    val idAkun: String,
    val dibukaPadaMillis: Long,
)

@Serializable
data class PetaSlotDto(
    val daftarSlot: List<PenugasanSlotDto> = emptyList(),
)

fun ProxyDto.toDomain(): KonfigurasiProxy = KonfigurasiProxy(
    jenis = runCatching { JenisProxy.valueOf(jenis) }.getOrDefault(JenisProxy.TANPA_PROXY),
    host = host,
    port = port,
    namaPengguna = namaPengguna,
    kataSandi = kataSandi,
)

fun KonfigurasiProxy.toDto(): ProxyDto = ProxyDto(
    jenis = jenis.name,
    host = host,
    port = port,
    namaPengguna = namaPengguna,
    kataSandi = kataSandi,
)

fun AkunMuseDto.toDomain(): AkunMuse = AkunMuse(
    id = id,
    alias = alias,
    email = email,
    warnaPenanda = runCatching { WarnaPenandaAkun.valueOf(warnaPenanda) }.getOrDefault(WarnaPenandaAkun.BIRU_CERULEAN),
    catatan = catatan,
    urlAwal = KonstantaMuse.normalisasiUrlAwal(urlAwal),
    modePeramban = runCatching { ModePeramban.valueOf(modePeramban) }.getOrDefault(ModePeramban.DESKTOP),
    modeAutoApprove = runCatching { ModeAutoApprove.valueOf(modeAutoApprove) }.getOrDefault(ModeAutoApprove.MATI),
    peranKantor = runCatching { PeranKantor.valueOf(peranKantor) }.getOrDefault(PeranKantor.UMUM),
    keahlianKantor = keahlianKantor,
    proxy = proxy.toDomain(),
    cookieSesiMentah = cookieSesiMentah,
    cookieSesiVersi = cookieSesiVersi,
    dibuatPadaMillis = dibuatPadaMillis,
    terakhirDibukaMillis = terakhirDibukaMillis,
    jumlahDibuka = jumlahDibuka,
)

fun AkunMuse.toDto(): AkunMuseDto = AkunMuseDto(
    id = id,
    alias = alias,
    email = email,
    warnaPenanda = warnaPenanda.name,
    catatan = catatan,
    urlAwal = urlAwal,
    modePeramban = modePeramban.name,
    modeAutoApprove = modeAutoApprove.name,
    peranKantor = peranKantor.name,
    keahlianKantor = keahlianKantor,
    proxy = proxy.toDto(),
    cookieSesiMentah = cookieSesiMentah,
    cookieSesiVersi = cookieSesiVersi,
    dibuatPadaMillis = dibuatPadaMillis,
    terakhirDibukaMillis = terakhirDibukaMillis,
    jumlahDibuka = jumlahDibuka,
)

fun PengaturanDto.toDomain(): PengaturanAplikasi = PengaturanAplikasi(
    modeTema = runCatching { ModeTema.valueOf(modeTema) }.getOrDefault(ModeTema.SISTEM),
    pinAktif = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank(),
    namaPemberiMisi = namaPemberiMisi.trim().ifBlank { "Boss" },
    autoHandoffKuota = autoHandoffKuota,
    webdav = KonfigurasiWebDav(
        aktif = webdav.aktif,
        urlEndpoint = webdav.urlEndpoint,
        namaPengguna = webdav.namaPengguna,
        kataSandi = webdav.kataSandi,
        namaFile = webdav.namaFile.ifBlank { "skymuse_backup.musebak" },
    ),
    glimmerLokal = KonfigurasiGlimmerLokal(
        aktif = glimmerLokal.aktif,
        urlBase = glimmerLokal.urlBase.ifBlank { "http://127.0.0.1:8080/v1" },
        namaModel = glimmerLokal.namaModel.ifBlank { "Muse-Glimmer-1.5-30B" },
        apiKey = glimmerLokal.apiKey,
        gunakanDiKantor = glimmerLokal.gunakanDiKantor,
    ),
    urlRelayLinux = urlRelayLinux,
)
