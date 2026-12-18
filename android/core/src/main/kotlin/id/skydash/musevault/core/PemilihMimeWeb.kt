package id.skydash.musevault.core

import java.net.URI
import java.util.Locale

object PemilihMimeWeb {
    private val ekstensiGambar = setOf(
        ".png", ".jpg", ".jpeg", ".gif", ".webp", ".bmp", ".heic", ".heif", ".svg", ".avif",
    )
    private val ekstensiVideo = setOf(
        ".mp4", ".mov", ".m4v", ".webm", ".mkv", ".avi", ".3gp",
    )
    private val ekstensiAudio = setOf(
        ".mp3", ".wav", ".m4a", ".ogg", ".aac", ".flac", ".opus",
    )
    private val skemaInternal = setOf("http", "https", "about", "blob", "data", "javascript")

    fun normalisasiMimeFileChooser(acceptTypes: Array<String>?): String {
        if (acceptTypes == null || acceptTypes.isEmpty()) return "*/*"
        val tokenList = acceptTypes
            .flatMap { it.split(",") }
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }

        if (tokenList.isEmpty()) return "*/*"

        var semuaGambar = true
        var semuaVideo = true
        var semuaAudio = true

        for (t in tokenList) {
            if (t == "*/*") return "*/*"
            val adalahGambar = t.startsWith("image/") || t in ekstensiGambar
            val adalahVideo = t.startsWith("video/") || t in ekstensiVideo
            val adalahAudio = t.startsWith("audio/") || t in ekstensiAudio
            if (!adalahGambar) semuaGambar = false
            if (!adalahVideo) semuaVideo = false
            if (!adalahAudio) semuaAudio = false
        }

        return when {
            semuaGambar -> "image/*"
            semuaVideo -> "video/*"
            semuaAudio -> "audio/*"
            else -> "*/*"
        }
    }

    fun apakahSkemaInternal(skema: String?): Boolean {
        if (skema.isNullOrBlank()) return false
        return skema.trim().lowercase(Locale.ROOT) in skemaInternal
    }

    fun apakahOriginMuseDipercaya(urlAtauOrigin: String?): Boolean {
        if (urlAtauOrigin.isNullOrBlank()) return false
        val host = runCatching {
            val uri = URI.create(urlAtauOrigin.trim())
            val skema = uri.scheme?.lowercase(Locale.ROOT)
            if (skema != "https") return false
            uri.host?.lowercase(Locale.ROOT)?.trimEnd('.')
        }.getOrNull() ?: return false

        return host == "muse.ai" ||
            host.endsWith(".muse.ai") ||
            host == "meta.ai" ||
            host.endsWith(".meta.ai")
    }

    /**
     * Memastikan navigasi autentikasi Muse, Meta, dan penyedia OAuth/captcha tetap berada di
     * dalam sesi WebView terisolasi akun, sementara tautan eksternal asing keluar ke browser sistem.
     */
    fun apakahHostDalamAplikasi(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower == "about:blank" || lower.startsWith("blob:") || lower.startsWith("data:")) {
            return true
        }
        val uri = runCatching { URI.create(trimmed) }.getOrNull() ?: return false
        val skema = uri.scheme?.lowercase(Locale.ROOT)
        if (skema != "https" && skema != "http") return false
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        return domainDalamAplikasi.any { domain ->
            host == domain || host.endsWith(".$domain")
        }
    }

    private val domainDalamAplikasi = listOf(
        "muse.ai",
        "meta.ai",
        "meta.com",
        "metaaivm.com",
        "facebook.com",
        "fb.com",
        "instagram.com",
        "google.com",
        "googleusercontent.com",
        "gstatic.com",
        "apple.com",
        "challenges.cloudflare.com",
        "cloudflare.com",
        "hcaptcha.com",
        "recaptcha.net",
    )
}
