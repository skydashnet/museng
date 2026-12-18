package id.skydash.musevault.sesi

import android.app.Activity
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import id.skydash.musevault.core.PemilihMimeWeb
import java.io.File

object PengelolaFileWebAndroid {

    const val BATAS_UNDUHAN_BRIDGE_BYTE = 50L * 1024L * 1024L

    fun buatIntentPemilihFile(params: WebChromeClient.FileChooserParams?): Intent {
        val mime = PemilihMimeWeb.normalisasiMimeFileChooser(params?.acceptTypes)
        val multiPilih = params?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        val konten = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            if (multiPilih) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(konten, "Pilih lampiran")
    }

    fun buatIntentCadanganDokumen(params: WebChromeClient.FileChooserParams?): Intent {
        val mime = PemilihMimeWeb.normalisasiMimeFileChooser(params?.acceptTypes)
        val multiPilih = params?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            if (multiPilih) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun ekstrakUriHasilPilihFile(resultCode: Int, data: Intent?): Array<Uri>? {
        if (resultCode != Activity.RESULT_OK) return null
        if (data != null) {
            val clip = data.clipData
            if (clip != null && clip.itemCount > 0) {
                val daftar = ArrayList<Uri>(clip.itemCount)
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i).uri?.let { daftar.add(it) }
                }
                if (daftar.isNotEmpty()) return daftar.toTypedArray()
            }
            data.data?.let { return arrayOf(it) }
        }
        return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
    }

    fun mulaiUnduhJaringan(
        context: Context,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
    ): String? {
        if (!URLUtil.isNetworkUrl(url)) return null
        val namaFile = bersihkanNamaFile(
            URLUtil.guessFileName(url, contentDisposition, mimeType),
            mimeType,
        )
        val permintaan = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(namaFile)
            setDescription("Mengunduh file dari sesi Muse")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, namaFile)
            if (userAgent.isNotBlank()) {
                addRequestHeader("User-Agent", userAgent)
            }
            val cookie = CookieManager.getInstance().getCookie(url)
            if (!cookie.isNullOrBlank()) {
                addRequestHeader("Cookie", cookie)
            }
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        dm.enqueue(permintaan)
        return namaFile
    }

    fun simpanDataUrlKeDownloads(context: Context, dataUrl: String): String? {
        val koma = dataUrl.indexOf(',')
        if (koma <= 5) return null
        val meta = dataUrl.substring(5, koma)
        val mime = meta.substringBefore(';').ifBlank { "application/octet-stream" }
        val payload = dataUrl.substring(koma + 1)
        val bytes = runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull() ?: return null
        if (bytes.size.toLong() > BATAS_UNDUHAN_BRIDGE_BYTE) return null
        val nama = bersihkanNamaFile("muse-file", mime)
        return if (simpanByteKeDownloads(context, bytes, nama, mime)) nama else null
    }

    fun simpanByteKeDownloads(
        context: Context,
        bytes: ByteArray,
        namaSaran: String,
        mimeType: String,
    ): Boolean {
        val mimeBersih = mimeType.substringBefore(';').ifBlank { "application/octet-stream" }
        val namaAman = bersihkanNamaFile(namaSaran, mimeBersih)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val nilai = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, namaAman)
                put(MediaStore.Downloads.MIME_TYPE, mimeBersih)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, nilai) ?: return false
            val sukses = runCatching {
                resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Stream gagal")
                nilai.clear()
                nilai.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, nilai, null, null)
            }.isSuccess
            if (!sukses) {
                resolver.delete(uri, null, null)
            }
            sukses
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                File(dir, namaAman).writeBytes(bytes)
            }.isSuccess
        }
    }

    fun bersihkanNamaFile(namaMentah: String, mimeType: String?): String {
        val dasar = File(namaMentah).name
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "muse-unduhan" }
        if (dasar.contains('.')) return dasar
        val ext = mimeType?.let {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(it.substringBefore(';'))
        }
        return if (!ext.isNullOrBlank()) "$dasar.$ext" else dasar
    }
}
