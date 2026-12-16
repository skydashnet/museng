package id.skydash.musevault.sesi

import android.content.Context
import android.os.LocaleList
import android.system.Os
import android.util.Base64
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PemilihMimeWeb
import id.skydash.musevault.core.PenguraiCookieSesi
import id.skydash.musevault.data.jaringan.JembatanProxyLokal
import id.skydash.musevault.data.telemetri.PenyimpanLogAutoApprove
import id.skydash.musevault.data.telemetri.PenyimpanResourceMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.CatatanAutoApprove
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModeAutoApprove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.lang.ref.WeakReference
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executor
import kotlin.coroutines.resume

object PenjagaProsesWebView {
    var idAkunTerpasang: String? = null
    var webViewVisual: WeakReference<WebView>? = null
    var jembatanProxyAktif: JembatanProxyLokal? = null
}

object PembantuWebViewMuse {

    const val TAG_WEB_DIAG = "MuseWebDiag"
    const val TAG_PROXY_DIAG = "MuseProxy"
    private const val ZONA_WAKTU_US = "America/New_York"

    val ORIGIN_MUSE_WEBVIEW = setOf(
        "https://muse.ai",
        "https://*.muse.ai",
    )

    val ORIGIN_ANTI_BOCOR = setOf(
        "https://muse.ai",
        "https://*.muse.ai",
        "https://*.metaaivm.com",
        "https://meta.com",
        "https://*.meta.com",
        "https://facebook.com",
        "https://*.facebook.com",
        "https://accounts.google.com",
        "https://*.google.com",
    )

    @Volatile
    private var templateAutoApproveCache: String? = null

    fun terapkanLingkunganUsSebelumWebView() {
        Locale.setDefault(Locale.US)
        LocaleList.setDefault(LocaleList(Locale.US))
        TimeZone.setDefault(TimeZone.getTimeZone(ZONA_WAKTU_US))
        runCatching { Os.setenv("TZ", ZONA_WAKTU_US, true) }
    }

    fun pastikanDataDirectorySuffix(idAkun: String): Boolean {
        val terpasang = PenjagaProsesWebView.idAkunTerpasang
        if (terpasang == null) {
            WebView.setDataDirectorySuffix(KonstantaMuse.buatSuffixDirektori(idAkun))
            PenjagaProsesWebView.idAkunTerpasang = idAkun
            return true
        }
        return terpasang == idAkun
    }

    fun berkasPenandaCookieSync(context: Context, idAkun: String): File {
        val dir = File(context.filesDir, "brankas").apply { mkdirs() }
        val suffix = KonstantaMuse.buatSuffixDirektori(idAkun)
        return File(dir, "cookie_sync_$suffix.txt")
    }

    fun bacaVersiCookieTerpasang(context: Context, idAkun: String): Long {
        val berkas = berkasPenandaCookieSync(context, idAkun)
        if (!berkas.exists()) return 0L
        return runCatching { berkas.readText().trim().toLongOrNull() ?: 0L }.getOrDefault(0L)
    }

    fun simpanVersiCookieTerpasang(context: Context, idAkun: String, versi: Long) {
        runCatching {
            berkasPenandaCookieSync(context, idAkun).writeText(versi.toString())
        }
    }

    fun hapusPenandaCookieSync(context: Context, idAkun: String) {
        runCatching { berkasPenandaCookieSync(context, idAkun).delete() }
    }

    suspend fun terapkanCookieImporJikaPerlu(
        context: Context,
        akun: AkunMuse,
        webViewSaatIni: WebView? = null,
    ): Pair<Int, Boolean> {
        if (akun.cookieSesiMentah.isBlank() || akun.cookieSesiVersi <= 0L) return 0 to false
        val versiTerpasang = withContext(Dispatchers.IO) { bacaVersiCookieTerpasang(context, akun.id) }
        val cookieSudahAda = withContext(Dispatchers.Main) {
            val mgr = CookieManager.getInstance()
            mgr.setAcceptCookie(true)
            !mgr.getCookie(akun.urlAwal).isNullOrBlank() || !mgr.getCookie("https://muse.ai").isNullOrBlank()
        }
        val perluImporBaru = akun.cookieSesiVersi > versiTerpasang
        if (!perluImporBaru && cookieSudahAda) return 0 to false

        val daftarSemua = PenguraiCookieSesi.urai(akun.cookieSesiMentah, akun.urlAwal)
        if (daftarSemua.isEmpty()) return 0 to false
        val daftarCookie = daftarSemua.filterNot { PenguraiCookieSesi.apakahKedaluwarsa(it) }
        if (daftarCookie.isEmpty()) return 0 to true

        val cm = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<CookieManager> { lanjut ->
                val mgr = CookieManager.getInstance()
                mgr.setAcceptCookie(true)
                if (perluImporBaru) {
                    WebStorage.getInstance().deleteAllData()
                    webViewSaatIni?.clearCache(true)
                    mgr.removeAllCookies {
                        if (lanjut.isActive) lanjut.resume(mgr)
                    }
                } else {
                    if (lanjut.isActive) lanjut.resume(mgr)
                }
            }
        }

        var suksesHitung = 0
        for (entri in daftarCookie) {
            val headerUtama = PenguraiCookieSesi.buatHeaderSetCookie(entri)
            var diterima = setSatuCookieAsync(cm, entri.urlOrigin, headerUtama)
            if (!diterima) {
                val headerFallback = PenguraiCookieSesi.buatHeaderSetCookie(entri.copy(sameSite = null))
                diterima = setSatuCookieAsync(cm, entri.urlOrigin, headerFallback)
                Log.w(TAG_WEB_DIAG, "Retry cookie ${entri.nama} tanpa SameSite: ok=$diterima")
            }
            if (diterima) suksesHitung++ else Log.w(TAG_WEB_DIAG, "Cookie ditolak CookieManager: ${entri.nama}")
        }

