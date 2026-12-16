package id.skydash.musevault.sesi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import id.skydash.musevault.MainActivity
import id.skydash.musevault.MuseApplication
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.ModeAutoApprove
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground service koordinator untuk menjaga Auto-Approve berjalan di latar belakang
 * meskipun pengguna beralih ke aplikasi lain. Setiap akun dipantau pada slot proses :sesi_N masing-masing.
 */
class LayananPenjagaAutoApprove : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var jobPantau: Job? = null
    private val ikatanAktif = linkedMapOf<String, Pair<Int, ServiceConnection>>()
    private var indeksRotasi = 0
    private var namaNotifTerakhir: List<String>? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        buatKanalNotifikasi()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == AKSI_HENTIKAN) {
            matikanLayanan()
            return START_NOT_STICKY
        }

        val wadah = (application as MuseApplication).wadah
        wadah.penyimpanLogAutoApprove.aturLatarAktif(true)
        _sedangAktif.value = true

        val notifAwal = buatNotifikasi(emptyList())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_NOTIFIKASI, notifAwal, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_NOTIFIKASI, notifAwal)
        }

        mulaiLoopPantau()
        return START_STICKY
    }

    private fun mulaiLoopPantau() {
        if (jobPantau?.isActive == true) return
        jobPantau = scope.launch {
            val wadah = (application as MuseApplication).wadah
            var putaran = 0
            while (true) {
                if (!wadah.penyimpanLogAutoApprove.apakahLatarAktif()) {
                    matikanLayanan()
                    break
                }
                val semua = (wadah.gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
                val kandidat = semua.filter { it.modeAutoApprove != ModeAutoApprove.MATI }
                if (kandidat.isEmpty()) {
                    matikanLayanan()
                    break
                }
                val targetBatch = pilihBatchRotasi(kandidat, indeksRotasi)
                sinkronkanIkatan(targetBatch)
                val namaBatch = targetBatch.map { it.alias }
                if (namaBatch != namaNotifTerakhir) {
                    namaNotifTerakhir = namaBatch
                    perbaruiNotifikasi(namaBatch)
                }
                wadah.penyimpanLogAutoApprove.segarkanDariDisk()
                wadah.penyimpanResourceMuse.segarkanDariDisk()
                putaran++
                if (putaran % 12 == 0 && kandidat.size > MAKS_AKUN_LATAR) {
                    indeksRotasi++
                }
                delay(5_000L)
            }
        }
    }

    private fun pilihBatchRotasi(kandidat: List<AkunMuse>, rotasi: Int): List<AkunMuse> {
        if (kandidat.size <= MAKS_AKUN_LATAR) return kandidat
        val awal = (rotasi * MAKS_AKUN_LATAR) % kandidat.size
        return (0 until MAKS_AKUN_LATAR).map { offset ->
            kandidat[(awal + offset) % kandidat.size]
        }
    }

    private suspend fun sinkronkanIkatan(target: List<AkunMuse>) {
        val wadah = (application as MuseApplication).wadah
        val idDiinginkan = target.map { it.id }.toSet()
        _idAkunDipantau = idDiinginkan

        val dihapus = ikatanAktif.keys.filter { it !in idDiinginkan }
        for (id in dihapus) {
            ikatanAktif.remove(id)?.let { (_, conn) ->
                withContext(Dispatchers.Main) {
                    runCatching { unbindService(conn) }
                }
            }
        }

        for (akun in target) {
            if (ikatanAktif.containsKey(akun.id)) continue
            val hasilSlot = wadah.pelacakProsesSesi.bukaSesiAkun(akun.id)
            if (hasilSlot !is Hasil.Sukses) continue
            val slot = hasilSlot.data
            val conn = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
                override fun onServiceDisconnected(name: ComponentName?) {
                    ikatanAktif.remove(akun.id)
                }
            }
            val intent = Intent(this, wadah.pengelolaSinkronLatar.kelasServiceSlot(slot)).apply {
                action = LayananSesiHeadlessMuse.AKSI_JAGA_AUTO_APPROVE
                putExtra(LayananSesiHeadlessMuse.KUNCI_ID_AKUN, akun.id)
                putExtra(LayananSesiHeadlessMuse.KUNCI_PAKAI_PROXY, akun.proxy.aktif)
            }
            val terikat = runCatching {
                bindService(intent, conn, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
            if (terikat) {
                ikatanAktif[akun.id] = slot to conn
            }
        }
    }

    private fun matikanLayanan() {
        val wadah = (application as MuseApplication).wadah
        wadah.penyimpanLogAutoApprove.aturLatarAktif(false)
        _sedangAktif.value = false
        _idAkunDipantau = emptySet()
        jobPantau?.cancel()
        for ((_, conn) in ikatanAktif.values) {
            runCatching { unbindService(conn) }
        }
        ikatanAktif.clear()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buatKanalNotifikasi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val kanal = NotificationChannel(
                ID_KANAL,
                "Auto-Approve Muse Vault",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Menjaga pemantau Auto-Approve akun Muse tetap aktif di latar belakang"
            }
            nm.createNotificationChannel(kanal)
        }
    }

    private fun perbaruiNotifikasi(daftarNama: List<String>) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(ID_NOTIFIKASI, buatNotifikasi(daftarNama))
    }

    private fun buatNotifikasi(daftarNama: List<String>): Notification {
        val bukaApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val hentikanIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LayananPenjagaAutoApprove::class.java).setAction(AKSI_HENTIKAN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val isi = if (daftarNama.isEmpty()) {
            "Memantau persetujuan tugas akun Muse"
        } else {
            "Memantau: ${daftarNama.joinToString(", ")}"
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, ID_KANAL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Muse Vault - Auto-Approve Aktif")
            .setContentText(isi)
            .setSmallIcon(applicationInfo.icon)
            .setContentIntent(bukaApp)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(null, "Hentikan", hentikanIntent).build(),
            )
            .build()
    }

    override fun onDestroy() {
        _sedangAktif.value = false
        _idAkunDipantau = emptySet()
        jobPantau?.cancel()
        for ((_, conn) in ikatanAktif.values) {
            runCatching { unbindService(conn) }
        }
        ikatanAktif.clear()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val AKSI_MULAI = "id.skydash.musevault.AA_MULAI"
        const val AKSI_HENTIKAN = "id.skydash.musevault.AA_HENTIKAN"
        const val MAKS_AKUN_LATAR = 3
        private const val ID_KANAL = "musevault_auto_approve"
        private const val ID_NOTIFIKASI = 4721

        private val _sedangAktif = MutableStateFlow(false)
        val sedangAktif: StateFlow<Boolean> = _sedangAktif.asStateFlow()

        @Volatile
        private var _idAkunDipantau: Set<String> = emptySet()

        fun sedangBerjalanUntuk(idAkun: String): Boolean = idAkun in _idAkunDipantau

        fun mulai(context: Context) {
            val intent = Intent(context, LayananPenjagaAutoApprove::class.java).setAction(AKSI_MULAI)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun hentikan(context: Context) {
            val intent = Intent(context, LayananPenjagaAutoApprove::class.java).setAction(AKSI_HENTIKAN)
            runCatching {
                context.startService(intent)
            }.onFailure {
                context.stopService(Intent(context, LayananPenjagaAutoApprove::class.java))
            }
        }
    }
}
