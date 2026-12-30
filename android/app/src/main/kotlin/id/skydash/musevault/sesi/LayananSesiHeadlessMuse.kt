package id.skydash.musevault.sesi

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.PowerManager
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
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Layanan headless per-slot (:sesi_0..:sesi_9) untuk:
 * 1. Menyinkronkan kuota & status auth Muse tanpa harus membuka Activity WebView.
 * 2. Menjaga Auto-Approve berjalan di latar belakang bagi akun yang diaktifkan.
 */
abstract class LayananSesiHeadlessMuse : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val permintaanChatAktif = ConcurrentHashMap<String, (Boolean, String, String) -> Unit>()
    private val messenger = Messenger(
        Handler(Looper.getMainLooper()) { msg ->
            if (msg.what == MSG_KIRIM_CHAT_KANTOR) {
                tanganiBundleChatKantor(msg.data)
            }
            true
        },
    )

    private var webViewHeadless: WebView? = null
    private var idAkunAktif: String? = null
    private var jobSinkron: Job? = null
    private var jobChatKantor: Job? = null
    private var jobAutoApprove: Job? = null
    private var proxySiap = false

    @Volatile
    private var kuotaTersimpanDiSesiIni = false

    override fun onBind(intent: Intent?): IBinder {
        intent?.let { tanganiIntent(it) }
        return messenger.binder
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
        if (!PembantuWebViewMuse.pastikanDataDirectorySuffix(applicationContext, idAkun)) {
            Log.w(PembantuWebViewMuse.TAG_WEB_DIAG, "Headless slot menolak suffix berbeda untuk $idAkun")
            kirimSiaranSelesaiSinkron(idAkun, false)
            stopSelf()
            return
        }
        idAkunAktif = idAkun

        when (aksi) {
            AKSI_SINKRON_KUOTA -> jalankanSinkronKuota(idAkun)
            AKSI_JAGA_AUTO_APPROVE -> mulaiPantauAutoApprove(idAkun)
            AKSI_KIRIM_CHAT_KANTOR -> tanganiBundleChatKantor(intent.extras)
        }
    }

    private fun tanganiBundleChatKantor(data: Bundle?) {
        if (data == null) return
        val idAkun = data.getString(KUNCI_ID_AKUN).orEmpty()
        val reqId = data.getString(KUNCI_PERMINTAAN_ID).orEmpty()
        val prompt = data.getString(KUNCI_PROMPT_CHAT).orEmpty()
        val pakaiProxy = data.getBoolean(KUNCI_PAKAI_PROXY, false)
        if (idAkun.isBlank() || reqId.isBlank() || prompt.isBlank()) return
        if (pakaiProxy) {
            PembantuWebViewMuse.terapkanLingkunganUsSebelumWebView()
        }
        if (!PembantuWebViewMuse.pastikanDataDirectorySuffix(applicationContext, idAkun)) {
            kirimSiaranHasilChatKantor(reqId, idAkun, false, "", "Slot proses sedang dipakai akun lain.")
            return
        }
        idAkunAktif = idAkun
        jalankanChatKantor(idAkun, reqId, prompt)
    }

    private fun jalankanChatKantor(
        idAkun: String,
        reqId: String,
        prompt: String,
    ) {
        jobChatKantor?.cancel()
        jobChatKantor = scope.launch {
            val wadah = (application as MuseApplication).wadah
            val akun = (wadah.gudangAkunLokal.ambilAkun(idAkun) as? Hasil.Sukses)?.data
            if (akun == null) {
                kirimSiaranHasilChatKantor(reqId, idAkun, false, "", "Akun tidak ditemukan di brankas.")
                return@launch
            }

            PenjagaProsesWebView.layananHeadlessAktif = true
            PenjagaProsesWebView.pendengarChatKantor = { cbReqId, ok, teks, galat ->
                permintaanChatAktif.remove(cbReqId)?.invoke(ok, teks, galat)
            }

            val visual = PenjagaProsesWebView.webViewVisual?.get()
            val wv = if (visual != null) {
                visual
            } else {
                val siap = siapkanWebViewHeadless(akun)
                if (!siap || webViewHeadless == null) {
                    kirimSiaranHasilChatKantor(reqId, idAkun, false, "", "Gagal menyiapkan WebView atau proxy akun.")
                    return@launch
                }
                webViewHeadless!!
            }

            runCatching {
                wv.onResume()
                wv.resumeTimers()
            }

            // Tunggu halaman Muse selesai dimuat penuh sebelum menyuntikkan Driver Chat.
            val batasMuat = System.currentTimeMillis() + 25_000L
            while (System.currentTimeMillis() < batasMuat) {
                val url = wv.url
                if (PemilihMimeWeb.apakahOriginMuseDipercaya(url) && wv.progress >= 100) {
                    delay(1_200L)
                    break
                }
                delay(500L)
            }

            if (!PemilihMimeWeb.apakahOriginMuseDipercaya(wv.url)) {
                kirimSiaranHasilChatKantor(
                    reqId,
                    idAkun,
                    false,
                    "",
                    "Halaman Muse tidak terbuka (url: ${wv.url.orEmpty().take(64)}).",
                )
                return@launch
            }

            val hasilDeferred = kotlinx.coroutines.CompletableDeferred<Triple<Boolean, String, String>>()
            permintaanChatAktif[reqId] = { ok, teks, galat ->
                if (!hasilDeferred.isCompleted) {
                    hasilDeferred.complete(Triple(ok, teks, galat))
                }
            }

            val autoApprove = akun.modeAutoApprove != ModeAutoApprove.MATI
            wv.evaluateJavascript(PembantuWebViewMuse.SKRIP_DRIVER_CHAT_MUSE, null)
            if (autoApprove) {
                wv.evaluateJavascript(
                    PembantuWebViewMuse.muatSkripAutoApprove(applicationContext, akun.modeAutoApprove),
                    null,
                )
            }
            val perintahJs = """
                (function() {
                    if (typeof window.__museKantorKirimDanPantau === 'function') {
                        window.__museKantorKirimDanPantau(
                            ${JSONObject.quote(reqId)},
                            ${JSONObject.quote(prompt)},
                            $autoApprove
                        );
                    } else if (window.MuseUnduhBridge && typeof window.MuseUnduhBridge.hasilChatKantor === 'function') {
                        window.MuseUnduhBridge.hasilChatKantor(${JSONObject.quote(reqId)}, false, '', 'Driver chat belum siap.');
                    }
                })();
            """.trimIndent()
            wv.evaluateJavascript(perintahJs, null)

            val hasil = withTimeoutOrNull(BATAS_CHAT_KANTOR_MS) {
                hasilDeferred.await()
            } ?: run {
                permintaanChatAktif.remove(reqId)
                Triple(false, "", "Timeout menunggu respons Muse (190 detik).")
            }

            kirimSiaranHasilChatKantor(reqId, idAkun, hasil.first, hasil.second, hasil.third)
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
        PenjagaProsesWebView.layananHeadlessAktif = true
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
                val powerMgr = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val layarAktif = powerMgr?.isInteractive ?: true
                val wv = PenjagaProsesWebView.webViewVisual?.get() ?: webViewHeadless
                if (wv != null && PenjagaProsesWebView.webViewVisual?.get() == null) {
                    if (layarAktif) {
                        runCatching {
                            wv.onResume()
                            wv.resumeTimers()
                        }
                    }
                    PembantuWebViewMuse.jalankanScanDanKurasAutoApprove(
                        webView = wv,
                        akun = akun,
                        mode = akun.modeAutoApprove,
                        tersembunyi = true,
                        penyimpanLog = wadah.penyimpanLogAutoApprove,
                    )
                }
                delay(if (layarAktif) 15_000L else 45_000L)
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

        val wv = runCatching {
            WebView(applicationContext).apply {
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    setSupportZoom(false)
                    @Suppress("DEPRECATION")
                    saveFormData = false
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
                // Gunakan resolusi virtual kompak agar framebuffer headless jauh lebih hemat RAM
                measure(
                    View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
                )
                layout(0, 0, 540, 960)
                if (akun.proxy.aktif) {
                    loadUrl(akun.urlAwal, mapOf("Accept-Language" to "en-US,en;q=0.9"))
                } else {
                    loadUrl(akun.urlAwal)
                }
            }
        }.getOrElse { galat ->
            Log.w(PembantuWebViewMuse.TAG_WEB_DIAG, "Gagal inisialisasi WebView headless ${akun.id}: ${galat.message}")
            webViewHeadless = null
            PenjagaProsesWebView.layananHeadlessAktif = false
            return false
        }
        webViewHeadless = wv
        return hasilProxy || !akun.proxy.aktif
    }

    private fun hentikanJikaIdle() {
        if (jobAutoApprove?.isActive == true || jobChatKantor?.isActive == true) return
        hentikanSemua(stopDiri = true)
    }

    private fun hentikanSemua(stopDiri: Boolean) {
        jobSinkron?.cancel()
        jobChatKantor?.cancel()
        jobAutoApprove?.cancel()
        PenjagaProsesWebView.layananHeadlessAktif = false
        permintaanChatAktif.clear()
        PenjagaProsesWebView.pendengarChatKantor = null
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

    private fun kirimSiaranHasilChatKantor(
        reqId: String,
        idAkun: String,
        sukses: Boolean,
        teks: String,
        galat: String,
    ) {
        val siaran = Intent(AKSI_SIARAN_HASIL_CHAT_KANTOR).apply {
            setPackage(packageName)
            putExtra(KUNCI_PERMINTAAN_ID, reqId)
            putExtra(KUNCI_ID_AKUN, idAkun)
            putExtra(KUNCI_SUKSES_CHAT, sukses)
            putExtra(KUNCI_HASIL_CHAT, teks)
            putExtra(KUNCI_GALAT_CHAT, galat)
        }
        sendBroadcast(siaran)
    }

    private inner class JembatanHeadless(private val akun: AkunMuse) {
        @JavascriptInterface
        fun simpanDariBase64(namaFile: String, mimeType: String, base64Data: String) = Unit

        @JavascriptInterface
        fun hasilChatKantor(requestId: String, sukses: Boolean, teks: String, galat: String) {
            scope.launch(Dispatchers.Main) {
                val urlSekarang = webViewHeadless?.url
                if (!PemilihMimeWeb.apakahOriginMuseDipercaya(urlSekarang)) return@launch
                PenjagaProsesWebView.pendengarChatKantor?.invoke(requestId, sukses, teks, galat)
            }
        }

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

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            runCatching {
                webViewHeadless?.clearCache(false)
                if (jobChatKantor?.isActive != true) {
                    webViewHeadless?.freeMemory()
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
        const val AKSI_KIRIM_CHAT_KANTOR = "id.skydash.musevault.AKSI_KIRIM_CHAT_KANTOR"
        const val AKSI_HENTIKAN = "id.skydash.musevault.AKSI_HENTIKAN_HEADLESS"
        const val AKSI_SIARAN_HASIL_SINKRON = "id.skydash.musevault.SIARAN_HASIL_SINKRON"
        const val AKSI_SIARAN_HASIL_CHAT_KANTOR = "id.skydash.musevault.SIARAN_HASIL_CHAT_KANTOR"
        const val MSG_KIRIM_CHAT_KANTOR = 101
        const val KUNCI_ID_AKUN = "kunci_id_akun"
        const val KUNCI_PAKAI_PROXY = "kunci_pakai_proxy"
        const val KUNCI_HASIL_SINKRON = "kunci_hasil_sinkron"
        const val KUNCI_PERMINTAAN_ID = "kunci_permintaan_id"
        const val KUNCI_PROMPT_CHAT = "kunci_prompt_chat"
        const val KUNCI_SUKSES_CHAT = "kunci_sukses_chat"
        const val KUNCI_HASIL_CHAT = "kunci_hasil_chat"
        const val KUNCI_GALAT_CHAT = "kunci_galat_chat"
        private const val BATAS_SINKRON_MS = 14_000L
        private const val BATAS_CHAT_KANTOR_MS = 190_000L
    }
}
