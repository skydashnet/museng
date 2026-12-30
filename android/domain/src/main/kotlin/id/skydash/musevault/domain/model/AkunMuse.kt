package id.skydash.musevault.domain.model

import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.core.WarnaPenandaAkun

enum class JenisProxy(val label: String) {
    TANPA_PROXY("Langsung"),
    HTTP("HTTP"),
    SOCKS5("SOCKS5"),
}

enum class ModePeramban(val label: String) {
    MOBILE("Mobile"),
    DESKTOP("Desktop"),
}

enum class ModeTema(val label: String) {
    SISTEM("Ikuti Sistem"),
    TERANG("Terang"),
    GELAP("Gelap"),
}

enum class ModeAutoApprove(val label: String) {
    MATI("Mati"),
    TERFILTER("Terfilter"),
    PENUH("Penuh"),
}

data class KonfigurasiProxy(
    val jenis: JenisProxy = JenisProxy.TANPA_PROXY,
    val host: String = "",
    val port: Int = 0,
    val namaPengguna: String = "",
    val kataSandi: String = "",
) {
    val aktif: Boolean
        get() = jenis != JenisProxy.TANPA_PROXY && host.isNotBlank() && port in 1..65535

    fun ringkasan(): String = when {
        !aktif -> "Koneksi langsung"
        namaPengguna.isNotBlank() -> "${jenis.label} (${host}:$port, auth)"
        else -> "${jenis.label} (${host}:$port)"
    }
}

data class AkunMuse(
    val id: String,
    val alias: String,
    val email: String = "",
    val warnaPenanda: WarnaPenandaAkun = WarnaPenandaAkun.BIRU_CERULEAN,
    val catatan: String = "",
    val urlAwal: String = KonstantaMuse.URL_BAWAAN_MUSE,
    val modePeramban: ModePeramban = ModePeramban.DESKTOP,
    val modeAutoApprove: ModeAutoApprove = ModeAutoApprove.MATI,
    val peranKantor: PeranKantor = PeranKantor.UMUM,
    val keahlianKantor: String = "",
    val proxy: KonfigurasiProxy = KonfigurasiProxy(),
    val cookieSesiMentah: String = "",
    val cookieSesiVersi: Long = 0L,
    val dibuatPadaMillis: Long = 0L,
    val terakhirDibukaMillis: Long = 0L,
    val jumlahDibuka: Int = 0,
)

data class TelemetriSistem(
    val latensiMuseMs: Long? = null,
    val terhubungKeMuse: Boolean = false,
    val terakhirDicekJam: String = "--:--:--",
    val persenRamPerangkat: Int = 0,
    val ramTerpakaiAppMb: Float = 0f,
    val ramHeapAppMb: Int = 0,
    val ramHeapMaksMb: Int = 0,
)

data class AktivitasHarian(
    val tanggalIso: String,
    val labelHari: String,
    val jumlahSesi: Int,
)

data class StatusSesiAktif(
    val idAkun: String,
    val indeksSlot: Int,
    val pid: Int,
    val namaProses: String,
    val dibukaPadaMillis: Long,
    val ramPssMb: Float = 0f,
)

data class CatatanAutoApprove(
    val idAkun: String,
    val namaAkun: String,
    val labelTombol: String,
    val waktuMillis: Long,
)

data class InfoResourceMuse(
    val idAkun: String,
    val pathAvatarLokal: String = "",
    val urlAvatarAsal: String = "",
    val idVm: String = "",
    val tipeVm: String = "",
    val statusVm: String = "",
    val labelPlan: String = "",
    val nilaiKuotaPlan: String = "",
    val persenKuotaMingguan: Int? = null,
    val infoResetMingguan: String = "",
    val labelEkstra: String = "",
    val infoKuotaEkstra: String = "",
    val persenKuotaEkstra: Int? = null,
    val totalTokenEkstra: String = "",
    val sisaTokenEkstra: String = "",
    val statusAuth: String = "",
    val sinkronPadaMillis: Long = 0L,
    val limitVideoAktif: Boolean = false,
    val infoLimitVideo: String = "",
    val jumlahTugasTerjadwal: Int = 0,
    val daftarKonektorTerdeteksi: List<String> = emptyList(),
    val izinTerdeteksi: String = "",
    val interestsIklanAktif: Boolean? = null,
    val mediaTerakhirUrl: String = "",
)

data class SnapshotKuotaHarian(
    val tanggalIso: String,
    val idAkun: String,
    val namaAkun: String,
    val persenMingguan: Int,
    val persenEkstraSisa: Int,
    val sisaTokenTeks: String,
    val limitVideoAktif: Boolean = false,
)

data class KonfigurasiWebDav(
    val aktif: Boolean = false,
    val urlEndpoint: String = "",
    val namaPengguna: String = "",
    val kataSandi: String = "",
    val namaFile: String = "skymuse_backup.musebak",
) {
    fun urlLengkap(): String {
        val base = urlEndpoint.trim().trimEnd('/')
        val file = namaFile.trim().trimStart('/')
        return when {
            base.isEmpty() -> ""
            file.isEmpty() -> "$base/skymuse_backup.musebak"
            base.endsWith(".musebak") -> base
            else -> "$base/$file"
        }
    }
}

data class KonfigurasiGlimmerLokal(
    val aktif: Boolean = false,
    val urlBase: String = "http://127.0.0.1:8080/v1",
    val namaModel: String = "Muse-Glimmer-1.5-30B",
    val apiKey: String = "",
    val gunakanDiKantor: Boolean = false,
)

data class HasilUjiProxy(
    val berhasil: Boolean,
    val latensiMillis: Long,
    val pesan: String,
)

data class PengaturanAplikasi(
    val modeTema: ModeTema = ModeTema.SISTEM,
    val pinAktif: Boolean = false,
    val namaPemberiMisi: String = "Boss",
    val autoHandoffKuota: Boolean = true,
    val webdav: KonfigurasiWebDav = KonfigurasiWebDav(),
    val glimmerLokal: KonfigurasiGlimmerLokal = KonfigurasiGlimmerLokal(),
    val urlRelayLinux: String = "",
)
