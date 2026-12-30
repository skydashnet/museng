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
import id.skydash.musevault.core.FiturMuse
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
    var pendengarChatKantor: ((requestId: String, sukses: Boolean, teks: String, galat: String) -> Unit)? = null

    @Volatile
    var layananHeadlessAktif: Boolean = false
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

    fun pastikanDataDirectorySuffix(context: Context, idAkun: String): Boolean {
        val terpasang = PenjagaProsesWebView.idAkunTerpasang
        if (terpasang == null) {
            val hasil = runCatching {
                WebView.setDataDirectorySuffix(KonstantaMuse.buatSuffixDirektori(idAkun))
            }
            if (hasil.isFailure) return false
            PenjagaProsesWebView.idAkunTerpasang = idAkun
            catatPemilikSlotProses(context, idAkun)
            return true
        }
        return terpasang == idAkun
    }

    fun catatPemilikSlotProses(context: Context, idAkun: String) {
        val indeks = indeksSlotProsesSaatIni(context.packageName) ?: return
        val berkas = File(File(context.filesDir, "brankas").apply { mkdirs() }, "slot_owner_$indeks.txt")
        val tmp = File(berkas.parentFile, "slot_owner_$indeks.tmp")
        runCatching {
            val isi = "${android.os.Process.myPid()}|$idAkun"
            tmp.writeText(isi)
            if (!tmp.renameTo(berkas)) {
                berkas.writeText(isi)
                tmp.delete()
            }
        }
    }

    fun indeksSlotProsesSaatIni(packageName: String): Int? {
        val namaProses = runCatching { android.app.Application.getProcessName() }.getOrNull().orEmpty()
        val prefix = "$packageName:sesi_"
        if (!namaProses.startsWith(prefix)) return null
        return namaProses.removePrefix(prefix).toIntOrNull()
            ?.takeIf { it in 0 until KonstantaMuse.JUMLAH_SLOT_PROSES }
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
                WebViewCompat.addDocumentStartJavaScript(webView, SKRIP_GUARD_COMPOSER_DAN_SCROLL, ORIGIN_MUSE_WEBVIEW)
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
            val infoEkstraRaw = obj.optString("infoEkstra", "")
            val limitVideoJs = obj.optBoolean("limitVideoAktif", false)
            val infoLimitRaw = obj.optString("infoLimitVideo", "")
            val deteksiVideo = if (limitVideoJs && infoLimitRaw.isNotBlank()) {
                infoLimitRaw
            } else {
                FiturMuse.deteksiLimitVideo(infoEkstraRaw)
            }
            val arrKonektor = obj.optJSONArray("daftarKonektorTerdeteksi")
            val listKonektor = mutableListOf<String>()
            if (arrKonektor != null) {
                for (i in 0 until arrKonektor.length()) {
                    val nama = arrKonektor.optString(i).trim()
                    if (nama.isNotEmpty() && nama !in listKonektor) listKonektor.add(nama)
                }
            }
            val interestsOpt = if (obj.has("interestsIklanAktif") && !obj.isNull("interestsIklanAktif")) {
                obj.optBoolean("interestsIklanAktif")
            } else {
                null
            }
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
                infoKuotaEkstra = infoEkstraRaw,
                persenKuotaEkstra = persenEkstra,
                totalTokenEkstra = obj.optString("totalTokenEkstra", ""),
                sisaTokenEkstra = obj.optString("sisaTokenEkstra", ""),
                statusAuth = obj.optString("statusAuth", ""),
                sinkronPadaMillis = System.currentTimeMillis(),
                limitVideoAktif = deteksiVideo != null,
                infoLimitVideo = deteksiVideo.orEmpty(),
                jumlahTugasTerjadwal = obj.optInt("jumlahTugasTerjadwal", 0).coerceAtLeast(0),
                daftarKonektorTerdeteksi = listKonektor,
                izinTerdeteksi = obj.optString("izinTerdeteksi", ""),
                interestsIklanAktif = interestsOpt,
                mediaTerakhirUrl = obj.optString("mediaTerakhirUrl", ""),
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
                            var isChatReq = reqUrl.indexOf('/api/chat') >= 0 || reqUrl.indexOf('/api/messages') >= 0;
                            if (isChatReq) {
                                window.__museChatInflight = (window.__museChatInflight || 0) + 1;
                                window.__museLastChatHttpAt = Date.now();
                            }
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
                                    if (isChatReq) {
                                        window.__museLastChatHttpAt = Date.now();
                                        clearTimeout(window.__musePostChatTimer);
                                        window.__musePostChatTimer = setTimeout(function() {
                                            if (typeof window.__museRefreshBackendQuota === 'function') window.__museRefreshBackendQuota(true);
                                        }, 8000);
                                    }
                                } catch (_) {}
                            }).catch(function() {}).finally(function() {
                                if (isChatReq) {
                                    window.__museChatInflight = Math.max(0, (window.__museChatInflight || 1) - 1);
                                    window.__museLastChatHttpAt = Date.now();
                                }
                            });
                            return p;
                        };
                    }

                    var OrigWS = window.WebSocket;
                    if (typeof OrigWS === 'function') {
                        window.WebSocket = new Proxy(OrigWS, {
                            construct: function(target, args, newTarget) {
                                var ws = Reflect.construct(target, args, newTarget);
                                ws.addEventListener('message', function(ev) {
                                    window.__museLastWsAt = Date.now();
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

    const val SKRIP_GUARD_COMPOSER_DAN_SCROLL = """
        (function() {
            if (window.__museGuardsTerpasang) return;
            window.__museGuardsTerpasang = true;
            window.__museRefUploadSet = window.__museRefUploadSet || {};

            var scrollAsli = Element.prototype.scrollIntoView;
            var interaksiTerakhirAt = 0;
            document.addEventListener('pointerdown', function() { interaksiTerakhirAt = Date.now(); }, true);
            document.addEventListener('keydown', function() { interaksiTerakhirAt = Date.now(); }, true);
            function apakahUserMembacaAtas(el) {
                var cur = el ? el.parentElement : null;
                while (cur && cur !== document.documentElement) {
                    if (cur.scrollHeight > cur.clientHeight + 120) {
                        if ((cur.scrollHeight - cur.scrollTop - cur.clientHeight) > 140) return true;
                    }
                    cur = cur.parentElement;
                }
                return false;
            }
            if (typeof scrollAsli === 'function') {
                Element.prototype.scrollIntoView = function() {
                    if ((Date.now() - interaksiTerakhirAt) >= 400 && apakahUserMembacaAtas(this)) return;
                    return scrollAsli.apply(this, arguments);
                };
            }

            var BATAS_BYTE = 8 * 1024 * 1024;
            function tampilToast(pesan) {
                var el = document.getElementById('__muse_guard_toast');
                if (!el) {
                    el = document.createElement('div');
                    el.id = '__muse_guard_toast';
                    el.style.cssText = 'position:fixed;bottom:76px;left:50%;transform:translateX(-50%);z-index:2147483646;background:#0B0B0E;color:#F5F0E4;border:2px solid #C81E27;padding:8px 14px;font:700 12px system-ui,sans-serif;';
                    (document.body || document.documentElement).appendChild(el);
                }
                el.textContent = pesan;
                el.style.display = 'block';
                clearTimeout(el.__t);
                el.__t = setTimeout(function() { el.style.display = 'none'; }, 4200);
            }
            function kompres(file) {
                return new Promise(function(resolve) {
                    if (!file.type || file.type.indexOf('image/') !== 0 || file.size < 400 * 1024) {
                        resolve(file); return;
                    }
                    var url = URL.createObjectURL(file);
                    var img = new Image();
                    img.onload = function() {
                        URL.revokeObjectURL(url);
                        var skala = Math.min(1, 1440 / Math.max(img.naturalWidth || 1000, img.naturalHeight || 1000));
                        var c = document.createElement('canvas');
                        c.width = Math.max(1, Math.round((img.naturalWidth || 1000) * skala));
                        c.height = Math.max(1, Math.round((img.naturalHeight || 1000) * skala));
                        c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
                        c.toBlob(function(blob) {
                            resolve((blob && blob.size < file.size) ? new File([blob], file.name.replace(/\.[^.]+$/, '') + '.jpg', { type: 'image/jpeg' }) : file);
                        }, 'image/jpeg', 0.78);
                    };
                    img.onerror = function() { URL.revokeObjectURL(url); resolve(file); };
                    img.src = url;
                });
            }
            document.addEventListener('change', function(ev) {
                var inp = ev.target;
                if (!inp || inp.tagName !== 'INPUT' || inp.type !== 'file' || inp.__museLewatGuard) return;
                var files = Array.prototype.slice.call(inp.files || []);
                if (!files.length) return;
                for (var ri = 0; ri < files.length; ri++) window.__museRefUploadSet['name:' + files[ri].name] = true;
                var total = files.reduce(function(s, f) { return s + (f.size || 0); }, 0);
                if (total <= BATAS_BYTE) return;
                ev.preventDefault(); ev.stopPropagation(); ev.stopImmediatePropagation();
                tampilToast('Mengompres gambar agar di bawah batas 8 MiB Muse...');
                Promise.all(files.map(kompres)).then(function(hasil) {
                    var tb = hasil.reduce(function(s, f) { return s + (f.size || 0); }, 0);
                    if (tb > BATAS_BYTE) {
                        inp.value = '';
                        tampilToast('Upload ditolak: ' + (tb / 1048576).toFixed(1) + ' MiB (> 8 MiB).');
                        return;
                    }
                    try {
                        var dt = new DataTransfer();
                        for (var i = 0; i < hasil.length; i++) dt.items.add(hasil[i]);
                        inp.files = dt.files;
                        inp.__museLewatGuard = true;
                        inp.dispatchEvent(new Event('change', { bubbles: true }));
                        setTimeout(function() { inp.__museLewatGuard = false; }, 120);
                        tampilToast('Dikompres menjadi ' + (tb / 1048576).toFixed(1) + ' MiB.');
                    } catch (_) {
                        tampilToast('Upload terlalu besar (>8 MiB).');
                    }
                });
            }, true);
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

                    var teksAll = document.body ? (document.body.innerText || '') : '';
                    var limitVideoAktif = false;
                    var infoLimitVideo = '';
                    var reVideo = /(video\s+(?:generation\s+)?limit|7[- ]?day\s+video|weekly\s+video\s+limit|reached\s+your\s+video|limit\s+(?:pembuatan\s+|generasi\s+)?video|batas\s+(?:pembuatan\s+|generasi\s+)?video|kuota\s+video\s+habis|视频生成.{0,8}(?:限制|上限|用完)|7\s*天.{0,6}视频|비디오\s*생성\s*(?:한도|제한)|7일.{0,6}비디오)/i;
                    var barisAll = teksAll.split('\n');
                    for (var bi = 0; bi < barisAll.length && bi < 400; bi++) {
                        var bt = barisAll[bi].trim();
                        if (bt && bt.length <= 220 && reVideo.test(bt)) {
                            limitVideoAktif = true;
                            infoLimitVideo = bt.slice(0, 120);
                            break;
                        }
                    }
                    var jumlahTugasTerjadwal = 0;
                    var mTasks = teksAll.match(/(?:scheduled\s+tasks?|upcoming|goals?)[^\n]{0,20}(\d{1,3})/i);
                    if (mTasks) jumlahTugasTerjadwal = parseInt(mTasks[1], 10) || 0;
                    var konektorList = [];
                    var kamusKonektor = ['WhatsApp', 'Gmail', 'Google Calendar', 'Instagram', 'Slack', 'Shopify', 'Stripe', 'Notion', 'Canva', 'Zoom', 'DoorDash', 'Grubhub', 'Uber Eats'];
                    for (var ki = 0; ki < kamusKonektor.length; ki++) {
                        if (teksAll.indexOf(kamusKonektor[ki]) >= 0) konektorList.push(kamusKonektor[ki]);
                    }
                    var izinTerdeteksi = '';
                    if (/always\s+allow|selalu\s+izinkan/i.test(teksAll)) izinTerdeteksi = 'Always allow';
                    else if (/always\s+ask|selalu\s+tanya/i.test(teksAll)) izinTerdeteksi = 'Always ask';
                    var interestsIklanAktif = null;
                    var switches = document.querySelectorAll('[role="switch"], input[type="checkbox"]');
                    for (var si = 0; si < switches.length; si++) {
                        var sw = switches[si];
                        var wadahSw = sw.closest('label, section, div');
                        var teksSw = wadahSw ? (wadahSw.innerText || '') : '';
                        if (/interests/i.test(teksSw) && /ads?|iklan|personaliz/i.test(teksSw)) {
                            var ac = sw.getAttribute('aria-checked');
                            if (ac === 'true' || sw.checked === true) interestsIklanAktif = true;
                            else if (ac === 'false' || sw.checked === false) interestsIklanAktif = false;
                            break;
                        }
                    }
                    var mediaTerakhirUrl = '';
                    var refSet = window.__museRefUploadSet || {};
                    var mediaEls = document.querySelectorAll('video source, video, img');
                    for (var mi = mediaEls.length - 1; mi >= 0; mi--) {
                        var me = mediaEls[mi];
                        var msrc = me.currentSrc || me.src || '';
                        if (!msrc || msrc.indexOf('http') !== 0 || refSet[msrc]) continue;
                        if (me.tagName === 'IMG') {
                            if (/avatar|profile|logo|favicon|\.svg|googleusercontent|fbcdn|gravatar/i.test(msrc)) continue;
                            var mr = me.getBoundingClientRect();
                            if (mr.width < 180 || mr.height < 140) continue;
                        }
                        mediaTerakhirUrl = msrc.slice(0, 512);
                        break;
                    }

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
                        avatarUrl: avatarUrl,
                        limitVideoAktif: limitVideoAktif,
                        infoLimitVideo: infoLimitVideo,
                        jumlahTugasTerjadwal: jumlahTugasTerjadwal,
                        daftarKonektorTerdeteksi: konektorList,
                        izinTerdeteksi: izinTerdeteksi,
                        interestsIklanAktif: interestsIklanAktif,
                        mediaTerakhirUrl: mediaTerakhirUrl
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

    const val SKRIP_DRIVER_CHAT_MUSE = """
        (function() {
            if (window.__museDriverChatTerpasang) return;
            window.__museDriverChatTerpasang = true;

            function elemenTerlihat(el) {
                if (!el || el.disabled) return false;
                var st = window.getComputedStyle(el);
                if (!st || st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity || '1') < 0.05) return false;
                var r = el.getBoundingClientRect();
                return r.width > 16 && r.height > 12;
            }

            function cariInputChat() {
                var kandidat = Array.from(document.querySelectorAll('textarea, [contenteditable="true"], [role="textbox"]'));
                var terbaik = null;
                var skorTerbaik = -1;
                var h = window.innerHeight || 1920;
                for (var i = 0; i < kandidat.length; i++) {
                    var el = kandidat[i];
                    if (!elemenTerlihat(el)) continue;
                    var tipe = (el.getAttribute('type') || '').toLowerCase();
                    if (tipe === 'search' || tipe === 'password') continue;
                    var ph = (el.getAttribute('placeholder') || el.getAttribute('aria-label') || '').toLowerCase();
                    var r = el.getBoundingClientRect();
                    var skor = 0;
                    if (r.bottom > h * 0.45) skor += 100;
                    if (/pesan|message|ask|tanya|chat|prompt|type|kirim/.test(ph)) skor += 80;
                    if (el.tagName === 'TEXTAREA') skor += 40;
                    skor += Math.min(r.width / 20, 40);
                    if (skor > skorTerbaik) {
                        skorTerbaik = skor;
                        terbaik = el;
                    }
                }
                return terbaik;
            }

            function bacaNilaiInput(el) {
                if (!el) return '';
                if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') return (el.value || '');
                return (el.innerText || el.textContent || '');
            }

            function isiInputReact(el, teks) {
                el.focus();
                if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                    var proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
                    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (desc && typeof desc.set === 'function') {
                        desc.set.call(el, teks);
                    } else {
                        el.value = teks;
                    }
                    try {
                        el.dispatchEvent(new InputEvent('input', { bubbles: true, inputType: 'insertText', data: teks }));
                    } catch (_) {
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                    }
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                } else {
                    try {
                        var sel = window.getSelection();
                        var range = document.createRange();
                        range.selectNodeContents(el);
                        sel.removeAllRanges();
                        sel.addRange(range);
                        document.execCommand('insertText', false, teks);
                    } catch (_) {
                        el.textContent = teks;
                    }
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                }
            }

            function cariTombolKirim(elInput) {
                var rInput = elInput.getBoundingClientRect();
                var wadah = elInput.closest('form') || elInput.parentElement;
                for (var step = 0; step < 4 && wadah; step++) {
                    var btns = Array.from(wadah.querySelectorAll('button, [role="button"]')).filter(function(b) {
                        if (!elemenTerlihat(b)) return false;
                        if (b.getAttribute('aria-disabled') === 'true') return false;
                        var label = (b.getAttribute('aria-label') || b.getAttribute('title') || b.textContent || '').toLowerCase();
                        if (/attach|lampir|upload|mic|voice|suara|record|rekam|stop|henti|cancel|batal|plus|add|menu/.test(label)) return false;
                        return true;
                    });
                    var eksplicit = btns.find(function(b) {
                        var label = (b.getAttribute('aria-label') || b.getAttribute('title') || b.textContent || '').toLowerCase();
                        var tp = (b.getAttribute('type') || '').toLowerCase();
                        return tp === 'submit' || /send|kirim|submit/.test(label);
                    });
                    if (eksplicit) return eksplicit;
                    var kanan = btns.filter(function(b) {
                        var rb = b.getBoundingClientRect();
                        return rb.left >= rInput.right - 90 && rb.bottom >= rInput.top - 40 && rb.top <= rInput.bottom + 40;
                    });
                    if (kanan.length > 0) {
                        kanan.sort(function(a, b) { return b.getBoundingClientRect().right - a.getBoundingClientRect().right; });
                        return kanan[0];
                    }
                    wadah = wadah.parentElement;
                }
                return null;
            }

            function picuEnter(elInput) {
                var evOpts = { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true };
                elInput.dispatchEvent(new KeyboardEvent('keydown', evOpts));
                elInput.dispatchEvent(new KeyboardEvent('keypress', evOpts));
                elInput.dispatchEvent(new KeyboardEvent('keyup', evOpts));
            }

            function cariTombolStop() {
                var h = window.innerHeight || 1920;
                var btns = Array.from(document.querySelectorAll('button, [role="button"]'));
                return btns.find(function(b) {
                    if (!elemenTerlihat(b)) return false;
                    var r = b.getBoundingClientRect();
                    if (r.top < h * 0.35) return false;
                    var label = (b.getAttribute('aria-label') || b.getAttribute('title') || b.textContent || '').toLowerCase();
                    return /\b(stop|henti|hentikan|cancel|batal|interrupt)\b/.test(label);
                }) || null;
            }

            function kumpulkanFeedTeks(elInput) {
                var mainEl = document.querySelector('main') || document.body;
                var rInput = elInput ? elInput.getBoundingClientRect() : null;
                var batasBawah = rInput ? (rInput.top - 6) : ((window.innerHeight || 1920) - 90);
                var batasAtas = 58;
                var spesifik = Array.from(mainEl.querySelectorAll('article, [data-message-author-role], [data-role], [class*="message"], [class*="prose"], [class*="markdown"]'));
                var kandidat = spesifik.length > 0 ? spesifik : Array.from(mainEl.querySelectorAll('main > div > div'));
                var hasil = [];
                var dilihat = new Set();
                for (var i = 0; i < kandidat.length; i++) {
                    var el = kandidat[i];
                    if (elInput && (el === elInput || el.contains(elInput) || elInput.contains(el))) continue;
                    var r = el.getBoundingClientRect();
                    if (r.height < 14 || r.width < 40) continue;
                    if (r.bottom < batasAtas || r.top > batasBawah) continue;
                    var parentMasuk = false;
                    for (var j = 0; j < hasil.length; j++) {
                        if (hasil[j].el.contains(el)) { parentMasuk = true; break; }
                    }
                    if (parentMasuk) continue;
                    var txt = (el.innerText || '').trim();
                    if (!txt || txt.length < 2) continue;
                    if (!dilihat.has(txt)) {
                        dilihat.add(txt);
                        hasil.push({ el: el, text: txt, top: r.top });
                    }
                }
                if (hasil.length === 0) {
                    var raw = (mainEl.innerText || '').trim();
                    return raw ? [{ text: raw, top: 100 }] : [];
                }
                hasil.sort(function(a, b) { return a.top - b.top; });
                return hasil.map(function(x) { return { text: x.text, top: x.top }; });
            }

            function ambilTeksUtama() {
                var mainEl = document.querySelector('main') || document.body;
                return (mainEl ? (mainEl.innerText || '') : '').trim();
            }

            function bersihkanBalasanAsisten(kandidat, promptTeks) {
                var clean = (kandidat || '').trim();
                var pTrim = (promptTeks || '').trim();
                if (!clean) return '';
                if (clean === pTrim) return '';
                if (pTrim && clean.indexOf(pTrim) >= 0) {
                    var parts = clean.split(pTrim);
                    var ekor = (parts[parts.length - 1] || '').trim();
                    if (ekor.length >= 2) clean = ekor;
                }
                clean = clean.replace(/^(?:Salin|Copy|Regenerate|Ulangi|Like|Dislike|Edit)\s*$/gim, '').trim();
                return clean;
            }

            function ekstrakPenandaPrompt(promptTeks) {
                var baris = String(promptTeks || '').split(/\r?\n/).map(function(s) {
                    return s.trim();
                }).filter(function(s) { return s.length >= 10; });
                if (baris.length === 0) {
                    var pendek = String(promptTeks || '').trim();
                    return pendek ? [pendek] : [];
                }
                var daftar = [];
                daftar.push(baris[0].slice(0, 42));
                if (baris.length > 1) {
                    daftar.push(baris[baris.length - 1].slice(0, 42));
                }
                return daftar;
            }

            function cocokPenandaPrompt(teks, daftarPenanda) {
                var norm = (teks || '').replace(/\s+/g, ' ').trim();
                for (var i = 0; i < daftarPenanda.length; i++) {
                    var p = daftarPenanda[i].replace(/\s+/g, ' ').trim();
                    if (p.length >= 8 && norm.indexOf(p) >= 0) return true;
                }
                return false;
            }

            function apakahTeksOnboarding(teks) {
                var low = (teks || '').toLowerCase();
                return /tip \d\s*:|kamu bisa mengubah penampilanku|coba kasih aku kacamata hitam|change my appearance/.test(low);
            }

            window.__museKantorBatalToken = 0;

            window.__museKantorKirimDanPantau = function(reqId, promptTeks, autoApproveAktif) {
                var tokenSesi = ++window.__museKantorBatalToken;
                var timerId = null;

                function selesai(ok, teks, err) {
                    if (timerId) { clearInterval(timerId); timerId = null; }
                    if (window.MuseUnduhBridge && typeof window.MuseUnduhBridge.hasilChatKantor === 'function') {
                        window.MuseUnduhBridge.hasilChatKantor(reqId, Boolean(ok), String(teks || ''), String(err || ''));
                    }
                }

                var mulaiAt = Date.now();
                var feedSigSebelumnya = '';
                var feedStabilSejak = 0;

                function tungguSiap() {
                    if (tokenSesi !== window.__museKantorBatalToken) return;
                    if (window.__museAuthCheck && window.__museAuthCheck.status === 'invalid') {
                        selesai(false, '', 'Sesi akun perlu login ulang.');
                        return;
                    }
                    if (document.readyState !== 'complete' && Date.now() - mulaiAt < 12000) {
                        setTimeout(tungguSiap, 450);
                        return;
                    }
                    var elInput = cariInputChat();
                    if (!elInput) {
                        if (Date.now() - mulaiAt > 20000) {
                            selesai(false, '', 'Kotak input chat Muse tidak ditemukan pada halaman ini.');
                            return;
                        }
                        setTimeout(tungguSiap, 500);
                        return;
                    }
                    if ((window.__museChatInflight || 0) > 0 || cariTombolStop()) {
                        if (Date.now() - mulaiAt > 30000) {
                            selesai(false, '', 'Sesi Muse masih sibuk memproses chat sebelumnya.');
                            return;
                        }
                        feedStabilSejak = 0;
                        setTimeout(tungguSiap, 700);
                        return;
                    }

                    // Tunggu DOM chat & /api/messages selesai hidrasi dulu supaya thread lama tidak terbaca sebagai balasan baru.
                    var preFeed = kumpulkanFeedTeks(elInput);
                    var sigSekarang = preFeed.length + '|' + (preFeed.length > 0 ? preFeed[preFeed.length - 1].text.slice(-80) : '');
                    var now = Date.now();
                    if (sigSekarang !== feedSigSebelumnya || feedStabilSejak === 0) {
                        feedSigSebelumnya = sigSekarang;
                        feedStabilSejak = now;
                    }
                    var netDiamAwal = window.__museLastChatHttpAt ? (now - window.__museLastChatHttpAt) : 99999;
                    var wsDiamAwal = window.__museLastWsAt ? (now - window.__museLastWsAt) : 99999;
                    if ((now - feedStabilSejak < 1800 || netDiamAwal < 1500 || wsDiamAwal < 1000) && (now - mulaiAt < 10000)) {
                        setTimeout(tungguSiap, 450);
                        return;
                    }

                    var preFeedTexts = preFeed.map(function(x) { return x.text; });
                    var preFull = ambilTeksUtama();
                    var preLen = preFull.length;
                    var daftarPenanda = ekstrakPenandaPrompt(promptTeks);

                    isiInputReact(elInput, promptTeks);
                    setTimeout(function() {
                        if (tokenSesi !== window.__museKantorBatalToken) return;
                        var kirimAt = Date.now();
                        var btn = cariTombolKirim(elInput);
                        if (btn) btn.click(); else picuEnter(elInput);

                        setTimeout(function() {
                            if (tokenSesi !== window.__museKantorBatalToken) return;
                            if (bacaNilaiInput(elInput).trim().length > 0 && (window.__museChatInflight || 0) === 0) {
                                var btn2 = cariTombolKirim(elInput);
                                if (btn2) btn2.click(); else picuEnter(elInput);
                            }

                            var teksTerakhir = '';
                            var ubahTerakhirAt = kirimAt;
                            var pernahAktifJaringan = false;

                            timerId = setInterval(function() {
                                if (tokenSesi !== window.__museKantorBatalToken) {
                                    clearInterval(timerId);
                                    return;
                                }
                                if (window.__museAuthCheck && window.__museAuthCheck.status === 'invalid') {
                                    selesai(false, '', 'Sesi akun kedaluwarsa saat bekerja.');
                                    return;
                                }
                                if (autoApproveAktif && typeof window.__museScanAutoApprove === 'function') {
                                    try { window.__museScanAutoApprove(); } catch (_) {}
                                }

                                var inflight = window.__museChatInflight || 0;
                                var stopBtn = cariTombolStop();
                                if (inflight > 0 || stopBtn || (window.__museLastChatHttpAt || 0) > kirimAt || (window.__museLastWsAt || 0) > kirimAt) {
                                    pernahAktifJaringan = true;
                                }

                                var nowFeed = kumpulkanFeedTeks(elInput);
                                var idxPrompt = -1;
                                for (var pi = 0; pi < nowFeed.length; pi++) {
                                    var tPromptCheck = nowFeed[pi].text;
                                    if (preFeedTexts.indexOf(tPromptCheck) < 0 && cocokPenandaPrompt(tPromptCheck, daftarPenanda)) {
                                        idxPrompt = pi;
                                    }
                                }
                                if (idxPrompt >= 0) {
                                    pernahAktifJaringan = true;
                                }

                                var baruBlok = [];
                                var mulaiIdx = idxPrompt >= 0 ? (idxPrompt + 1) : 0;
                                for (var idx = mulaiIdx; idx < nowFeed.length; idx++) {
                                    var t = nowFeed[idx].text;
                                    if (preFeedTexts.indexOf(t) >= 0) continue;
                                    if (cocokPenandaPrompt(t, daftarPenanda) && t.length <= promptTeks.length + 60) continue;
                                    var b = bersihkanBalasanAsisten(t, promptTeks);
                                    if (!b || b.length < 2) continue;
                                    if (idxPrompt < 0 && apakahTeksOnboarding(b)) continue;
                                    baruBlok.push(b);
                                }

                                var kandidat = '';
                                if (baruBlok.length > 0) {
                                    kandidat = baruBlok[baruBlok.length - 1];
                                } else if (pernahAktifJaringan) {
                                    var nowFull = ambilTeksUtama();
                                    if (nowFull.length > preLen) {
                                        var potong = nowFull.slice(Math.max(0, preLen - 24));
                                        var bersihPotong = bersihkanBalasanAsisten(potong, promptTeks);
                                        if (bersihPotong && !apakahTeksOnboarding(bersihPotong)) {
                                            kandidat = bersihPotong;
                                        }
                                    }
                                }

                                if (kandidat && pernahAktifJaringan && kandidat !== teksTerakhir) {
                                    teksTerakhir = kandidat;
                                    ubahTerakhirAt = Date.now();
                                }

                                var nowPoll = Date.now();
                                var diamMs = nowPoll - ubahTerakhirAt;
                                var wsDiamMs = window.__museLastWsAt ? (nowPoll - window.__museLastWsAt) : 99999;
                                var netDiamMs = window.__museLastChatHttpAt ? (nowPoll - window.__museLastChatHttpAt) : 99999;

                                if (pernahAktifJaringan && teksTerakhir.length > 0 && inflight === 0 && !stopBtn && diamMs >= 2800 && netDiamMs >= 1800 && wsDiamMs >= 1200) {
                                    selesai(true, teksTerakhir, '');
                                    return;
                                }

                                if (nowPoll - kirimAt > 170000) {
                                    if (pernahAktifJaringan && teksTerakhir.length > 0) {
                                        selesai(true, teksTerakhir, '');
                                    } else {
                                        selesai(false, '', 'Batas waktu tunggu balasan Muse habis.');
                                    }
                                }
                            }, 650);
                        }, 420);
                    }, 180);
                }

                tungguSiap();
            };
        })();
    """
}
