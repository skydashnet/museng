package id.skydash.musevault.sesi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.skydash.musevault.data.telemetri.PenyimpanLogAutoApprove

class PenjagaAutoApproveReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != AKSI_BANGUNKAN_AUTO_APPROVE &&
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val appContext = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                if (PenyimpanLogAutoApprove(appContext).apakahLatarAktif()) {
                    runCatching {
                        LayananPenjagaAutoApprove.mulai(appContext)
                    }
                }
            } finally {
                runCatching { pending.finish() }
            }
        }.start()
    }

    companion object {
        const val AKSI_BANGUNKAN_AUTO_APPROVE = "id.skydash.musevault.BANGUNKAN_AA"
    }
}
