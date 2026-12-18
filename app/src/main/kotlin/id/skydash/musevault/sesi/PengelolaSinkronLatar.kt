package id.skydash.musevault.sesi

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.data.penyimpanan.GudangAkunLokal
import id.skydash.musevault.data.sesi.PelacakProsesSesi
import id.skydash.musevault.data.telemetri.PenyimpanLogAutoApprove
import id.skydash.musevault.data.telemetri.PenyimpanResourceMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.widget.WidgetMuseKantorProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Mengoordinasikan pembacaan kuota latar belakang per akun lewat service slot (:sesi_0..:sesi_9)
 * tanpa membuka UI Activity WebView. Setiap akun tetap memakai direktori data dan proxy masing-masing.
 */
class PengelolaSinkronLatar(
    private val context: Context,
    private val gudangAkunLokal: GudangAkunLokal,
    private val pelacakProsesSesi: PelacakProsesSesi,
    private val penyimpanResourceMuse: PenyimpanResourceMuse,
    private val penyimpanLogAutoApprove: PenyimpanLogAutoApprove,
) {
    private val mutexSinkron = Mutex()
    private val _sedangSinkronSemua = MutableStateFlow(false)
    val sedangSinkronSemua: StateFlow<Boolean> = _sedangSinkronSemua.asStateFlow()

    fun kelasServiceSlot(indeksSlot: Int): Class<out LayananSesiHeadlessMuse> = when (indeksSlot) {
        0 -> SesiSyncSlot0Service::class.java
        1 -> SesiSyncSlot1Service::class.java
        2 -> SesiSyncSlot2Service::class.java
        3 -> SesiSyncSlot3Service::class.java
        4 -> SesiSyncSlot4Service::class.java
        5 -> SesiSyncSlot5Service::class.java
        6 -> SesiSyncSlot6Service::class.java
        7 -> SesiSyncSlot7Service::class.java
        8 -> SesiSyncSlot8Service::class.java
        else -> SesiSyncSlot9Service::class.java
    }

    suspend fun sinkronkanSemuaKuotaTanpaBuka(): Pair<Int, Int> = mutexSinkron.withLock {
        _sedangSinkronSemua.value = true
        try {
            val hasilSemua = gudangAkunLokal.ambilSemuaAkun()
            val semuaAkun = (hasilSemua as? Hasil.Sukses)?.data.orEmpty()
            val resourceTersimpan = penyimpanResourceMuse.segarkanDariDisk()
            val sesiSebelum = pelacakProsesSesi.segarkanStatusProses()

            val targetAkun = semuaAkun.filter { akun ->
                akunPunyaSesiAtauCookie(akun, resourceTersimpan.containsKey(akun.id), sesiSebelum.containsKey(akun.id))
            }
            if (targetAkun.isEmpty()) return 0 to 0

            val tungguMap = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
            val penerima = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val id = intent?.getStringExtra(LayananSesiHeadlessMuse.KUNCI_ID_AKUN) ?: return
                    val ok = intent.getBooleanExtra(LayananSesiHeadlessMuse.KUNCI_HASIL_SINKRON, false)
                    tungguMap[id]?.complete(ok)
                }
            }

            ContextCompat.registerReceiver(
                context,
                penerima,
                IntentFilter(LayananSesiHeadlessMuse.AKSI_SIARAN_HASIL_SINKRON),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )

            try {
                val pengaturKonkurensi = Semaphore(MAKS_KONKUREN_SINKRON)
                val hasilList = coroutineScope {
                    targetAkun.map { akun ->
                        async {
                            pengaturKonkurensi.withPermit {
                                val sudahTerbukaSebelumnya = sesiSebelum.containsKey(akun.id)
                                val ok = sinkronSatuAkun(akun, tungguMap)
                                penyimpanResourceMuse.segarkanDariDisk()
                                val dipantauAutoApprove = penyimpanLogAutoApprove.apakahAkunDipantau(akun.id) ||
                                    LayananPenjagaAutoApprove.sedangBerjalanUntuk(akun.id)
                                if (!sudahTerbukaSebelumnya && !dipantauAutoApprove) {
                                    pelacakProsesSesi.tidurkanSesiAkun(akun.id)
                                }
                                ok
                            }
                        }
                    }.awaitAll()
                }
                val sukses = hasilList.count { it }
                return sukses to targetAkun.size
            } finally {
                runCatching { context.unregisterReceiver(penerima) }
                pelacakProsesSesi.segarkanStatusProses()
                penyimpanResourceMuse.segarkanDariDisk()
                penyimpanLogAutoApprove.segarkanDariDisk()
                WidgetMuseKantorProvider.perbaruiSemuaWidget(context)
            }
        } finally {
            _sedangSinkronSemua.value = false
        }
    }

    private suspend fun sinkronSatuAkun(
        akun: AkunMuse,
        tungguMap: ConcurrentHashMap<String, CompletableDeferred<Boolean>>,
    ): Boolean {
        val hasilSlot = pelacakProsesSesi.bukaSesiAkun(akun.id)
        if (hasilSlot !is Hasil.Sukses) return false
        val indeksSlot = hasilSlot.data
        val selesaiSignal = CompletableDeferred<Boolean>()
        tungguMap[akun.id] = selesaiSignal

        val koneksi = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
            override fun onServiceDisconnected(name: ComponentName?) {
                if (!selesaiSignal.isCompleted) selesaiSignal.complete(false)
            }
        }

        val intent = Intent(context, kelasServiceSlot(indeksSlot)).apply {
            action = LayananSesiHeadlessMuse.AKSI_SINKRON_KUOTA
            putExtra(LayananSesiHeadlessMuse.KUNCI_ID_AKUN, akun.id)
            putExtra(LayananSesiHeadlessMuse.KUNCI_PAKAI_PROXY, akun.proxy.aktif)
        }

        val terikat = withContext(Dispatchers.Main) {
            runCatching {
                context.bindService(intent, koneksi, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
        }
        if (!terikat) {
            tungguMap.remove(akun.id)
            return false
        }

        val berhasil = try {
            withTimeoutOrNull(BATAS_TUNGGU_SINKRON_MS) {
                selesaiSignal.await()
            } ?: false
        } finally {
            tungguMap.remove(akun.id)
            withContext(Dispatchers.Main) {
                runCatching { context.unbindService(koneksi) }
            }
        }
        return berhasil
    }

    private fun akunPunyaSesiAtauCookie(
        akun: AkunMuse,
        punyaMetaTersimpan: Boolean,
        sedangAktifDiSlot: Boolean,
    ): Boolean {
        if (akun.cookieSesiMentah.isNotBlank() || punyaMetaTersimpan || sedangAktifDiSlot) return true
        val suffix = KonstantaMuse.buatSuffixDirektori(akun.id)
        val dirWebView = File(context.dataDir, "app_webview_$suffix")
        return dirWebView.exists() && dirWebView.listFiles()?.isNotEmpty() == true
    }

    companion object {
        private const val MAKS_KONKUREN_SINKRON = 2
        private const val BATAS_TUNGGU_SINKRON_MS = 16_000L
    }
}
