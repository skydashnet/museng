package id.skydash.musevault.core

object KonstantaMuse {
    const val URL_BAWAAN_MUSE = "https://muse.ai"
    const val JUMLAH_SLOT_PROSES = 10
    const val BATAS_PORT_MIN = 1
    const val BATAS_PORT_MAX = 65535
    const val USER_AGENT_DESKTOP =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Safari/605.1.15"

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
    BIRU_CERULEAN(0xFF0052B4, 0xFF0E6BD4, "Biru Laut"),
    HIJAU_ZAMRUD(0xFF0B6941, 0xFF138253, "Hijau Zamrud"),
    ORANYE_AMBER(0xFF9E4706, 0xFFB85B0A, "Amber"),
    TERAKOTA(0xFFA32F12, 0xFFC2411D, "Terakota"),
    TEAL_LAUT(0xFF0B615A, 0xFF107B73, "Teal"),
    MERAH_DELIMA(0xFF961436, 0xFFB81E46, "Delima"),
    ABU_GRAFIT(0xFF1E2734, 0xFF334155, "Grafit"),
}
