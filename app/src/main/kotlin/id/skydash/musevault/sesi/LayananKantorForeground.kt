package id.skydash.musevault.sesi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import id.skydash.musevault.MainActivity
import id.skydash.musevault.MuseApplication

/**
 * Foreground service penjaga agar sesi rapat atau delegasi paralel Kantor Muse
 * tetap berjalan meskipun pengguna berpindah aplikasi atau layar redup.
 */
class LayananKantorForeground : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        buatKanalNotifikasi()
        mulaiForegroundAman("Menyiapkan ruang rapat Kantor Muse...")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val teksDariIntent = intent?.getStringExtra(KUNCI_TEKS_STATUS).orEmpty()
        mulaiForegroundAman(teksDariIntent.ifBlank { "Menjalankan koordinasi tim Muse..." })

        when (intent?.action) {
            AKSI_HENTIKAN_KANTOR -> {
                val wadah = (application as MuseApplication).wadah
                wadah.pengelolaKantor.hentikanMisiAktif()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            AKSI_PERBARUI_STATUS -> {
                perbaruiNotifikasi(teksDariIntent.ifBlank { "Menjalankan koordinasi tim Muse..." })
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun mulaiForegroundAman(teksStatus: String) {
        val notif = buatNotifikasi(teksStatus)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(ID_NOTIFIKASI, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID_NOTIFIKASI, notif)
            }
        }
    }

    private fun buatKanalNotifikasi() {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(ID_KANAL) == null) {
            val kanal = NotificationChannel(
                ID_KANAL,
                "Kantor Multi-Akun Muse",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Menampilkan progres diskusi dan delegasi tugas tim Muse."
                setShowBadge(false)
            }
            mgr.createNotificationChannel(kanal)
        }
    }

    private fun perbaruiNotifikasi(teksStatus: String) {
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        mgr.notify(ID_NOTIFIKASI, buatNotifikasi(teksStatus))
    }

    private fun buatNotifikasi(teksStatus: String): Notification {
        val bukaApp = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val hentikan = PendingIntent.getService(
            this,
            11,
            Intent(this, LayananKantorForeground::class.java).apply {
                action = AKSI_HENTIKAN_KANTOR
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return Notification.Builder(this, ID_KANAL)
            .setSmallIcon(android.R.drawable.ic_menu_myplaces)
            .setContentTitle("Kantor Muse Aktif")
            .setContentText(teksStatus)
            .setStyle(Notification.BigTextStyle().bigText(teksStatus))
            .setOngoing(true)
            .setContentIntent(bukaApp)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Hentikan",
                    hentikan,
                ).build(),
            )
            .build()
    }

    companion object {
        private const val ID_KANAL = "kanal_kantor_muse"
        private const val ID_NOTIFIKASI = 4072
        const val AKSI_MULAI_KANTOR = "id.skydash.musevault.AKSI_MULAI_KANTOR"
        const val AKSI_PERBARUI_STATUS = "id.skydash.musevault.AKSI_PERBARUI_STATUS_KANTOR"
        const val AKSI_HENTIKAN_KANTOR = "id.skydash.musevault.AKSI_HENTIKAN_KANTOR"
        const val KUNCI_TEKS_STATUS = "kunci_teks_status_kantor"

        fun mulai(context: Context, statusAwal: String) {
            val intent = Intent(context, LayananKantorForeground::class.java).apply {
                action = AKSI_MULAI_KANTOR
                putExtra(KUNCI_TEKS_STATUS, statusAwal)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun perbarui(context: Context, statusBaru: String) {
            val intent = Intent(context, LayananKantorForeground::class.java).apply {
                action = AKSI_PERBARUI_STATUS
                putExtra(KUNCI_TEKS_STATUS, statusBaru)
            }
            runCatching { context.startService(intent) }
        }

        fun hentikan(context: Context) {
            runCatching {
                context.stopService(Intent(context, LayananKantorForeground::class.java))
            }
        }
    }
}
