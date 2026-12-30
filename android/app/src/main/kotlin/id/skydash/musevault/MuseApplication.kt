package id.skydash.musevault

import android.app.Application
import android.content.ComponentCallbacks2
import id.skydash.musevault.designsystem.CachePolaMangaController
import id.skydash.musevault.di.WadahAplikasi

class MuseApplication : Application() {
    val wadah: WadahAplikasi by lazy { WadahAplikasi(this) }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            CachePolaMangaController.bersihkanCacheMemori(
                hapusSemua = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
            )
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        CachePolaMangaController.bersihkanCacheMemori(hapusSemua = true)
    }
}
