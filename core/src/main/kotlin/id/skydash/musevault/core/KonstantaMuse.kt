package id.skydash.musevault.core

object KonstantaMuse {
    const val URL_BAWAAN_MUSE = "https://muse.ai"
    const val JUMLAH_SLOT_PROSES = 10
    const val BATAS_PORT_MIN = 1
    const val BATAS_PORT_MAX = 65535
    const val USER_AGENT_DESKTOP =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun buatSuffixDirektori(idAkun: String): String {
        val bersih = idAkun.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val hasil = if (bersih.isBlank()) "default" else bersih.take(48)
        return "muse_$hasil"
    }

    fun normalisasiUrlAwal(url: String): String {
        val dipangkas = url.trim()
        if (dipangkas.isEmpty()) return URL_BAWAAN_MUSE
        return if (dipangkas.startsWith("https://") || dipangkas.startsWith("http://")) {
            dipangkas
        } else {
            "https://$dipangkas"
        }
    }
}

enum class WarnaPenandaAkun(
    val kodeHex: Long,
    val namaLabel: String,
) {
    BIRU_CERULEAN(0xFF0066CC, "Biru Laut"),
    HIJAU_ZAMRUD(0xFF15803D, "Hijau Zamrud"),
    ORANYE_AMBER(0xFFB45309, "Amber"),
    TERAKOTA(0xFFC2410C, "Terakota"),
    TEAL_LAUT(0xFF0F766E, "Teal"),
    MERAH_DELIMA(0xFFBE123C, "Delima"),
    ABU_GRAFIT(0xFF334155, "Grafit"),
}
