package id.skydash.musevault.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import id.skydash.musevault.MainActivity
import id.skydash.musevault.MuseApplication
import id.skydash.musevault.R
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.PemformatKuotaToken
import id.skydash.musevault.domain.model.StatusMisiKantor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WidgetMuseKantorProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        perbaruiAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AKSI_SEGAR_WIDGET) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, WidgetMuseKantorProvider::class.java))
            if (ids.isNotEmpty()) {
                perbaruiAsync(context, mgr, ids)
            }
        }
    }

    private fun perbaruiAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        scope.launch {
            try {
                val views = bangunRemoteViews(appCtx)
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                runCatching { pending.finish() }
            }
        }
    }

    private suspend fun bangunRemoteViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_muse_kantor)
        val app = context.applicationContext as? MuseApplication
        val wadah = app?.wadah

        if (wadah != null) {
            val daftarAkun = (wadah.gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
            val petaRes = wadah.penyimpanResourceMuse.segarkanDariDisk()
            val daftarSkill = wadah.penyimpanSkillKantor.muatDariDisk()
            val misi = wadah.pengelolaKantor.misiAktif.value
                ?: wadah.penyimpanKantor.muatDariDisk().firstOrNull()

            val skillAktif = daftarSkill.count { it.aktif }
            val (statusLabel, warnaStatus) = when (misi?.status) {
                StatusMisiKantor.BERJALAN -> "RAPAT BERJALAN" to R.color.widget_accent
                StatusMisiKantor.SELESAI -> "KEPUTUSAN SIAP" to R.color.widget_ok
                StatusMisiKantor.GAGAL -> "PERLU CEK" to R.color.widget_accent
                StatusMisiKantor.DIBATALKAN -> "DIHENTIKAN" to R.color.widget_text_secondary
                else -> "KANTOR SIAP" to R.color.widget_ok
            }
            views.setTextViewText(R.id.widget_status_pill, statusLabel)
            views.setTextColor(R.id.widget_status_pill, ContextCompat.getColor(context, warnaStatus))

            val teksLangkah = when {
                misi != null && misi.status == StatusMisiKantor.BERJALAN && misi.langkahSekarang.isNotBlank() ->
                    misi.langkahSekarang
                misi != null && misi.judul.isNotBlank() ->
                    "${misi.judul} • ${daftarAkun.size} Akun • $skillAktif Skills Wajib"
                else ->
                    "${daftarAkun.size} Akun Muse • $skillAktif Skills Wajib Aktif"
            }
            views.setTextViewText(R.id.widget_teks_langkah, teksLangkah)

            val slotBaris = listOf(
                Triple(R.id.widget_baris_1, R.id.widget_akun_1_nama, R.id.widget_akun_1_kuota),
                Triple(R.id.widget_baris_2, R.id.widget_akun_2_nama, R.id.widget_akun_2_kuota),
                Triple(R.id.widget_baris_3, R.id.widget_akun_3_nama, R.id.widget_akun_3_kuota),
            )

            slotBaris.forEachIndexed { idx, (idBaris, idNama, idKuota) ->
                val akun = daftarAkun.getOrNull(idx)
                if (akun == null) {
                    views.setViewVisibility(idBaris, View.GONE)
                } else {
                    val res = petaRes[akun.id]
                    val persen = res?.persenKuotaMingguan?.let { "$it%" } ?: "--%"
                    val sisaEkstra = if (res != null) {
                        PemformatKuotaToken.ringkasanTokenEkstra(
                            totalTokenEkstra = res.totalTokenEkstra,
                            sisaTokenEkstra = res.sisaTokenEkstra,
                            infoKuotaEkstra = res.infoKuotaEkstra,
                            persenKuotaEkstra = res.persenKuotaEkstra,
                        )?.sisaTeks?.takeIf { it.isNotBlank() }?.let { " | $it" }.orEmpty()
                    } else {
                        ""
                    }
                    val labelPeran = akun.peranKantor.labelJepang
                    views.setViewVisibility(idBaris, View.VISIBLE)
                    views.setTextViewText(idNama, "$labelPeran ${akun.alias}")
                    views.setTextViewText(idKuota, "$persen$sisaEkstra")
                }
            }

            if (daftarAkun.isEmpty()) {
                views.setViewVisibility(R.id.widget_baris_1, View.VISIBLE)
                views.setTextViewText(R.id.widget_akun_1_nama, "Belum ada akun Muse")
                views.setTextViewText(R.id.widget_akun_1_kuota, "Tambah akun")
            }
        }

        val formatJam = SimpleDateFormat("HH:mm", Locale.getDefault())
        views.setTextViewText(R.id.widget_teks_waktu, "Update ${formatJam.format(Date())}")

        val piKantor = buatPendingIntentTab(context, TAB_KANTOR, 301)
        val piBeranda = buatPendingIntentTab(context, TAB_BERANDA, 302)
        val piSegar = PendingIntent.getBroadcast(
            context,
            303,
            Intent(context, WidgetMuseKantorProvider::class.java).apply {
                action = AKSI_SEGAR_WIDGET
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        views.setOnClickPendingIntent(R.id.widget_btn_kantor, piKantor)
        views.setOnClickPendingIntent(R.id.widget_teks_langkah, piKantor)
        views.setOnClickPendingIntent(R.id.widget_btn_beranda, piBeranda)
        views.setOnClickPendingIntent(R.id.widget_btn_refresh, piSegar)
        return views
    }

    private fun buatPendingIntentTab(
        context: Context,
        tab: String,
        reqCode: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TAB_TUJUAN, tab)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val AKSI_SEGAR_WIDGET = "id.skydash.musevault.AKSI_SEGAR_WIDGET"
        const val EXTRA_TAB_TUJUAN = "extra_tab_tujuan"
        const val TAB_KANTOR = "kantor"
        const val TAB_BERANDA = "beranda"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun perbaruiSemuaWidget(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val mgr = AppWidgetManager.getInstance(appCtx)
                val ids = mgr.getAppWidgetIds(ComponentName(appCtx, WidgetMuseKantorProvider::class.java))
                if (ids.isEmpty()) return
                val intent = Intent(appCtx, WidgetMuseKantorProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
