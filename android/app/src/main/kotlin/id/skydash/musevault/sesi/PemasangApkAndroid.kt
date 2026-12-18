package id.skydash.musevault.sesi

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

object PemasangApkAndroid {

    fun apakahIzinPasangAktif(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun bukaPengaturanIzinPasang(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun pasangDariBerkas(context: Context, pathBerkasApk: String): Boolean {
        val berkas = File(pathBerkasApk)
        if (!berkas.exists()) return false

        val uriApk = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            berkas,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriApk, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}
