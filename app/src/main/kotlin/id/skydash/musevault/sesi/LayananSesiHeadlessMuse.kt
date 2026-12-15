package id.skydash.musevault.sesi

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import id.skydash.musevault.MuseApplication
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PemilihMimeWeb
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.ModePeramban
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Layanan headless per-slot (:sesi_0..:sesi_9) untuk:
 * 1. Menyinkronkan kuota & status auth Muse tanpa harus membuka Activity WebView.
 * 2. Menjaga Auto-Approve berjalan di latar belakang bagi akun yang diaktifkan.
 */
abstract class LayananSesiHeadlessMuse : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val binder = Binder()

    private var webViewHeadless: WebView? = null
    private var idAkunAktif: String? = null
    private var jobSinkron: Job? = null
    private var jobAutoApprove: Job? = null
    private var proxySiap = false

    @Volatile
    private var kuotaTersimpanDiSesiIni = false

    override fun onBind(intent: Intent?): IBinder {
        intent?.let { tanganiIntent(it) }
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            tanganiIntent(intent)
        }
        return START_NOT_STICKY
    }

    private fun tanganiIntent(intent: Intent) {
        val aksi = intent.action ?: return
        if (aksi == AKSI_HENTIKAN) {
            hentikanSemua(stopDiri = true)
            return
        }
        val idAkun = intent.getStringExtra(KUNCI_ID_AKUN)
        if (idAkun.isNullOrBlank()) {
            stopSelf()
            return
        }
        val pakaiProxy = intent.getBooleanExtra(KUNCI_PAKAI_PROXY, false)
        if (pakaiProxy) {
            PembantuWebViewMuse.terapkanLingkunganUsSebelumWebView()
        }
        if (!PembantuWebViewMuse.pastikanDataDirectorySuffix(idAkun)) {
            Log.w(PembantuWebViewMuse.TAG_WEB_DIAG, "Headless slot menolak suffix berbeda untuk $idAkun")
            kirimSiaranSelesaiSinkron(idAkun, false)
            stopSelf()
            return
        }
        idAkunAktif = idAkun

        when (aksi) {
            AKSI_SINKRON_KUOTA -> jalankanSinkronKuota(idAkun)
            AKSI_JAGA_AUTO_APPROVE -> mulaiPantauAutoApprove(idAkun)
        }
    }

    private fun jalankanSinkronKuota(idAkun: String) {
        jobSinkron?.cancel()
        jobSinkron = scope.launch {
            val wadah = (application as MuseApplication).wadah
            val akun = (wadah.gudangAkunLokal.ambilAkun(idAkun) as? Hasil.Sukses)?.data
            if (akun == null) {
                kirimSiaranSelesaiSinkron(idAkun, false)
                hentikanJikaIdle()
                return@launch
            }

            val visual = PenjagaProsesWebView.webViewVisual?.get()
            if (visual != null) {
                visual.evaluateJavascript(
                    """
                    (function() {
                        try {
                            if (typeof window.__museVerifySession === 'function') window.__museVerifySession(true);
                            if (typeof window.__museRefreshBackendQuota === 'function') window.__museRefreshBackendQuota(true);
                            if (typeof window.__museKirimSync === 'function') window.__museKirimSync();
                        } catch (e) {}
                    })();
                    """.trimIndent(),
                    null,
                )
                delay(3_500L)
                kirimSiaranSelesaiSinkron(idAkun, true)
                hentikanJikaIdle()
                return@launch
            }

            kuotaTersimpanDiSesiIni = false
            val siapWebView = siapkanWebViewHeadless(akun)
            if (!siapWebView) {
                kirimSiaranSelesaiSinkron(idAkun, false)
                hentikanJikaIdle()
                return@launch
            }

            val mulai = System.currentTimeMillis()
            while (System.currentTimeMillis() - mulai < BATAS_SINKRON_MS) {
                delay(1_200L)
                val wv = webViewHeadless ?: break
                wv.evaluateJavascript(
                    """
                    (function() {
                        try {
                            if (typeof window.__museVerifySession === 'function') window.__museVerifySession(false);
                            if (!window.__museQuotaDetail && typeof window.__museRefreshBackendQuota === 'function') {
                                window.__museRefreshBackendQuota(false);
                            }
                            if (typeof window.__museKirimSync === 'function') window.__museKirimSync();
                        } catch (e) {}
                    })();
                    """.trimIndent(),
                    null,
                )
                if (kuotaTersimpanDiSesiIni) {
                    delay(500L)
                    break
                }
            }
            kirimSiaranSelesaiSinkron(idAkun, kuotaTersimpanDiSesiIni)
            hentikanJikaIdle()
        }
    }

    private fun mulaiPantauAutoApprove(idAkun: String) {
        if (jobAutoApprove?.isActive == true) return
        jobAutoApprove = scope.launch {
            val wadah = (application as MuseApplication).wadah
            var akun = (wadah.gudangAkunLokal.ambilAkun(idAkun) as? Hasil.Sukses)?.data
            if (akun == null || akun.modeAutoApprove == ModeAutoApprove.MATI) {
                hentikanJikaIdle()
                return@launch
            }
            if (PenjagaProsesWebView.webViewVisual?.get() == null && webViewHeadless == null) {
                if (!siapkanWebViewHeadless(akun)) {
                    stopSelf()
                    return@launch
                }
            }
            while (true) {
                akun = (wadah.gudangAkunLokal.ambilAkun(idAkun) as? Hasil.Sukses)?.data
                if (akun == null || akun.modeAutoApprove == ModeAutoApprove.MATI ||
                    !wadah.penyimpanLogAutoApprove.apakahLatarAktif()
                ) {
                    hentikanSemua(stopDiri = true)
                    break
                }
                val wv = PenjagaProsesWebView.webViewVisual?.get() ?: webViewHeadless
                if (wv != null && PenjagaProsesWebView.webViewVisual?.get() == null) {
                    runCatching {
                        wv.onResume()
                        wv.resumeTimers()
                    }
                    PembantuWebViewMuse.jalankanScanDanKurasAutoApprove(
                        webView = wv,
                        akun = akun,
                        mode = akun.modeAutoApprove,
                        tersembunyi = true,
                        penyimpanLog = wadah.penyimpanLogAutoApprove,
                    )
                }
                delay(5_000L)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun siapkanWebViewHeadless(akun: AkunMuse): Boolean {
        if (webViewHeadless != null) return true
        PembantuWebViewMuse.terapkanCookieImporJikaPerlu(this, akun, null)
        var hasilProxy = false
        val selesaiProxy = kotlinx.coroutines.CompletableDeferred<Boolean>()
        PembantuWebViewMuse.terapkanProxyAkun(akun.proxy) { siap, _, _ ->
            hasilProxy = siap
            if (!selesaiProxy.isCompleted) selesaiProxy.complete(siap)
        }
        proxySiap = selesaiProxy.await()
        if (!proxySiap && akun.proxy.aktif) return false

        val wv = WebView(applicationContext).apply {
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                databaseEnabled = true
                @Suppress("DEPRECATION")
                setGeolocationEnabled(false)
                allowFileAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                mediaPlaybackRequiresUserGesture = false
                userAgentString = if (akun.modePeramban == ModePeramban.MOBILE) {
                    KonstantaMuse.bersihkanUserAgentWebView(WebSettings.getDefaultUserAgent(applicationContext))
                } else {
                    KonstantaMuse.USER_AGENT_DESKTOP
                }
            }

            PembantuWebViewMuse.terapkanSkripDokumenAwalMuse(applicationContext, this, akun.modeAutoApprove)
            if (akun.proxy.aktif) {
                PembantuWebViewMuse.terapkanSkripAntiBocorProxy(this)
            }
            addJavascriptInterface(JembatanHeadless(akun), "MuseUnduhBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    if (PemilihMimeWeb.apakahOriginMuseDipercaya(url)) {
                        view?.evaluateJavascript(PembantuWebViewMuse.SKRIP_EKSTRAK_RESOURCE, null)
                        view?.evaluateJavascript(
                            PembantuWebViewMuse.muatSkripAutoApprove(applicationContext, akun.modeAutoApprove),
                            null,
                        )
                    }
                }

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?,
                ) {
                    if (PembantuWebViewMuse.cocokHostProxy(host, akun.proxy)) {
                        handler?.proceed(akun.proxy.namaPengguna, akun.proxy.kataSandi)
                    } else {
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }
                }

                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    webViewHeadless = null
                    runCatching { view?.destroy() }
                    return true
                }
            }
            measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, 1080, 1920)
            if (akun.proxy.aktif) {
                loadUrl(akun.urlAwal, mapOf("Accept-Language" to "en-US,en;q=0.9"))
            } else {
                loadUrl(akun.urlAwal)
            }
        }
        webViewHeadless = wv
        return hasilProxy || !akun.proxy.aktif
    }

    private fun hentikanJikaIdle() {
        if (jobAutoApprove?.isActive == true) return
        hentikanSemua(stopDiri = true)
    }

    private fun hentikanSemua(stopDiri: Boolean) {
        jobSinkron?.cancel()
        jobAutoApprove?.cancel()
        webViewHeadless?.let { wv ->
            runCatching {
                wv.stopLoading()
                wv.destroy()
            }
        }
        webViewHeadless = null
        if (PenjagaProsesWebView.webViewVisual?.get() == null) {
            PenjagaProsesWebView.jembatanProxyAktif?.hentikan()
            PenjagaProsesWebView.jembatanProxyAktif = null
        }
        if (stopDiri) {
            stopSelf()
        }
    }

    private fun kirimSiaranSelesaiSinkron(idAkun: String, berhasil: Boolean) {
        val siaran = Intent(AKSI_SIARAN_HASIL_SINKRON).apply {
            setPackage(packageName)
            putExtra(KUNCI_ID_AKUN, idAkun)
            putExtra(KUNCI_HASIL_SINKRON, berhasil)
        }
        sendBroadcast(siaran)
    }

    private inner class JembatanHeadless(private val akun: AkunMuse) {
        @JavascriptInterface
        fun simpanDariBase64(namaFile: String, mimeType: String, base64Data: String) = Unit

        @JavascriptInterface
        fun simpanDataMuse(metaJson: String, avatarDataUrl: String) {
            scope.launch(Dispatchers.Main) {
                val urlSekarang = webViewHeadless?.url
                if (!PemilihMimeWeb.apakahOriginMuseDipercaya(urlSekarang)) return@launch
                val wadah = (application as MuseApplication).wadah
                withContext(Dispatchers.IO) {
                    PembantuWebViewMuse.simpanDataMuseDariJs(
                        idAkun = akun.id,
                        metaJson = metaJson,
                        avatarDataUrl = avatarDataUrl,
                        penyimpanResourceMuse = wadah.penyimpanResourceMuse,
                    )
                }
                val parsed = runCatching { org.json.JSONObject(metaJson) }.getOrNull()
                if (parsed != null) {
                    val adaKuota = parsed.optInt("persenKuotaMingguan", -1) in 0..100 ||
                        parsed.optString("labelPlan", "").isNotBlank() ||
                        parsed.optString("statusAuth", "") == "invalid"
                    if (adaKuota) {
                        kuotaTersimpanDiSesiIni = true
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        hentikanSemua(stopDiri = false)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val AKSI_SINKRON_KUOTA = "id.skydash.musevault.AKSI_SINKRON_KUOTA"
        const val AKSI_JAGA_AUTO_APPROVE = "id.skydash.musevault.AKSI_JAGA_AUTO_APPROVE"
        const val AKSI_HENTIKAN = "id.skydash.musevault.AKSI_HENTIKAN_HEADLESS"
        const val AKSI_SIARAN_HASIL_SINKRON = "id.skydash.musevault.SIARAN_HASIL_SINKRON"
        const val KUNCI_ID_AKUN = "kunci_id_akun"
        const val KUNCI_PAKAI_PROXY = "kunci_pakai_proxy"
        const val KUNCI_HASIL_SINKRON = "kunci_hasil_sinkron"
        private const val BATAS_SINKRON_MS = 14_000L
    }
}
