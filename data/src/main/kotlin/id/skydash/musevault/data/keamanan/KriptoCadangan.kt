package id.skydash.musevault.data.keamanan

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class AmplopCadanganDto(
    val format: String = "MUSEVAULT_BAK_V1",
    val saltBase64: String,
    val ivBase64: String,
    val payloadBase64: String,
)

object KriptoCadangan {
    private val json = Json { ignoreUnknownKeys = true }
    private val acak = SecureRandom()

    fun enkripsiPayload(teksJson: String, kataSandi: String): ByteArray {
        val salt = ByteArray(16).also { acak.nextBytes(it) }
        val kunci = turunkanKunciAes(kataSandi, salt)
        val iv = ByteArray(12).also { acak.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, kunci, GCMParameterSpec(128, iv))
        val hasil = cipher.doFinal(teksJson.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        val amplop = AmplopCadanganDto(
            saltBase64 = encoder.encodeToString(salt),
            ivBase64 = encoder.encodeToString(iv),
            payloadBase64 = encoder.encodeToString(hasil),
        )
        return json.encodeToString(amplop).toByteArray(Charsets.UTF_8)
    }

    fun dekripsiPayload(data: ByteArray, kataSandi: String): String {
        val teks = String(data, Charsets.UTF_8)
        val amplop = json.decodeFromString<AmplopCadanganDto>(teks)
        require(amplop.format == "MUSEVAULT_BAK_V1") { "Format file cadangan tidak dikenali." }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(amplop.saltBase64)
        val iv = decoder.decode(amplop.ivBase64)
        val payload = decoder.decode(amplop.payloadBase64)
        val kunci = turunkanKunciAes(kataSandi, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, kunci, GCMParameterSpec(128, iv))
        val polos = cipher.doFinal(payload)
        return String(polos, Charsets.UTF_8)
    }

    fun buatSaltPin(): String {
        val bytes = ByteArray(16).also { acak.nextBytes(it) }
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hitungHashPin(pin: String, saltBase64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val gabungan = "$saltBase64:$pin".toByteArray(Charsets.UTF_8)
        return Base64.getEncoder().encodeToString(digest.digest(gabungan))
    }

    private fun turunkanKunciAes(kataSandi: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(kataSandi.toCharArray(), salt, 120_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
