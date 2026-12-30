package id.skydash.musevault.core

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class BarisTrenKuota(
    val tanggalIso: String,
    val idAkun: String,
    val namaAkun: String,
    val persenMingguan: Int,
    val persenEkstraSisa: Int,
    val sisaTokenTeks: String,
    val limitVideoAktif: Boolean,
)

object FiturMuse {
    private val REGEX_LIMIT_VIDEO = Regex(
        """(?i)(video\s+(?:generation\s+)?limit|7[- ]?day\s+video|weekly\s+video\s+limit|reached\s+your\s+video|limit\s+(?:pembuatan\s+|generasi\s+)?video|batas\s+(?:pembuatan\s+|generasi\s+)?video|kuota\s+video\s+habis|视频生成.{0,8}(?:限制|上限|用完)|7\s*天.{0,6}视频|비디오\s*생성\s*(?:한도|제한)|7일.{0,6}비디오)""",
    )
    private val REGEX_URL_MEDIA = Regex(
        """(?i)https?://[^\s"'<>)\]]+\.(?:png|jpe?g|webp|gif|mp4|webm|mov)(?:\?[^\s"'<>)\]]*)?""",
    )
    private val REGEX_URL_RELAY = Regex(
        """^(https?://[^#/\s]+(?::\d+)?)/?#k=([A-Za-z0-9+/=_%-]+)$""",
    )

    fun deteksiLimitVideo(teks: String): String? {
        val bersih = teks.trim()
        if (bersih.isEmpty()) return null
        for (baris in bersih.lineSequence()) {
            val t = baris.trim()
            if (t.isNotEmpty() && t.length <= 220 && REGEX_LIMIT_VIDEO.containsMatchIn(t)) {
                return t.take(120)
            }
        }
        val m = REGEX_LIMIT_VIDEO.find(bersih) ?: return null
        val start = (m.range.first - 24).coerceAtLeast(0)
        val end = (m.range.last + 48).coerceAtMost(bersih.length)
        return bersih.substring(start, end).trim().take(120)
    }

    fun ekstrakUrlMediaDariTeks(teks: String): List<String> {
        val hasil = mutableListOf<String>()
        for (m in REGEX_URL_MEDIA.findAll(teks)) {
            val u = m.value.trimEnd(',', '.', ';', ':')
            if (u !in hasil) {
                hasil.add(u)
                if (hasil.size >= 6) break
            }
        }
        return hasil
    }

    fun bangunCsvTrenKuota(daftar: List<BarisTrenKuota>): String {
        val sb = StringBuilder()
        sb.append("tanggal,id_akun,nama_akun,persen_mingguan_sisa,persen_ekstra_sisa,sisa_token,limit_video_aktif\n")
        for (s in daftar) {
            val namaAman = s.namaAkun.replace("\"", "\"\"")
            val tokenAman = s.sisaTokenTeks.replace("\"", "\"\"")
            sb.append(
                "${s.tanggalIso},${s.idAkun},\"$namaAman\",${s.persenMingguan},${s.persenEkstraSisa},\"$tokenAman\",${s.limitVideoAktif}\n",
            )
        }
        return sb.toString()
    }

    fun enkripsiPayloadRelayB64(plaintext: String, kunciB64: String): String {
        val kunci = Base64.getDecoder().decode(kunciB64.trim())
        require(kunci.size == 32) { "Kunci relay harus 32 byte (AES-256)." }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kunci, "AES"), GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val gabungan = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, gabungan, 0, iv.size)
        System.arraycopy(ct, 0, gabungan, iv.size, ct.size)
        return Base64.getEncoder().encodeToString(gabungan)
    }

    fun dekripsiPayloadRelayB64(tokenB64: String, kunciB64: String): String {
        val kunci = Base64.getDecoder().decode(kunciB64.trim())
        require(kunci.size == 32) { "Kunci relay harus 32 byte (AES-256)." }
        val gabungan = Base64.getDecoder().decode(tokenB64.trim())
        require(gabungan.size > 28) { "Payload relay terlalu pendek." }
        val iv = gabungan.copyOfRange(0, 12)
        val ct = gabungan.copyOfRange(12, gabungan.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kunci, "AES"), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    fun uraiUrlPairingRelay(url: String): Pair<String, String>? {
        val bersih = url.trim()
        val m = REGEX_URL_RELAY.find(bersih) ?: return null
        val base = m.groupValues[1].trimEnd('/')
        val kunciRaw = m.groupValues[2]
        val kunci = runCatching { java.net.URLDecoder.decode(kunciRaw, "UTF-8") }.getOrDefault(kunciRaw)
        return base to kunci
    }
}