        withContext(Dispatchers.Main) {
            cm.flush()
            if (suksesHitung > 0) {
                withContext(Dispatchers.IO) { simpanVersiCookieTerpasang(context, akun.id, akun.cookieSesiVersi) }
            }
            val ringkasanKeys = cm.getCookie("https://muse.ai")
                ?.split(";")
                ?.mapNotNull { seg ->
                    val eq = seg.indexOf('=')
                    if (eq > 0) "${seg.substring(0, eq).trim()}(${seg.length - eq - 1})" else null
                }
                ?.joinToString(", ")
                .orEmpty()
            Log.w(TAG_WEB_DIAG, "Impor cookie v${akun.cookieSesiVersi}: $suksesHitung/${daftarCookie.size} sukses | muse.ai=[$ringkasanKeys]")
        }
        return suksesHitung to false
    }

    private suspend fun setSatuCookieAsync(
        cm: CookieManager,
        url: String,
        header: String,
    ): Boolean = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { lanjut ->
            cm.setCookie(url, header) { ok ->
                if (lanjut.isActive) lanjut.resume(ok)
            }
        }
    }

    fun muatSkripAutoApprove(context: Context, mode: ModeAutoApprove): String {
        val template = templateAutoApproveCache ?: synchronized(this) {
            templateAutoApproveCache ?: context.assets.open("auto-approve.js")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
                .also { templateAutoApproveCache = it }
        }
        val aktif = mode != ModeAutoApprove.MATI
        val penuh = mode == ModeAutoApprove.PENUH
        return template
            .replace("__MUSE_AUTO_APPROVE_INITIAL__", if (aktif) "true" else "false")
            .replace("__MUSE_AUTO_APPROVE_FULL__", if (aktif && penuh) "true" else "false")
    }

    fun terapkanSkripDokumenAwalMuse(context: Context, webView: WebView, modeAutoApprove: ModeAutoApprove) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, SKRIP_DOKUMEN_AWAL_MUSE, ORIGIN_MUSE_WEBVIEW)
                WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    muatSkripAutoApprove(context, modeAutoApprove),
                    ORIGIN_MUSE_WEBVIEW,
                )
            }
        }
    }

    fun terapkanSkripAntiBocorProxy(webView: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, SKRIP_LINGKUNGAN_PROXY, ORIGIN_ANTI_BOCOR)
            }
        }
    }

    fun cocokHostProxy(hostRequest: String?, proxy: KonfigurasiProxy): Boolean {
        if (!proxy.aktif || proxy.jenis != JenisProxy.HTTP || proxy.namaPengguna.isBlank()) {
            return false
        }
        val bersih = hostRequest?.trim().orEmpty()
        if (bersih.isEmpty()) return false
        return bersih.equals(proxy.host, ignoreCase = true) ||
            bersih.equals("${proxy.host}:${proxy.port}", ignoreCase = true)
    }

    suspend fun terapkanProxyAkun(
        proxy: KonfigurasiProxy,
        selesai: (Boolean, String?, Boolean) -> Unit,
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            withContext(Dispatchers.Main) {
                selesai(true, if (proxy.aktif) "Proxy tidak didukung sistem" else null, false)
            }
            return
        }

        PenjagaProsesWebView.jembatanProxyAktif?.hentikan()
        PenjagaProsesWebView.jembatanProxyAktif = null

        val portRelay = if (proxy.aktif) {
            terapkanLingkunganUsSebelumWebView()
            withContext(Dispatchers.IO) {
                val relay = JembatanProxyLokal(proxy) { pesan ->
                    Log.w(TAG_PROXY_DIAG, pesan)
                }
                val port = relay.mulai()
                val loopbackSiap = port > 0 && cekPortLoopbackAktif(port)
                if (loopbackSiap) {
                    PenjagaProsesWebView.jembatanProxyAktif = relay
                    port
                } else {
                    relay.hentikan()
                    0
                }
            }
        } else {
            0
        }

        if (proxy.aktif && portRelay <= 0 && proxy.jenis == JenisProxy.HTTP) {
            terapkanProxyLangsungHttp(proxy) { info ->
                selesai(true, info, false)
            }
            return
        }

        withContext(Dispatchers.Main) {
            val executor = Executor { perintah -> perintah.run() }
            if (!proxy.aktif || portRelay <= 0) {
                ProxyController.getInstance().clearProxyOverride(executor) {
                    selesai(true, if (proxy.aktif) "Gagal memulai relay proxy" else null, false)
                }
                return@withContext
            }

            val aturan = ProxyConfig.Builder()
                .addProxyRule("http://127.0.0.1:$portRelay")
                .build()
            ProxyController.getInstance().setProxyOverride(aturan, executor) {
                selesai(true, "${proxy.jenis.label} aktif", true)
            }
        }
    }

    suspend fun terapkanProxyLangsungHttp(
        proxy: KonfigurasiProxy,
        selesai: (String) -> Unit,
    ) {
        PenjagaProsesWebView.jembatanProxyAktif?.hentikan()
        PenjagaProsesWebView.jembatanProxyAktif = null

        withContext(Dispatchers.Main) {
            Locale.setDefault(Locale.US)
            val executor = Executor { perintah -> perintah.run() }
            val aturan = ProxyConfig.Builder()
                .addProxyRule("http://${proxy.host}:${proxy.port}")
                .build()
            ProxyController.getInstance().setProxyOverride(aturan, executor) {
                selesai("HTTP langsung aktif")
            }
        }
    }

    private fun cekPortLoopbackAktif(port: Int): Boolean {
        return runCatching {
            Socket().use { soket ->
                soket.connect(InetSocketAddress("127.0.0.1", port), 1500)
                true
            }
        }.getOrDefault(false)
    }

    suspend fun simpanDataMuseDariJs(
        idAkun: String,
        metaJson: String,
        avatarDataUrl: String,
        penyimpanResourceMuse: PenyimpanResourceMuse,
    ) {
        val obj = runCatching { JSONObject(metaJson) }.getOrNull()
        if (obj != null) {
            val persen = obj.optInt("persenKuotaMingguan", -1).takeIf { it in 0..100 }
            val persenEkstra = obj.optInt("persenKuotaEkstra", -1).takeIf { it in 0..100 }
            val info = InfoResourceMuse(
                idAkun = idAkun,
                urlAvatarAsal = obj.optString("avatarUrl", ""),
                idVm = obj.optString("idVm", ""),
                tipeVm = obj.optString("tipeVm", ""),
                statusVm = obj.optString("statusVm", ""),
                labelPlan = obj.optString("labelPlan", ""),
                nilaiKuotaPlan = obj.optString("nilaiKuotaPlan", ""),
                persenKuotaMingguan = persen,
                infoResetMingguan = obj.optString("infoReset", ""),
                labelEkstra = obj.optString("labelEkstra", ""),
                infoKuotaEkstra = obj.optString("infoEkstra", ""),
                persenKuotaEkstra = persenEkstra,
                totalTokenEkstra = obj.optString("totalTokenEkstra", ""),
                sisaTokenEkstra = obj.optString("sisaTokenEkstra", ""),
                statusAuth = obj.optString("statusAuth", ""),
                sinkronPadaMillis = System.currentTimeMillis(),
            )
            penyimpanResourceMuse.simpanResource(info)
        }

        val indeksData = avatarDataUrl.indexOf("base64,")
        if (indeksData >= 0) {
            val base64Bersih = avatarDataUrl.substring(indeksData + 7)
            val bytes = runCatching { Base64.decode(base64Bersih, Base64.DEFAULT) }.getOrNull()
            if (bytes != null && bytes.size in 64..524288) {
                penyimpanResourceMuse.simpanAvatarByte(idAkun, bytes)
            }
        }
    }

    suspend fun jalankanScanDanKurasAutoApprove(
        webView: WebView,
        akun: AkunMuse,
        mode: ModeAutoApprove,
        tersembunyi: Boolean,
        penyimpanLog: PenyimpanLogAutoApprove,
    ) {
        val aktif = mode != ModeAutoApprove.MATI
        val penuh = aktif && mode == ModeAutoApprove.PENUH
        val lastChat = withContext(Dispatchers.IO) { penyimpanLog.ambilUrlTerakhirMuse(akun.id) }
        val scriptSet = """
            (function() {
                window.__museAutoApprove = $aktif;
                window.__museAutoApproveFull = $penuh;
                window.__museAutoApproveHidden = $tersembunyi;
                window.__museAutoApproveLastChatUrl = ${JSONObject.quote(lastChat)};
                if (${if (aktif) "true" else "false"} && typeof window.__museScanAutoApprove === 'function') {
                    window.__museScanAutoApprove();
                }
            })();
        """.trimIndent()
        withContext(Dispatchers.Main) {
            webView.evaluateJavascript(scriptSet, null)
            val raw = suspendCancellableCoroutine<String?> { cont ->
                webView.evaluateJavascript(
                    "JSON.stringify((typeof window.__museAutoApproveDrainLog === 'function') ? window.__museAutoApproveDrainLog() : [])",
                ) { v -> if (cont.isActive) cont.resume(v) }
            }
            val text = decodeJsString(raw) ?: return@withContext
            val arr = runCatching { JSONArray(text) }.getOrNull() ?: return@withContext
            if (arr.length() == 0) return@withContext
            val entriBaru = mutableListOf<CatatanAutoApprove>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                entriBaru.add(
                    CatatanAutoApprove(
                        idAkun = akun.id,
                        namaAkun = akun.alias,
                        labelTombol = item.optString("label", "Allow").take(40),
                        waktuMillis = item.optLong("at", System.currentTimeMillis()),
                    ),
                )
            }
            if (entriBaru.isNotEmpty()) {
                penyimpanLog.tambahCatatan(entriBaru)
            }
        }
    }

    fun decodeJsString(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val t = raw.trim()
        if (t == "null" || t == "undefined") return null
        return runCatching {
            val v = JSONTokener(t).nextValue()
            v as? String
        }.getOrNull()
    }

    const val SKRIP_DOKUMEN_AWAL_MUSE = """
        (function() {
            try {
                if (window.URL && typeof URL.createObjectURL === 'function' && !window.__museBlobCaptureInstalled) {
                    window.__museBlobCaptureInstalled = true;
                    var MAX_BLOBS = 5;
                    var MAX_BYTES = 200 * 1024 * 1024;
                    var GRACE_MS = 60000;
                    var blobStore = { map: new Map(), total: 0 };
                    window.__museBlobStore = blobStore;
                    var evictBlob = function() {
                        while (blobStore.map.size > MAX_BLOBS || blobStore.total > MAX_BYTES) {
                            var oldest = blobStore.map.keys().next().value;
                            if (oldest === undefined) break;
                            var ent = blobStore.map.get(oldest);
                            blobStore.map.delete(oldest);
                            if (ent && ent.blob) blobStore.total -= ent.blob.size;
                        }
                    };
                    var origCreate = URL.createObjectURL;
                    var origRevoke = URL.revokeObjectURL;
                    URL.createObjectURL = function(obj) {
                        var url = origCreate.call(URL, obj);
                        try {
                            if (obj instanceof Blob) {
                                blobStore.map.set(url, {
                                    blob: obj.size > MAX_BYTES ? null : obj,
                                    size: obj.size,
                                    type: obj.type || ''
                                });
                                if (obj.size <= MAX_BYTES) blobStore.total += obj.size;
                                evictBlob();
                            }
                        } catch (e) {}
                        return url;
                    };
                    if (typeof origRevoke === 'function') {
                        URL.revokeObjectURL = function(url) {
                            try {
                                if (blobStore.map.has(url)) {
                                    setTimeout(function() {
                                        var ent = blobStore.map.get(url);
                                        if (ent) {
                                            blobStore.map.delete(url);
                                            if (ent.blob) blobStore.total -= ent.blob.size;
                                        }
                                    }, GRACE_MS);
                                }
                            } catch (e) {}
                            return origRevoke.call(URL, url);
                        };
                    }
                }
            } catch (e) {}

            try {
                if (!window.__museRafInstalled && typeof window.requestAnimationFrame === 'function') {
                    window.__museRafInstalled = true;
                    var origRaf = window.requestAnimationFrame.bind(window);
                    var origCancel = window.cancelAnimationFrame ? window.cancelAnimationFrame.bind(window) : null;
                    var nextRafId = 1;
                    var rafTimers = new Map();
                    var rafNatives = new Map();
                    window.requestAnimationFrame = function(cb) {
                        if (typeof cb !== 'function') return 0;
                        var id = nextRafId++;
                        if (document.visibilityState === 'hidden') {
                            var tidHidden = setTimeout(function() { rafTimers.delete(id); cb(performance.now()); }, 32);
                            rafTimers.set(id, tidHidden);
                            return id;
                        }
                        var fired = false;
                        var runRaf = function(ts) {
                            if (fired) return;
                            fired = true;
                            var t = rafTimers.get(id);
                            if (t !== undefined) { clearTimeout(t); rafTimers.delete(id); }
                            var n = rafNatives.get(id);
                            if (n !== undefined) { rafNatives.delete(id); if (origCancel) origCancel(n); }
                            cb(ts);
                        };
                        var tid = setTimeout(function() { runRaf(performance.now()); }, 64);
                        rafTimers.set(id, tid);
                        var nid = origRaf(function(ts) { runRaf(ts); });
                        rafNatives.set(id, nid);
                        return id;
                    };
                    window.cancelAnimationFrame = function(id) {
                        if (rafTimers.has(id)) { clearTimeout(rafTimers.get(id)); rafTimers.delete(id); }
                        if (rafNatives.has(id)) {
                            var nid = rafNatives.get(id);
                            rafNatives.delete(id);
                            if (origCancel) origCancel(nid);
                        } else if (origCancel) {
                            origCancel(id);
                        }
                    };
                }
            } catch (e) {}

            try {
                if (location.protocol !== 'https:' || window !== window.top) return;
                if (window.__museQuotaRuntimeInstalled) return;
                window.__museQuotaRuntimeInstalled = true;

                var initHost = (location.hostname || '').toLowerCase();
                var isMuseHost = initHost === 'muse.ai' || initHost.endsWith('.muse.ai');
                var origFetch = window.fetch;
                var authCheck = window.__museAuthCheck || { status: 'unknown', reason: '', checkedAt: 0, inflight: false };
                window.__museAuthCheck = authCheck;

                var triggerBridgeSync = function() {
                    setTimeout(function() {
                        if (typeof window.__museKirimSync === 'function') window.__museKirimSync();
                    }, 120);
                };

                var markAuthInvalid = function(reason) {
                    authCheck.status = 'invalid';
                    authCheck.reason = String(reason || 'unauthorized');
                    authCheck.checkedAt = Date.now();
                    window.__museQuotaDetail = null;
                    triggerBridgeSync();
                };

                var markAuthOk = function() {
                    authCheck.status = 'ok';
                    authCheck.reason = '';
                    authCheck.checkedAt = Date.now();
                };

                var saveDetail = function(detail) {
                    if (!detail || !detail.planLabel) return;
                    window.__museQuotaDetail = detail;
                    window.__museQuotaDetailAt = Date.now();
                    triggerBridgeSync();
                };

                var mapMuseSub = function(node) {
                    if (!node || typeof node !== 'object') return null;
                    var s = (node.subscription && typeof node.subscription === 'object' && node.subscription.usage) ? node.subscription : node;
                    var u = s.usage;
                    if (!u || typeof u !== 'object') return null;
                    if (!('state' in u) && !('percentUsed' in u) && !('percent_used' in u) && !('quotaStatus' in u) && !('quota_status' in u)) return null;
                    var subType = s.subscriptionType || s.subscription_type || '';
                    var tierName = (s.tier && typeof s.tier.name === 'string' && s.tier.name.trim()) || '';
                    var planLabel = (typeof s.usageRowLabel === 'string' && s.usageRowLabel.trim())
                        || (typeof s.usage_row_label === 'string' && s.usage_row_label.trim())
                        || tierName
                        || (subType === 'PAID' ? 'Paid plan' : subType === 'FREE' ? 'Free plan' : 'Weekly');
                    var rawPct = typeof u.percentUsed === 'number' ? u.percentUsed : u.percent_used;
                    var qStatus = u.quotaStatus || u.quota_status || '';
                    var planUsedPercent = null;
                    if (u.state !== 'UNLIMITED' && typeof rawPct === 'number' && Number.isFinite(rawPct)) {
                        planUsedPercent = Math.max(0, Math.min(100, Math.round(rawPct)));
                    } else if (qStatus === 'DEPLETED') {
                        planUsedPercent = 100;
                    }
                    var rawVal = (typeof s.usageRowValueLabel === 'string' && s.usageRowValueLabel.trim())
                        || (typeof s.usage_row_value_label === 'string' && s.usage_row_value_label.trim())
                        || '';
                    var planValue = rawVal || (u.state === 'UNLIMITED'
                        ? 'Unlimited'
                        : planUsedPercent !== null
                            ? (planUsedPercent + '% used')
                            : qStatus === 'DEPLETED'
                                ? 'Habis'
                                : qStatus === 'LOW'
                                    ? 'Rendah'
                                    : 'Cukup');
                    var planSubtext = (typeof s.statusSubtitle === 'string' && s.statusSubtitle.trim())
                        || (typeof s.usageRowFooter === 'string' && s.usageRowFooter.trim())
                        || '';
                    if (!planSubtext) {
                        var rawReset = u.resetsAt != null ? u.resetsAt : u.resets_at;
                        if (typeof rawReset === 'number' && rawReset > 1000000000) {
                            var d = new Date(rawReset > 100000000000 ? rawReset : rawReset * 1000);
                            if (!Number.isNaN(d.getTime())) planSubtext = 'Resets on ' + (d.getMonth() + 1) + '/' + d.getDate();
                        }
                    }
                    var topupVal = (typeof s.topupRowValueLabel === 'string' && s.topupRowValueLabel.trim()) || '';
                    var topupBal = typeof s.topupBalance === 'number'
                        ? s.topupBalance
                        : (typeof s.topup_balance === 'number' ? s.topup_balance : null);
                    var topupTot = typeof s.topupTotal === 'number'
                        ? s.topupTotal
                        : (typeof s.topup_total === 'number' ? s.topup_total : null);
                    var formatTokenPendek = function(n) {
                        if (typeof n !== 'number' || !Number.isFinite(n) || n < 0) return '';
                        if (n >= 1000000000) {
                            var b = n / 1000000000;
                            return (Math.abs(b - Math.round(b)) < 0.05 ? Math.round(b) : Number(b.toFixed(1))) + ' B';
                        }
                        if (n >= 1000000) {
                            var m = n / 1000000;
                            return (Math.abs(m - Math.round(m)) < 0.05 ? Math.round(m) : Number(m.toFixed(1))) + ' Jt';
                        }
                        if (n >= 1000) {
                            var k = n / 1000;
                            return (Math.abs(k - Math.round(k)) < 0.05 ? Math.round(k) : Number(k.toFixed(1))) + ' Rb';
                        }
                        return String(Math.round(n));
                    };
                    var extraLabel = '';
                    var extraValue = '';
                    var extraUsedPercent = null;
                    var extraTotalToken = '';
                    var extraRemainingToken = '';
                    if (topupVal || (typeof topupTot === 'number' && topupTot > 0)) {
                        extraLabel = (typeof s.topupRowLabel === 'string' && s.topupRowLabel.trim()) || 'Extra';
                        if (typeof topupTot === 'number' && topupTot > 0 && typeof topupBal === 'number') {
                            extraUsedPercent = Math.max(0, Math.min(100, Math.round(((topupTot - topupBal) / topupTot) * 100)));
                            if (topupTot >= 1000 || /token/i.test(topupVal)) {
                                extraTotalToken = formatTokenPendek(topupTot);
                                extraRemainingToken = formatTokenPendek(Math.max(0, topupBal));
                            }
                        } else if (topupVal) {
                            var mp = topupVal.match(/(\d{1,3})\s*%/);
                            if (mp) extraUsedPercent = Math.max(0, Math.min(100, parseInt(mp[1], 10)));
                        }
                        extraValue = topupVal || (extraUsedPercent !== null ? (extraUsedPercent + '% used') : '');
                    }
                    return {
                        planLabel: planLabel,
                        planValue: planValue,
                        planSubtext: planSubtext,
                        planUsedPercent: planUsedPercent,
                        extraLabel: extraLabel,
                        extraValue: extraValue,
                        extraUsedPercent: extraUsedPercent,
                        extraTotalToken: extraTotalToken,
                        extraRemainingToken: extraRemainingToken
                    };
                };

                var SKIP_KEYS = new Set([
                    'messages', 'message', 'conversation', 'conversations', 'turns', 'history', 'content', 'contents',
                    'prompt', 'prompts', 'choices', 'parts', 'examples', 'samples', 'suggestions', 'tool_calls', 'toolCalls',
                    'delta', 'deltas', 'integrations', 'integration', 'connectors', 'connector', 'connected_accounts',
                    'connectedAccounts', 'linked_accounts', 'linkedAccounts', 'third_party_accounts', 'thirdPartyAccounts',
                    'oauth_accounts', 'oauthAccounts', 'external_accounts', 'externalAccounts', 'mailboxes', 'mailbox',
                    'mail_accounts', 'mailAccounts', 'connections', 'connection', 'apps', 'tools', 'plugins', 'mcp'
                ]);

                var inspectNode = function(node, depth, skipSub) {
                    if (!node || typeof node !== 'object' || depth > 10) return;
                    if (Array.isArray(node)) {
                        for (var i = 0; i < node.length && i < 30; i++) inspectNode(node[i], depth + 1, skipSub);
                        return;
                    }
                    var nextSkip = Boolean(skipSub);
                    if (!nextSkip) {
                        var mapped = mapMuseSub(node);
                        if (mapped) { saveDetail(mapped); nextSkip = true; }
                    }
                    var keys = Object.keys(node);
                    for (var kIdx = 0; kIdx < keys.length && kIdx < 40; kIdx++) {
                        var k = keys[kIdx];
                        if (SKIP_KEYS.has(k)) continue;
                        var v = node[k];
                        if (v && typeof v === 'object') inspectNode(v, depth + 1, nextSkip);
                    }
                };

                var inspectText = function(txt) {
                    if (typeof txt !== 'string' || txt.length < 2 || txt.length > 600000) return;
                    if (!/percent_used|percentUsed|quota_status|quotaStatus|usage_row_value_label|usageRowValueLabel|topup_balance|topupBalance|usage|subscription|UNLIMITED/i.test(txt)) return;
                    try { inspectNode(JSON.parse(txt), 0, false); return; } catch (_) {}
                    var lines = txt.split('\n');
                    for (var i = 0; i < lines.length && i < 400; i++) {
                        var idx = lines[i].indexOf(':');
                        if (idx > 0 && idx < 16) {
                            var rest = lines[i].slice(idx + 1).trim();
                            if (rest.startsWith('{') || rest.startsWith('[')) {
                                try { inspectNode(JSON.parse(rest), 0, false); } catch (_) {}
                            }
                        }
                    }
                };

                var scanTpChunk = function(chunk) {
                    if (!Array.isArray(chunk)) return;
                    for (var i = 0; i < chunk.length; i++) {
                        var item = chunk[i];
                        if (Array.isArray(item)) { scanTpChunk(item); continue; }
                        if (typeof item === 'function') {
                            var src = '';
                            try { src = Function.prototype.toString.call(item); } catch (_) { continue; }
                            if (src.indexOf('fetchSubscriptionAction') >= 0) {
                                var mAct = src.match(/createServerReference\)\("([0-9a-f]{32,64})"[^)]*"fetchSubscriptionAction"\)/);
                                if (mAct) window.__museSubActionId = mAct[1];
                                if (i > 0 && typeof chunk[i - 1] === 'number') window.__museSubModId = chunk[i - 1];
                            }
                            if (src.indexOf('preloadHatchSettingsData') >= 0) {
                                var mPre = src.match(/\.A\((\d+)\)\.then\(\(\{preloadHatchSettingsData\b/);
                                if (mPre) window.__musePreloadModId = parseInt(mPre[1], 10);
                            }
                        }
                    }
                };

                if (isMuseHost) {
                    try {
                        var tpArr = Array.isArray(globalThis.TURBOPACK) ? globalThis.TURBOPACK : [];
                        tpArr.forEach(scanTpChunk);
                        var origArrPush = Array.prototype.push;
                        tpArr.push = function() {
                            var items = Array.prototype.slice.call(arguments);
                            items.forEach(scanTpChunk);
                            return origArrPush.apply(this, items);
                        };
                        var tpRuntime = (!Array.isArray(globalThis.TURBOPACK) && globalThis.TURBOPACK) ? globalThis.TURBOPACK : null;
                        if (tpRuntime && typeof tpRuntime.push === 'function') {
                            var origObjPush = tpRuntime.push.bind(tpRuntime);
                            tpRuntime.push = function() {
                                var items = Array.prototype.slice.call(arguments);
                                items.forEach(scanTpChunk);
                                return origObjPush.apply(null, items);
                            };
                        } else {
                            Object.defineProperty(globalThis, 'TURBOPACK', {
                                configurable: true,
                                enumerable: true,
                                get: function() { return tpRuntime || tpArr; },
                                set: function(val) {
                                    if (val && typeof val === 'object' && !Array.isArray(val) && typeof val.push === 'function') {
                                        var origPush = val.push.bind(val);
                                        val.push = function() {
                                            var items = Array.prototype.slice.call(arguments);
                                            items.forEach(scanTpChunk);
                                            return origPush.apply(null, items);
                                        };
                                        tpRuntime = val;
                                        setTimeout(function() {
                                            if (typeof window.__museRefreshBackendQuota === 'function') window.__museRefreshBackendQuota(false);
                                        }, 1200);
                                    } else {
                                        tpRuntime = val;
                                    }
                                }
                            });
                        }
                    } catch (_) {}

                    window.__museVerifySession = async function(force) {
                        if (authCheck.inflight) return;
                        if (!force && authCheck.checkedAt && Date.now() - authCheck.checkedAt < 12000) return;
                        var fetchFn = typeof origFetch === 'function' ? origFetch : window.fetch;
                        if (typeof fetchFn !== 'function') return;
                        authCheck.inflight = true;
                        try {
                            var r1 = await fetchFn.call(window, '/api/client-version', { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' } });
                            if (r1 && r1.status === 401) { markAuthInvalid('client_version_401'); return; }
                            if (r1 && r1.ok) {
                                try { r1.clone().text().then(inspectText).catch(function() {}); } catch (_) {}
                                var r2 = await fetchFn.call(window, '/api/auth/check', { method: 'POST', credentials: 'include', cache: 'no-store', headers: { Accept: 'application/json' } });
                                if (r2 && (r2.status === 401 || r2.status === 403)) { markAuthInvalid('auth_check_' + r2.status); return; }
                                if (r2 && r2.ok) { try { r2.clone().text().then(inspectText).catch(function() {}); } catch (_) {} markAuthOk(); return; }
                            }
                            authCheck.checkedAt = Date.now();
                        } catch (_) { authCheck.checkedAt = Date.now(); }
                        finally { authCheck.inflight = false; }
                    };

                    window.__museRefreshBackendQuota = async function(force) {
                        if (window.__museQuotaInflight) return;
                        if (!force && window.__museQuotaFetchedAt && Date.now() - window.__museQuotaFetchedAt < 90000) return;
                        var tpGlobal = globalThis.TURBOPACK;
                        if (!tpGlobal || Array.isArray(tpGlobal) || typeof tpGlobal.push !== 'function') return;
                        window.__museQuotaInflight = true;
                        try {
                            if (!window.__museTp) {
                                tpGlobal.push(['__muse_init__', 999999991, function(ctx) { window.__museTp = ctx; }]);
                                tpGlobal.push(['__muse_run__', { otherChunks: [], runtimeModuleIds: [999999991] }]);
                            }
                            var tp = window.__museTp;
                            if (!tp) return;
                            if (!window.__museSubModId && !window.__musePreloadModId && !window.__museScriptsScanned) {
                                window.__museScriptsScanned = true;
                                var scripts = Array.from(document.querySelectorAll('script[src*="/_next/static/"]'));
                                for (var si = 0; si < scripts.length; si++) {
                                    var sc = scripts[si];
                                    if (!sc.src) continue;
                                    try {
                                        var txt = await origFetch.call(window, sc.src, { cache: 'force-cache' }).then(function(r) { return r.text(); });
                                        var mPre = txt.match(/\.A\((\d+)\)\.then\(\(\{preloadHatchSettingsData\b/);
                                        if (mPre) window.__musePreloadModId = parseInt(mPre[1], 10);
                                        var mAct = txt.match(/createServerReference\)\("([0-9a-f]{32,64})"[^)]*"fetchSubscriptionAction"\)/);
                                        if (mAct) window.__museSubActionId = mAct[1];
                                        if (window.__musePreloadModId && window.__museSubActionId) break;
                                    } catch (_) {}
                                }
                            }
                            if (!window.__museSubModId && window.__musePreloadModId && typeof tp.A === 'function') {
                                await tp.A(window.__musePreloadModId).catch(function() {});
                            }
                            if (window.__museSubModId && typeof tp.i === 'function') {
                                var mod = tp.i(window.__museSubModId);
                                var fn = mod && (mod.f || mod.default || Object.values(mod).find(function(x) { return typeof x === 'function'; }));
                                if (typeof fn === 'function') {
                                    var res = await fn({ includeAgreement: true });
                                    inspectNode(res, 0, true);
                                    var mapped = mapMuseSub(res);
                                    if (mapped) { markAuthOk(); window.__museQuotaFetchedAt = Date.now(); saveDetail(mapped); return; }
                                }
                            }
                            var callServerFn = null;
                            if (tp.c && typeof tp.c.values === 'function') {
                                var iter = tp.c.values();
                                var step;
                                while (!(step = iter.next()).done) {
                                    var m = step.value;
                                    if (m && m.exports && typeof m.exports.callServer === 'function') { callServerFn = m.exports.callServer; break; }
                                }
                            }
                            var aid = window.__museSubActionId;
                            if (callServerFn && aid) {
                                var resAct = await callServerFn(aid, [{ includeAgreement: true }]);
                                inspectNode(resAct, 0, true);
                                var mappedAct = mapMuseSub(resAct);
                                if (mappedAct) { markAuthOk(); window.__museQuotaFetchedAt = Date.now(); saveDetail(mappedAct); }
                            }
                        } catch (err) {
                            var msg = String(err && (err.message || err));
                            if (/401|403|unauthenticated|unauthorized|authentication required|checkpoint/i.test(msg)) {
                                markAuthInvalid('muse_sub_auth');
                            }
                        } finally {
                            window.__museQuotaInflight = false;
                        }
                    };

                    if (typeof origFetch === 'function') {
                        var prevFetch = window.fetch;
                        window.fetch = function() {
                            var args = arguments;
                            var reqUrl = typeof args[0] === 'string' ? args[0] : (args[0] && args[0].url) || '';
                            var p = prevFetch.apply(this, args);
                            p.then(function(res) {
                                try {
                                    var reqPath = null;
                                    try {
                                        var parsedUrl = new URL(reqUrl || '', location.origin);
                                        if (parsedUrl.origin === location.origin && parsedUrl.pathname.startsWith('/api/')) reqPath = parsedUrl.pathname;
                                    } catch (_) {}
                                    var ct = (res.headers && res.headers.get('content-type')) || '';
                                    if (reqPath && reqPath !== '/api/logout' && reqPath !== '/api/auth/checkpoint/terminate' && !reqPath.startsWith('/api/falco') && reqPath !== '/api/metaconfig/exposure_sessionless' && !reqPath.startsWith('/api/marketing/')) {
                                        if (res.status === 401) markAuthInvalid('http_401');
                                        else if (res.status === 403) {
                                            if (reqPath === '/api/auth/check') markAuthInvalid('auth_check_403');
                                            else if (ct.includes('json')) {
                                                res.clone().text().then(function(body) {
                                                    if (/"type"\s*:\s*"checkpointRequired"|"error"\s*:\s*"Authentication required"|"invalidation"/i.test(body)) markAuthInvalid('auth_403');
                                                }).catch(function() {});
                                            }
                                        } else if (res.ok && (reqPath === '/api/client-version' || reqPath === '/api/auth/check' || reqPath.startsWith('/api/messages') || reqPath.startsWith('/api/chat'))) {
                                            markAuthOk();
                                        }
                                    }
                                    if (res.status !== 204 && !ct.includes('event-stream') && !ct.includes('ndjson') && !ct.includes('text/x-component') && (ct.includes('json') || ct.includes('text/plain'))) {
                                        res.clone().text().then(inspectText).catch(function() {});
                                    }
                                    if (reqUrl.indexOf('/api/chat') >= 0 || reqUrl.indexOf('/api/messages') >= 0) {
                                        clearTimeout(window.__musePostChatTimer);
                                        window.__musePostChatTimer = setTimeout(function() {
                                            if (typeof window.__museRefreshBackendQuota === 'function') window.__museRefreshBackendQuota(true);
                                        }, 8000);
                                    }
                                } catch (_) {}
                            }).catch(function() {});
                            return p;
                        };
                    }

                    var OrigWS = window.WebSocket;
                    if (typeof OrigWS === 'function') {
                        window.WebSocket = new Proxy(OrigWS, {
                            construct: function(target, args, newTarget) {
                                var ws = Reflect.construct(target, args, newTarget);
                                ws.addEventListener('message', function(ev) {
                                    if (typeof ev.data === 'string') inspectText(ev.data);
                                });
                                return ws;
                            }
                        });
                    }
                }
            } catch (e) {}
        })();
    """

    const val SKRIP_LINGKUNGAN_PROXY = """
        (function() {
            try {
                Object.defineProperty(navigator, 'language', { get: function() { return 'en-US'; }, configurable: true });
                Object.defineProperty(navigator, 'languages', { get: function() { return ['en-US', 'en']; }, configurable: true });
            } catch (e) {}
            try {
                var OrigRTC = window.RTCPeerConnection || window.webkitRTCPeerConnection;
                if (OrigRTC) {
                    var WrappedRTC = function(cfg, constraints) {
                        var aman = cfg ? Object.assign({}, cfg) : {};
                        aman.iceTransportPolicy = 'relay';
                        return new OrigRTC(aman, constraints);
                    };
                    WrappedRTC.prototype = OrigRTC.prototype;
                    if (window.RTCPeerConnection) window.RTCPeerConnection = WrappedRTC;
                    if (window.webkitRTCPeerConnection) window.webkitRTCPeerConnection = WrappedRTC;
                }
            } catch (e) {}
        })();
    """

    const val SKRIP_PENANGKAP_BLOB = """
        (function() {
            if (window.__museUnduhTerpasang) return;
            window.__museUnduhTerpasang = true;
            document.addEventListener('click', function(ev) {
                var a = ev.target && ev.target.closest ? ev.target.closest('a') : null;
                if (a && a.href && a.href.indexOf('blob:') === 0) {
                    window.__museAnchorTerakhir = a;
                }
            }, true);
            window.__museKirimBlob = function(blobUrl) {
                var a = window.__museAnchorTerakhir;
                var nama = (a && a.href === blobUrl && a.download) ? a.download : 'muse-file';
                var kirimBlobKeAndroid = function(blob) {
                    if (!blob || blob.size > 52428800) return;
                    var reader = new FileReader();
                    reader.onloadend = function() {
                        var res = reader.result || '';
                        var koma = res.indexOf(',');
                        if (koma > 0 && window.MuseUnduhBridge) {
                            window.MuseUnduhBridge.simpanDariBase64(nama, blob.type || 'application/octet-stream', res.substring(koma + 1));
                        }
                    };
                    reader.readAsDataURL(blob);
                };
                var stored = window.__museBlobStore && window.__museBlobStore.map ? window.__museBlobStore.map.get(blobUrl) : null;
                if (stored && stored.blob) {
                    kirimBlobKeAndroid(stored.blob);
                    return;
                }
                fetch(blobUrl).then(function(r) { return r.blob(); }).then(kirimBlobKeAndroid).catch(function(){});
            };
        })();
    """

    const val SKRIP_EKSTRAK_RESOURCE = """
        (function() {
            if (window.__museResourceWatcher) return;
            window.__museResourceWatcher = true;
            var __terakhirHash = '';
            var __terakhirAvatarUrl = '';

            function bacaMeta() {
                try {
                    var init = window.__HATCH_GATEWAY_INIT__ || {};
                    var htmlAwal = document.documentElement ? document.documentElement.innerHTML : '';
                    var vmMatch = htmlAwal.match(/"vmName"\s*:\s*"([a-zA-Z0-9-]{8,64})"/);
                    var idVm = init.vmName || (vmMatch ? vmMatch[1] : '');
                    var tipeMatch = htmlAwal.match(/"vmType"\s*:\s*"([^"]+)"/);
                    var tipeVm = tipeMatch ? tipeMatch[1] : '';

                    var statusVm = '';
                    var spans = document.querySelectorAll('span, div, button');
                    for (var i = 0; i < Math.min(spans.length, 160); i++) {
                        var el = spans[i];
                        if (el.children.length > 1) continue;
                        var txt = (el.textContent || '').trim();
                        if (/^(Idle|Running|Active|Waking|Starting|Connecting|Offline|Unavailable|Thinking)$/i.test(txt)) {
                            var r = el.getBoundingClientRect();
                            if (r.top >= 0 && r.top < 260 && r.width > 12) {
                                statusVm = txt;
                                break;
                            }
                        }
                    }

                    var detail = window.__museQuotaDetail || null;
                    if (!detail && typeof window.__museRefreshBackendQuota === 'function') {
                        window.__museRefreshBackendQuota(false);
                    }
                    var authSt = (window.__museAuthCheck && window.__museAuthCheck.status) || '';
                    var persen = -1;
                    var infoReset = '';
                    var infoEkstra = '';
                    var labelPlan = '';
                    var nilaiKuotaPlan = '';
                    var labelEkstra = '';
                    var persenEkstra = -1;
                    var totalTokenEkstra = '';
                    var sisaTokenEkstra = '';

                    if (detail) {
                        labelPlan = detail.planLabel || '';
                        nilaiKuotaPlan = detail.planValue || '';
                        if (typeof detail.planUsedPercent === 'number' && Number.isFinite(detail.planUsedPercent)) {
                            persen = Math.max(0, Math.min(100, 100 - Math.round(detail.planUsedPercent)));
                        }
                        infoReset = detail.planSubtext || '';
                        labelEkstra = detail.extraLabel || '';
                        infoEkstra = detail.extraValue || '';
                        if (typeof detail.extraUsedPercent === 'number' && Number.isFinite(detail.extraUsedPercent)) {
                            persenEkstra = Math.max(0, Math.min(100, Math.round(detail.extraUsedPercent)));
                        }
                        totalTokenEkstra = detail.extraTotalToken || '';
                        sisaTokenEkstra = detail.extraRemainingToken || '';
                    } else {
                        var teksBadan = document.body ? (document.body.innerText || '') : '';
                        var mLeft = teksBadan.match(/(\d{1,3})\s*%\s*(?:left|remaining|sisa)/i);
                        var mUsed = teksBadan.match(/(\d{1,3})\s*%\s*(?:used|digunakan)/i);
                        if (mLeft) {
                            persen = Math.max(0, Math.min(100, parseInt(mLeft[1], 10)));
                        } else if (mUsed) {
                            persen = Math.max(0, Math.min(100, 100 - parseInt(mUsed[1], 10)));
                        }
                        var mReset = teksBadan.match(/(?:Resets?|Reset)\s+[^\n]{3,32}/i);
                        infoReset = mReset ? mReset[0].trim() : '';
                        var mExtra = teksBadan.match(/(?:Additional|Extra)[^\n]{0,48}/i);
                        infoEkstra = mExtra ? mExtra[0].trim() : '';
                    }

                    var avatarImg = null;
                    var imgs = document.querySelectorAll('img');
                    for (var j = 0; j < imgs.length; j++) {
                        var im = imgs[j];
                        var src = im.currentSrc || im.src || '';
                        if (!src || src.indexOf('logo') >= 0 || src.indexOf('.svg') >= 0) continue;
                        var rect = im.getBoundingClientRect();
                        if (rect.width >= 28 && rect.width <= 180 && rect.top >= 0 && rect.top < 360) {
                            avatarImg = im;
                            break;
                        }
                    }
                    var avatarUrl = avatarImg ? (avatarImg.currentSrc || avatarImg.src || '') : '';

                    var metaObj = {
                        idVm: idVm,
                        tipeVm: tipeVm,
                        statusVm: statusVm,
                        labelPlan: labelPlan,
                        nilaiKuotaPlan: nilaiKuotaPlan,
                        persenKuotaMingguan: persen,
                        infoReset: infoReset,
                        labelEkstra: labelEkstra,
                        infoEkstra: infoEkstra,
                        persenKuotaEkstra: persenEkstra,
                        totalTokenEkstra: totalTokenEkstra,
                        sisaTokenEkstra: sisaTokenEkstra,
                        statusAuth: authSt,
                        avatarUrl: avatarUrl
                    };
                    var hash = JSON.stringify(metaObj);
                    if (hash !== __terakhirHash && window.MuseUnduhBridge) {
                        __terakhirHash = hash;
                        if (avatarUrl && avatarUrl !== __terakhirAvatarUrl) {
                            __terakhirAvatarUrl = avatarUrl;
                            fetch(avatarUrl, { credentials: 'include' }).then(function(resp) {
                                if (!resp.ok) throw new Error('img');
                                return resp.blob();
                            }).then(function(blob) {
                                if (blob.size > 512000) throw new Error('big');
                                var fr = new FileReader();
                                fr.onloadend = function() {
                                    window.MuseUnduhBridge.simpanDataMuse(hash, fr.result || '');
                                };
                                fr.readAsDataURL(blob);
                            }).catch(function() {
                                try {
                                    var c = document.createElement('canvas');
                                    var w = Math.min(avatarImg.naturalWidth || 96, 160);
                                    var h = Math.min(avatarImg.naturalHeight || 96, 160);
                                    if (w > 0 && h > 0) {
                                        c.width = w; c.height = h;
                                        c.getContext('2d').drawImage(avatarImg, 0, 0, w, h);
                                        window.MuseUnduhBridge.simpanDataMuse(hash, c.toDataURL('image/png'));
                                        return;
                                    }
                                } catch (e2) {}
                                window.MuseUnduhBridge.simpanDataMuse(hash, '');
                            });
                        } else {
                            window.MuseUnduhBridge.simpanDataMuse(hash, '');
                        }
                    }
                } catch (e) {}
            }

            window.__museKirimSync = bacaMeta;
            setTimeout(bacaMeta, 1400);
            setInterval(bacaMeta, 4500);
        })();
    """
}
