package id.skydash.musevault.data.jaringan

import id.skydash.musevault.core.FiturMuse
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KesalahanAplikasi
import id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal
import id.skydash.musevault.domain.model.KonfigurasiWebDav
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

object SinkronWebDavDanGlimmer {
    private fun basicAuth(user: String, pass: String): String? {
        if (user.isBlank()) return null
        val encoded = Base64.getEncoder().encodeToString("${user.trim()}:$pass".toByteArray(Charsets.UTF_8))
        return "Basic $encoded"
    }

    suspend fun webdavUnggah(cfg: KonfigurasiWebDav, bytes: ByteArray): Hasil<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = cfg.urlLengkap()
                require(urlStr.startsWith("https://") || urlStr.startsWith("http://")) {
                    "URL WebDAV harus diawali https:// atau http://"
                }
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "PUT"
                    connectTimeout = 8_000
                    readTimeout = 25_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/octet-stream")
                    basicAuth(cfg.namaPengguna, cfg.kataSandi)?.let {
                        setRequestProperty("Authorization", it)
                    }
                }
                conn.outputStream.use { it.write(bytes) }
                val code = conn.responseCode
                conn.disconnect()
                if (code !in 200..299) {
                    error("WebDAV mengembalikan HTTP $code")
                }
                "Terkirim ke WebDAV (HTTP $code, ${bytes.size} byte)"
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Jaringan(it.message ?: "Gagal unggah WebDAV")) },
            )
        }

    suspend fun webdavUnduh(cfg: KonfigurasiWebDav): Hasil<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = cfg.urlLengkap()
                require(urlStr.startsWith("https://") || urlStr.startsWith("http://")) {
                    "URL WebDAV harus diawali https:// atau http://"
                }
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 25_000
                    basicAuth(cfg.namaPengguna, cfg.kataSandi)?.let {
                        setRequestProperty("Authorization", it)
                    }
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    error("WebDAV mengembalikan HTTP $code")
                }
                val data = conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                if (data.isEmpty()) error("File cadangan di WebDAV kosong.")
                data
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Jaringan(it.message ?: "Gagal unduh WebDAV")) },
            )
        }

    suspend fun ujiEndpointGlimmer(cfg: KonfigurasiGlimmerLokal): Hasil<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = cfg.urlBase.trim().trimEnd('/')
                require(base.startsWith("http://") || base.startsWith("https://")) {
                    "URL endpoint Glimmer harus diawali http:// atau https://"
                }
                val mulai = System.currentTimeMillis()
                val conn = (URL("$base/models").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 8_000
                    if (cfg.apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${cfg.apiKey.trim()}")
                    }
                }
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                if (code !in 200..299) error("Endpoint Glimmer HTTP $code")
                val ms = System.currentTimeMillis() - mulai
                val jml = runCatching { JSONObject(body).optJSONArray("data")?.length() ?: 0 }.getOrDefault(0)
                "Endpoint aktif ($jml model, ${ms} ms)"
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Jaringan(it.message ?: "Glimmer tidak terjangkau")) },
            )
        }

    suspend fun kirimChatGlimmer(cfg: KonfigurasiGlimmerLokal, prompt: String): Hasil<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = cfg.urlBase.trim().trimEnd('/')
                val conn = (URL("$base/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8_000
                    readTimeout = 120_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (cfg.apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${cfg.apiKey.trim()}")
                    }
                }
                val model = cfg.namaModel.trim().ifBlank { "Muse-Glimmer-1.5-30B" }
                val payload = JSONObject().apply {
                    put("model", model)
                    put(
                        "messages",
                        org.json.JSONArray().put(
                            JSONObject().put("role", "user").put("content", prompt),
                        ),
                    )
                    put("temperature", 0.4)
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                if (code !in 200..299) error("Glimmer HTTP $code")
                val teks = JSONObject(body)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
                if (teks.isEmpty()) error("Respons Glimmer kosong")
                teks
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Jaringan(it.message ?: "Gagal panggil Glimmer")) },
            )
        }

    suspend fun kirimPerintahRelayLinux(urlPairing: String, cmd: String, idAkun: String = ""): Hasil<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = FiturMuse.uraiUrlPairingRelay(urlPairing)
                    ?: error("Format URL pairing invalid (contoh: http://192.168.1.5:8787/#k=...).")
                val (base, kunciB64) = parsed
                val payload = JSONObject().put("cmd", cmd).put("idAkun", idAkun).toString()
                val enc = FiturMuse.enkripsiPayloadRelayB64(payload, kunciB64)
                val conn = (URL("$base/api/perintah").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5_000
                    readTimeout = 8_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use {
                    it.write(JSONObject().put("enc", enc).toString().toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                conn.disconnect()
                if (code !in 200..299) error("Relay Linux HTTP $code")
                "Perintah '$cmd' terkirim (E2EE AES-256)"
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Jaringan(it.message ?: "Gagal hubungi Relay Linux")) },
            )
        }

    suspend fun cekStatusRelayLinux(urlPairing: String): Hasil<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = FiturMuse.uraiUrlPairingRelay(urlPairing)
                    ?: error("Format URL pairing invalid.")
                val (base, kunciB64) = parsed
                val conn = (URL("$base/api/status").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 8_000
                }
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                if (code !in 200..299) error("Relay Linux HTTP $code")
                val enc = JSONObject(body).optString("enc")
                val polos = FiturMuse.dekripsiPayloadRelayB64(enc, kunciB64)
                val obj = JSONObject(polos)
                val jml = obj.optJSONArray("daftarAkun")?.length() ?: 0
                val kantor = obj.optString("statusKantor", "Idle")
                "Terhubung ke Linux v${obj.optString("versi", "-")} ($jml akun, Kantor: $kantor)"
            }.fold(
                onSuccess = { Hasil.Sukses(it) },
                onFailure = { Hasil.Gagal(KesalahanAplikasi.Jaringan(it.message ?: "Relay tidak terjangkau")) },
            )
        }
}
