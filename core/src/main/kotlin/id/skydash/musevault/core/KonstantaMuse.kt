package id.skydash.musevault.core

object KonstantaMuse {
    const val URL_BAWAAN_MUSE = "https://muse.ai"
    const val JUMLAH_SLOT_PROSES = 10
    const val BATAS_PORT_MIN = 1
    const val BATAS_PORT_MAX = 65535
    const val USER_AGENT_DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

    fun bersihkanUserAgentWebView(uaBawaan: String): String {
        return uaBawaan
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace(Regex("\\sVersion/\\d+\\.\\d+(?=\\s)"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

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
    val kodeGradienAkhir: Long,
    val namaLabel: String,
) {
    BIRU_CERULEAN(0xFF0B5CAD, 0xFF1E7BE0, "Biru Laut"),
    HIJAU_ZAMRUD(0xFF0E7A4B, 0xFF1BA36A, "Hijau Zamrud"),
    ORANYE_AMBER(0xFFB45309, 0xFFD97706, "Amber"),
    TERAKOTA(0xFFB93815, 0xFFE0522A, "Terakota"),
    TEAL_LAUT(0xFF0F766E, 0xFF149E94, "Teal"),
    MERAH_DELIMA(0xFFAE183E, 0xFFD92B57, "Delima"),
    ABU_GRAFIT(0xFF283344, 0xFF42526B, "Grafit"),
}
