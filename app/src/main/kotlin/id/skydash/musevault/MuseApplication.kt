package id.skydash.musevault

import android.app.Application
import id.skydash.musevault.di.WadahAplikasi

class MuseApplication : Application() {
    val wadah: WadahAplikasi by lazy { WadahAplikasi(this) }
}
