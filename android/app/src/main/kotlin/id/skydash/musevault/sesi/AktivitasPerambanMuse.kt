package id.skydash.musevault.sesi

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.os.Message
import android.os.Process
import android.system.Os
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.net.InetSocketAddress
import java.net.Socket
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import id.skydash.musevault.MainActivity
import id.skydash.musevault.MuseApplication
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.core.PemilihMimeWeb
import id.skydash.musevault.core.PenguraiCookieSesi
import id.skydash.musevault.data.jaringan.JembatanProxyLokal
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.designsystem.BilahKacaMengambang
import id.skydash.musevault.designsystem.ChipStatusMuse
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TemaMuseVault
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.domain.model.ModePeramban
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

private data class PermintaanUnduhanTertunda(
    val url: String,
    val userAgent: String,
    val contentDisposition: String?,
    val mimeType: String?,
)

abstract class AktivitasPerambanMuse : ComponentActivity() {

    private var panggilanUploadFile: ValueCallback<Array<Uri>>? = null
    private var webViewUtama: WebView? = null
    private var webViewPopup: WebView? = null
    private var izinWebTertunda: PermissionRequest? = null
    private var unduhanTertunda: PermintaanUnduhanTertunda? = null
    private var idAkunAktif: String? = null
    private var jembatanProxy: JembatanProxyLokal? = null
    private var pemicuSegarkanSesi by mutableIntStateOf(0)
    private var modeAutoApproveTerkini: ModeAutoApprove? = null

    private val peluncurPilihFile = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { hasil ->
        val uris = PengelolaFileWebAndroid.ekstrakUriHasilPilihFile(hasil.resultCode, hasil.data)
        panggilanUploadFile?.onReceiveValue(uris)
        panggilanUploadFile = null
    }

    private val peluncurIzinMediaWeb = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { hasilIzin ->
        val permintaan = izinWebTertunda
        izinWebTertunda = null
        if (permintaan != null) {
            val diizinkan = hasilIzin.values.any { it }
            if (diizinkan) {
                permintaan.grant(permintaan.resources)
            } else {
                permintaan.deny()
            }
        }
    }

    private val peluncurIzinSimpanLama = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { diberikan ->
        val req = unduhanTertunda
        unduhanTertunda = null
        if (diberikan && req != null) {
            prosesUnduhanJaringan(req.url, req.userAgent, req.contentDisposition, req.mimeType)
        } else if (req != null) {
            Toast.makeText(this, "Izin penyimpanan ditolak", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val idAkun = intent.getStringExtra(KUNCI_ID_AKUN)
        val indeksSlot = intent.getIntExtra(KUNCI_INDEKS_SLOT, 0)
        val pakaiProxy = intent.getBooleanExtra(KUNCI_PAKAI_PROXY, false)

        if (idAkun.isNullOrBlank()) {
            super.onCreate(savedInstanceState)
            finish()
            return
        }
        idAkunAktif = idAkun

        if (pakaiProxy) {
            PembantuWebViewMuse.terapkanLingkunganUsSebelumWebView()
        }

        // WebView.setDataDirectorySuffix harus dipanggil tepat satu kali per proses sebelum instance WebView pertama dibuat.
        if (!PembantuWebViewMuse.pastikanDataDirectorySuffix(applicationContext, idAkun)) {
            super.onCreate(savedInstanceState)
            restartProsesUntukAkun(idAkun, indeksSlot, pakaiProxy)
            return
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val wadah = (application as MuseApplication).wadah

        setContent {
            val pengaturan by wadah.kelolaPengaturan.amati().collectAsStateWithLifecycle(
                initialValue = PengaturanAplikasi(),
            )
            val sistemGelap = isSystemInDarkTheme()
            val temaGelap = when (pengaturan.modeTema) {
                ModeTema.SISTEM -> sistemGelap
                ModeTema.TERANG -> false
                ModeTema.GELAP -> true
            }

            TemaMuseVault(temaGelap = temaGelap) {
                LayarPerambanSesi(
                    idAkun = idAkun,
                    indeksSlot = indeksSlot,
                    wadah = wadah,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val idBaru = intent.getStringExtra(KUNCI_ID_AKUN)
        val indeksBaru = intent.getIntExtra(KUNCI_INDEKS_SLOT, 0)
        val proxyBaru = intent.getBooleanExtra(KUNCI_PAKAI_PROXY, false)
        if (!idBaru.isNullOrBlank() && idBaru != idAkunAktif) {
            restartProsesUntukAkun(idBaru, indeksBaru, proxyBaru)
            return
        }
        setIntent(intent)
        pemicuSegarkanSesi++
    }

    override fun onResume() {
        super.onResume()
        val id = idAkunAktif ?: return
        val wadah = (application as MuseApplication).wadah
        lifecycleScope.launch {
            when (val hasil = wadah.gudangAkunLokal.ambilAkun(id)) {
                is Hasil.Gagal -> finishAndRemoveTask()
                is Hasil.Sukses -> {
                    val akun = hasil.data
                    val terpasang = withContext(Dispatchers.IO) {
                        PembantuWebViewMuse.bacaVersiCookieTerpasang(this@AktivitasPerambanMuse, id)
                    }
                    val cookieBerubah = akun.cookieSesiMentah.isNotBlank() && akun.cookieSesiVersi > terpasang
                    val modeBerubah = modeAutoApproveTerkini != null && modeAutoApproveTerkini != akun.modeAutoApprove
                    if (cookieBerubah || modeBerubah) {
                        pemicuSegarkanSesi++
                    }
                }
            }
        }
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        super.onPause()
    }

    private fun restartProsesUntukAkun(idAkun: String, indeksSlot: Int, pakaiProxy: Boolean) {
        val intentBaru = Intent(this, this::class.java).apply {
            putExtra(KUNCI_ID_AKUN, idAkun)
            putExtra(KUNCI_INDEKS_SLOT, indeksSlot)
            putExtra(KUNCI_PAKAI_PROXY, pakaiProxy)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(intentBaru)
        finish()
        Process.killProcess(Process.myPid())
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    private fun LayarPerambanSesi(
        idAkun: String,
        indeksSlot: Int,
        wadah: id.skydash.musevault.di.WadahAplikasi,
    ) {
        val token = LocalTokenMuse.current
        val scope = rememberCoroutineScope()

        var akunAktif by remember { mutableStateOf<AkunMuse?>(null) }
        var daftarSemuaAkun by remember { mutableStateOf<List<AkunMuse>>(emptyList()) }
        var statusMuatData by remember { mutableStateOf(true) }
        var pesanKesalahan by remember { mutableStateOf<String?>(null) }
        var progressHalaman by remember { mutableIntStateOf(0) }
        var sedangMemuatHalaman by remember { mutableStateOf(true) }
        var proxySiap by remember { mutableStateOf(false) }
        var modeDesktop by remember { mutableStateOf(true) }
        var modeAutoApprove by remember { mutableStateOf(ModeAutoApprove.MATI) }
        var bilahDiperluas by remember { mutableStateOf(false) }
        var lembarPindahAkun by remember { mutableStateOf(false) }
        var tampilPopupOAuth by remember { mutableStateOf(false) }
        var pesanProxy by remember { mutableStateOf<String?>(null) }
        var sedangPakaiRelayLokal by remember { mutableStateOf(false) }
        var sudahFallbackProxyLangsung by remember { mutableStateOf(false) }
        var kunciUlangRenderer by remember { mutableIntStateOf(0) }
        val petaResource by wadah.penyimpanResourceMuse.amatiSemuaResource().collectAsStateWithLifecycle(initialValue = emptyMap())
        val pathAvatarAktif = petaResource[idAkun]?.pathAvatarLokal.orEmpty()
        val imeTerlihat = WindowInsets.isImeVisible

        LaunchedEffect(imeTerlihat) {
            if (imeTerlihat) {
                delay(90L)
                webViewUtama?.evaluateJavascript(
                    "(function(){var el=document.activeElement;if(el&&el!==document.body&&typeof el.scrollIntoView==='function'){el.scrollIntoView({block:'nearest',inline:'nearest'});}})();",
                    null,
                )
            }
        }

        LaunchedEffect(idAkun, pemicuSegarkanSesi) {
            if (akunAktif == null) {
                statusMuatData = true
            }
            sudahFallbackProxyLangsung = false
            when (val hasilAkun = wadah.gudangAkunLokal.ambilAkun(idAkun)) {
                is Hasil.Sukses -> {
                    val akun = hasilAkun.data
                    val sudahAdaWebView = webViewUtama != null
                    akunAktif = akun
                    modeDesktop = akun.modePeramban == ModePeramban.DESKTOP
                    modeAutoApprove = akun.modeAutoApprove
                    modeAutoApproveTerkini = akun.modeAutoApprove
                    val semua = wadah.gudangAkunLokal.ambilSemuaAkun()
                    if (semua is Hasil.Sukses) {
                        daftarSemuaAkun = semua.data
                    }
                    val (jumlahCookieDiterapkan, semuaKedaluwarsa) = PembantuWebViewMuse.terapkanCookieImporJikaPerlu(
                        this@AktivitasPerambanMuse,
                        akun,
                        webViewUtama,
                    )
                    if (semuaKedaluwarsa) {
                        Toast.makeText(
                            this@AktivitasPerambanMuse,
                            "Semua cookie impor sudah kedaluwarsa. Salin cookie baru.",
                            Toast.LENGTH_LONG,
                        ).show()
                    } else if (jumlahCookieDiterapkan > 0) {
                        Toast.makeText(
                            this@AktivitasPerambanMuse,
                            "$jumlahCookieDiterapkan cookie sesi diterapkan",
                            Toast.LENGTH_SHORT,
                        ).show()
                        if (sudahAdaWebView) {
                            if (akun.proxy.aktif) {
                                webViewUtama?.loadUrl(
                                    akun.urlAwal,
                                    mapOf("Accept-Language" to "en-US,en;q=0.9"),
                                )
                            } else {
                                webViewUtama?.loadUrl(akun.urlAwal)
                            }
                        }
                    }
                    PembantuWebViewMuse.terapkanProxyAkun(akun.proxy) { siap, info, pakaiRelay ->
                        sedangPakaiRelayLokal = pakaiRelay
                        proxySiap = siap
                        pesanProxy = info
                        if (!siap) {
                            pesanKesalahan = info ?: "Gagal mengaktifkan proxy akun."
                        }
                    }
                    statusMuatData = false
                }
                is Hasil.Gagal -> {
                    pesanKesalahan = hasilAkun.kesalahan.pesan
                    statusMuatData = false
                }
            }
        }

        LaunchedEffect(idAkun, modeAutoApprove, proxySiap) {
            val akun = akunAktif ?: return@LaunchedEffect
            if (!proxySiap) return@LaunchedEffect
            while (true) {
                val wv = webViewUtama
                if (wv != null && PemilihMimeWeb.apakahOriginMuseDipercaya(wv.url)) {
                    PembantuWebViewMuse.jalankanScanDanKurasAutoApprove(
                        webView = wv,
                        akun = akun,
                        mode = modeAutoApprove,
                        tersembunyi = false,
                        penyimpanLog = wadah.penyimpanLogAutoApprove,
                    )
                }
                delay(3_000L)
            }
        }

        BackHandler {
            val popup = webViewPopup
            val utama = webViewUtama
            when {
                popup != null -> {
                    tampilPopupOAuth = false
                    popup.destroy()
                    webViewPopup = null
                }
                utama != null && utama.canGoBack() -> utama.goBack()
                else -> kembaliKeBrankas()
            }
        }

        Scaffold(
            containerColor = token.latarUtama,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .windowInsetsPadding(
                        WindowInsets.imeAnimationTarget
                            .union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Bottom),
                    ),
            ) {
                when {
                    statusMuatData -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = token.aksenUtama)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Menyiapkan ruang sesi terisolasi...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = token.teksSekunder,
                                )
                            }
                        }
                    }

                    pesanKesalahan != null || akunAktif == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = pesanKesalahan ?: "Akun tidak ditemukan.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = token.merahTeks,
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    id.skydash.musevault.designsystem.TombolSekunderMuse(
                                        teks = "Coba Lagi",
                                        saatKlik = {
                                            pesanKesalahan = null
                                            pemicuSegarkanSesi++
                                        },
                                    )
                                    TombolUtamaMuse(
                                        teks = "Kembali ke Brankas",
                                        saatKlik = ::kembaliKeBrankas,
                                    )
                                }
                            }
                        }
                    }

                    proxySiap -> {
                        val akun = akunAktif!!
                        androidx.compose.runtime.key(kunciUlangRenderer) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    try {
                                        buatWebViewTerisolasi(
                                            konteks = ctx,
                                            akun = akun,
                                            awalDesktop = modeDesktop,
                                            saatProgress = { p ->
                                                progressHalaman = p
                                                sedangMemuatHalaman = p in 1..99
                                            },
                                            saatPopupOAuth = { popupView ->
                                                webViewPopup = popupView
                                                tampilPopupOAuth = true
                                            },
                                            saatTutupPopupOAuth = {
                                                tampilPopupOAuth = false
                                                webViewPopup?.destroy()
                                                webViewPopup = null
                                            },
                                            saatRendererMati = {
                                                Toast.makeText(
                                                    this@AktivitasPerambanMuse,
                                                    "Proses WebView dimuat ulang otomatis.",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                                kunciUlangRenderer++
                                            },
                                            saatGagalProxyUtama = { urlGagal, ringkasanError ->
                                                if (akun.proxy.aktif &&
                                                    akun.proxy.jenis == JenisProxy.HTTP &&
                                                    sedangPakaiRelayLokal &&
                                                    !sudahFallbackProxyLangsung
                                                ) {
                                                    sudahFallbackProxyLangsung = true
                                                    scope.launch {
                                                        PembantuWebViewMuse.terapkanProxyLangsungHttp(akun.proxy) { info ->
                                                            sedangPakaiRelayLokal = false
                                                            pesanProxy = info
                                                            val target = urlGagal ?: akun.urlAwal
                                                            webViewUtama?.loadUrl(
                                                                target,
                                                                mapOf("Accept-Language" to "en-US,en;q=0.9"),
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    val detailRelay = PenjagaProsesWebView.jembatanProxyAktif?.kesalahanTerakhir
                                                    val infoTambahan = if (detailRelay.isNullOrBlank()) {
                                                        ringkasanError
                                                    } else {
                                                        "$ringkasanError ($detailRelay)"
                                                    }
                                                    Toast.makeText(
                                                        this@AktivitasPerambanMuse,
                                                        "Koneksi proxy gagal: $infoTambahan",
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                            },
                                        ).also { wv ->
                                            webViewUtama = wv
                                            PenjagaProsesWebView.webViewVisual = WeakReference(wv)
                                            if (akun.proxy.aktif) {
                                                wv.loadUrl(akun.urlAwal, mapOf("Accept-Language" to "en-US,en;q=0.9"))
                                            } else {
                                                wv.loadUrl(akun.urlAwal)
                                            }
                                        }
                                    } catch (galatWeb: Throwable) {
                                        val pesanAsli = galatWeb.message.orEmpty()
                                        val slotPemilik = Regex("sesi_(\\d+)")
                                            .find(pesanAsli)
                                            ?.groupValues
                                            ?.getOrNull(1)
                                            ?.toIntOrNull()
                                        if (slotPemilik != null && slotPemilik != indeksSlot) {
                                            runOnUiThread {
                                                wadah.peluncurSesi.bukaLangsungDiSlot(idAkun, slotPemilik, akun.proxy.aktif)
                                                finishAndRemoveTask()
                                                Process.killProcess(Process.myPid())
                                            }
                                        } else {
                                            pesanKesalahan = "WebView gagal dimuat (${pesanAsli.take(72)}). Silakan Coba Lagi."
                                        }
                                        android.view.View(ctx)
                                    }
                                },
                                update = { view ->
                                    val wv = view as? WebView ?: return@AndroidView
                                    val uaTarget = if (modeDesktop) {
                                        KonstantaMuse.USER_AGENT_DESKTOP
                                    } else {
                                        KonstantaMuse.bersihkanUserAgentWebView(WebSettings.getDefaultUserAgent(wv.context))
                                    }
                                    if (wv.settings.userAgentString != uaTarget) {
                                        wv.settings.userAgentString = uaTarget
                                        if (modeDesktop) {
                                            wv.settings.useWideViewPort = true
                                            wv.settings.loadWithOverviewMode = true
                                        }
                                    }
                                },
                            )
                        }

                        if (sedangMemuatHalaman) {
                            LinearProgressIndicator(
                                progress = { progressHalaman / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter),
                                color = token.aksenUtama,
                                trackColor = token.kartuSekunder,
                            )
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val densitas = LocalDensity.current
                            val lebarKontainerPx = with(densitas) { maxWidth.toPx() }
                            val tinggiKontainerPx = with(densitas) { maxHeight.toPx() }
                            val marginPx = with(densitas) { 12.dp.toPx() }
                            val prefsFab = remember { getSharedPreferences("musevault_fab_pos", MODE_PRIVATE) }

                            var diKanan by remember { mutableStateOf(prefsFab.getBoolean("di_kanan", true)) }
                            var fraksiY by remember { mutableFloatStateOf(prefsFab.getFloat("fraksi_y", 0.76f).coerceIn(0.06f, 0.88f)) }
                            var lebarPanelPx by remember { mutableFloatStateOf(with(densitas) { 200.dp.toPx() }) }
                            var tinggiPanelPx by remember { mutableFloatStateOf(with(densitas) { 56.dp.toPx() }) }
                            var sedangGeser by remember { mutableStateOf(false) }
                            var geserManualX by remember { mutableFloatStateOf(0f) }
                            var geserManualY by remember { mutableFloatStateOf(0f) }

                            val batasMaksX = (lebarKontainerPx - lebarPanelPx - marginPx).coerceAtLeast(marginPx)
                            val batasMaksY = (tinggiKontainerPx - tinggiPanelPx - marginPx).coerceAtLeast(marginPx)
                            val targetDockX = if (sedangGeser) {
                                geserManualX.coerceIn(marginPx, batasMaksX)
                            } else {
                                if (diKanan) batasMaksX else marginPx
                            }
                            val targetDockY = if (sedangGeser) {
                                geserManualY.coerceIn(marginPx, batasMaksY)
                            } else {
                                (tinggiKontainerPx * fraksiY).coerceIn(marginPx, batasMaksY)
                            }

                            val offsetDockAnim by animateIntOffsetAsState(
                                targetValue = IntOffset(targetDockX.roundToInt(), targetDockY.roundToInt()),
                                animationSpec = spring(
                                    dampingRatio = 0.76f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "posisiKapsulWebView",
                            )
                            val bukaKeAtas = targetDockY > (tinggiKontainerPx * 0.45f)

                            Column(
                                modifier = Modifier
                                    .offset {
                                        if (sedangGeser) {
                                            IntOffset(targetDockX.roundToInt(), targetDockY.roundToInt())
                                        } else {
                                            offsetDockAnim
                                        }
                                    }
                                    .onSizeChanged { ukuran ->
                                        lebarPanelPx = ukuran.width.toFloat()
                                        tinggiPanelPx = ukuran.height.toFloat()
                                    },
                                horizontalAlignment = if (diKanan) Alignment.End else Alignment.Start,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val panelToolbar: @Composable () -> Unit = {
                                    AnimatedVisibility(visible = bilahDiperluas) {
                                        BilahKacaMengambang {
                                            IconButton(
                                                onClick = ::kembaliKeBrankas,
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Home,
                                                    contentDescription = "Kembali ke Brankas",
                                                    tint = token.teksUtama,
                                                )
                                            }
                                            IconButton(
                                                onClick = { webViewUtama?.reload() },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = "Muat ulang halaman",
                                                    tint = token.teksUtama,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    modeDesktop = !modeDesktop
                                                    webViewUtama?.reload()
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (modeDesktop) Icons.Rounded.PhoneAndroid else Icons.Rounded.Computer,
                                                    contentDescription = if (modeDesktop) "Pindah ke mode mobile" else "Pindah ke mode desktop",
                                                    tint = token.aksenTint,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        val ambil = wadah.gudangAkunLokal.ambilSemuaAkun()
                                                        if (ambil is Hasil.Sukses) {
                                                            daftarSemuaAkun = ambil.data
                                                        }
                                                        lembarPindahAkun = true
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapHoriz,
                                                    contentDescription = "Pindah ke akun lain",
                                                    tint = token.teksUtama,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val urutan = ModeAutoApprove.entries
                                                    val berikutnya = urutan[(urutan.indexOf(modeAutoApprove) + 1) % urutan.size]
                                                    modeAutoApprove = berikutnya
                                                    modeAutoApproveTerkini = berikutnya
                                                    val akunSekarang = akunAktif
                                                    if (akunSekarang != null) {
                                                        val baru = akunSekarang.copy(modeAutoApprove = berikutnya)
                                                        akunAktif = baru
                                                        scope.launch {
                                                            wadah.simpanAkun(baru)
                                                            webViewUtama?.let { wv ->
                                                                PembantuWebViewMuse.jalankanScanDanKurasAutoApprove(
                                                                    webView = wv,
                                                                    akun = baru,
                                                                    mode = berikutnya,
                                                                    tersembunyi = false,
                                                                    penyimpanLog = wadah.penyimpanLogAutoApprove,
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Toast.makeText(
                                                        this@AktivitasPerambanMuse,
                                                        "Auto-Approve: ${berikutnya.label}",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Shield,
                                                    contentDescription = "Mode Auto-Approve ${modeAutoApprove.label}",
                                                    tint = when (modeAutoApprove) {
                                                        ModeAutoApprove.MATI -> token.teksSekunder
                                                        ModeAutoApprove.TERFILTER -> token.hijauTeks
                                                        ModeAutoApprove.PENUH -> token.amberTeks
                                                    },
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    bilahDiperluas = false
                                                    PembantuWebViewMuse.hapusPenandaCookieSync(this@AktivitasPerambanMuse, idAkun)
                                                    WebStorage.getInstance().deleteAllData()
                                                    CookieManager.getInstance().removeAllCookies {
                                                        CookieManager.getInstance().flush()
                                                        if (akun.proxy.aktif) {
                                                            webViewUtama?.loadUrl(
                                                                akun.urlAwal,
                                                                mapOf("Accept-Language" to "en-US,en;q=0.9"),
                                                            )
                                                        } else {
                                                            webViewUtama?.loadUrl(akun.urlAwal)
                                                        }
                                                        Toast.makeText(
                                                            this@AktivitasPerambanMuse,
                                                            "Cookie sesi dibersihkan dan dimuat ulang.",
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.RestartAlt,
                                                    contentDescription = "Reset cookie sesi ini",
                                                    tint = token.amberTeks,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        wadah.kelolaSesi.tidurkanSesi(idAkun)
                                                        kembaliKeBrankas()
                                                        finishAndRemoveTask()
                                                        Process.killProcess(Process.myPid())
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Bedtime,
                                                    contentDescription = "Tidurkan sesi dan bebaskan RAM",
                                                    tint = token.merahTeks,
                                                )
                                            }
                                        }
                                    }
                                }

                                if (bukaKeAtas) {
                                    panelToolbar()
                                }

                                BilahKacaMengambang(
                                    modifier = Modifier
                                        .pointerInput(lebarKontainerPx, tinggiKontainerPx, lebarPanelPx, tinggiPanelPx) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    val xAwal = if (diKanan) batasMaksX else marginPx
                                                    val yAwal = (tinggiKontainerPx * fraksiY).coerceIn(marginPx, batasMaksY)
                                                    geserManualX = xAwal
                                                    geserManualY = yAwal
                                                    sedangGeser = true
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    geserManualX = (geserManualX + dragAmount.x).coerceIn(marginPx, batasMaksX)
                                                    geserManualY = (geserManualY + dragAmount.y).coerceIn(marginPx, batasMaksY)
                                                },
                                                onDragEnd = {
                                                    val tengahHandle = geserManualX + (lebarPanelPx / 2f)
                                                    diKanan = tengahHandle >= (lebarKontainerPx / 2f)
                                                    fraksiY = if (tinggiKontainerPx > 0f) {
                                                        (geserManualY / tinggiKontainerPx).coerceIn(0.06f, 0.88f)
                                                    } else {
                                                        0.76f
                                                    }
                                                    sedangGeser = false
                                                    prefsFab.edit()
                                                        .putBoolean("di_kanan", diKanan)
                                                        .putFloat("fraksi_y", fraksiY)
                                                        .apply()
                                                },
                                                onDragCancel = {
                                                    sedangGeser = false
                                                },
                                            )
                                        }
                                        .clickable { bilahDiperluas = !bilahDiperluas },
                                ) {
                                    AvatarAkunMuse(
                                        nama = akun.alias,
                                        warnaHex = akun.warnaPenanda.kodeHex,
                                        aktif = true,
                                        pathAvatarLokal = pathAvatarAktif,
                                        ukuran = 34.dp,
                                    )
                                    Column(modifier = Modifier.width(102.dp)) {
                                        Text(
                                            text = akun.alias,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = token.teksUtama,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = pesanProxy ?: "Slot ${indeksSlot + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = token.teksSekunder,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (bilahDiperluas) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = if (bilahDiperluas) "Tutup kontrol sesi" else "Buka kontrol sesi",
                                        tint = token.teksUtama,
                                    )
                                }

                                if (!bukaKeAtas) {
                                    panelToolbar()
                                }
                            }
                        }
                    }
                }
            }
        }

        if (tampilPopupOAuth && webViewPopup != null) {
            Dialog(
                onDismissRequest = {
                    tampilPopupOAuth = false
                    webViewPopup?.destroy()
                    webViewPopup = null
                },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(token.latarUtama)
                        .statusBarsPadding()
                        .windowInsetsPadding(
                            WindowInsets.imeAnimationTarget
                                .union(WindowInsets.navigationBars)
                                .only(WindowInsetsSides.Bottom),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Verifikasi Login Terisolasi",
                            style = MaterialTheme.typography.titleMedium,
                            color = token.teksUtama,
                        )
                        IconButton(
                            onClick = {
                                tampilPopupOAuth = false
                                webViewPopup?.destroy()
                                webViewPopup = null
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup jendela login", tint = token.teksUtama)
                        }
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { webViewPopup!! },
                    )
                }
            }
        }

        if (lembarPindahAkun) {
            ModalBottomSheet(
                onDismissRequest = { lembarPindahAkun = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = token.kartuUtama,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Text(
                        text = "Pindah Akun Muse",
                        style = MaterialTheme.typography.headlineSmall,
                        color = token.teksUtama,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Setiap akun berjalan pada proses dan direktori data terpisah.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = token.teksSekunder,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(daftarSemuaAkun, key = { it.id }) { target ->
                            val sedangIni = target.id == idAkun
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sedangIni) token.kartuSekunder else token.latarUtama)
                                    .clickable(enabled = !sedangIni) {
                                        lembarPindahAkun = false
                                        scope.launch {
                                            when (val hasil = wadah.peluncurSesi.bukaAkunDiSlotTerisolasi(target.id)) {
                                                is Hasil.Sukses -> Unit
                                                is Hasil.Gagal -> Toast.makeText(
                                                    this@AktivitasPerambanMuse,
                                                    hasil.kesalahan.pesan,
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvatarAkunMuse(
                                    nama = target.alias,
                                    warnaHex = target.warnaPenanda.kodeHex,
                                    aktif = sedangIni,
                                    pathAvatarLokal = petaResource[target.id]?.pathAvatarLokal.orEmpty(),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.alias,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = token.teksUtama,
                                    )
                                    Text(
                                        text = target.proxy.ringkasan(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = token.teksSekunder,
                                    )
                                }
                                if (sedangIni) {
                                    ChipStatusMuse(
                                        label = "Sedang Dibuka",
                                        ikon = Icons.Rounded.SwapHoriz,
                                        warnaTeks = token.hijauTeks,
                                        warnaLatar = token.hijauLatar,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            runCatching {
                webViewUtama?.clearCache(false)
                webViewPopup?.clearCache(false)
            }
        }
    }

    private fun buatWebViewTerisolasi(
        konteks: android.content.Context,
        akun: AkunMuse,
        awalDesktop: Boolean,
        saatProgress: (Int) -> Unit,
        saatPopupOAuth: (WebView) -> Unit,
        saatTutupPopupOAuth: () -> Unit,
        saatRendererMati: () -> Unit,
        saatGagalProxyUtama: (String?, String) -> Unit,
    ): WebView {
        return WebView(konteks).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                saveFormData = false
                @Suppress("DEPRECATION")
                databaseEnabled = true
                @Suppress("DEPRECATION")
                setGeolocationEnabled(false)
                allowFileAccess = false
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                userAgentString = if (awalDesktop) {
                    KonstantaMuse.USER_AGENT_DESKTOP
                } else {
                    KonstantaMuse.bersihkanUserAgentWebView(WebSettings.getDefaultUserAgent(konteks))
                }
            }

            PembantuWebViewMuse.terapkanSkripDokumenAwalMuse(konteks, this, akun.modeAutoApprove)
            if (akun.proxy.aktif) {
                PembantuWebViewMuse.terapkanSkripAntiBocorProxy(this)
            }

            addJavascriptInterface(JembatanUnduhBlob(), "MuseUnduhBridge")

            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                tanganiPermintaanUnduh(url, userAgent, contentDisposition, mimeType)
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    saatProgress(10)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    if (PemilihMimeWeb.apakahOriginMuseDipercaya(url)) {
                        (application as MuseApplication).wadah.penyimpanLogAutoApprove
                            .simpanUrlTerakhirMuse(akun.id, url)
                        view?.evaluateJavascript(PembantuWebViewMuse.SKRIP_PENANGKAP_BLOB, null)
                        view?.evaluateJavascript(PembantuWebViewMuse.SKRIP_EKSTRAK_RESOURCE, null)
                        view?.evaluateJavascript(
                            PembantuWebViewMuse.muatSkripAutoApprove(konteks, akun.modeAutoApprove),
                            null,
                        )
                    }
                    saatProgress(100)
                }

                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    runOnUiThread {
                        if (webViewUtama === view) {
                            webViewUtama = null
                            PenjagaProsesWebView.webViewVisual = null
                        }
                        view?.destroy()
                        saatRendererMati()
                    }
                    return true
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

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    super.onReceivedError(view, request, error)
                    val kode = error?.errorCode ?: 0
                    val deskripsi = error?.description?.toString().orEmpty()
                    Log.w(
                        TAG_WEB_DIAG,
                        "onReceivedError main=${request?.isForMainFrame} kode=$kode desc=$deskripsi url=${ringkasUrlAman(request?.url)}",
                    )
                    if (request?.isForMainFrame == true && akun.proxy.aktif) {
                        val terkaitProxy = kode == ERROR_CONNECT ||
                            kode == ERROR_PROXY_AUTHENTICATION ||
                            deskripsi.contains("ERR_PROXY", ignoreCase = true) ||
                            deskripsi.contains("ERR_TUNNEL", ignoreCase = true)
                        if (terkaitProxy) {
                            saatGagalProxyUtama(request.url?.toString(), deskripsi.ifBlank { "Kode $kode" })
                        }
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    val status = errorResponse?.statusCode ?: 0
                    Log.w(
                        TAG_WEB_DIAG,
                        "onReceivedHttpError status=$status main=${request?.isForMainFrame} method=${request?.method} url=${ringkasUrlAman(request?.url)}",
                    )
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    if (!PemilihMimeWeb.apakahSkemaInternal(uri.scheme) ||
                        !PemilihMimeWeb.apakahHostDalamAplikasi(uri.toString())
                    ) {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                        return true
                    }
                    return false
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (consoleMessage != null && (
                        consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR ||
                            consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.WARNING
                        )
                    ) {
                        val teks = consoleMessage.message().orEmpty().take(240)
                        val sumber = consoleMessage.sourceId()?.substringBefore('?').orEmpty().takeLast(60)
                        Log.w(
                            TAG_WEB_DIAG,
                            "JS[${consoleMessage.messageLevel()}] $sumber:${consoleMessage.lineNumber()} $teks",
                        )
                    }
                    return super.onConsoleMessage(consoleMessage)
                }

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    saatProgress(newProgress)
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val origin = request.origin?.toString()
                    if (!PemilihMimeWeb.apakahOriginMuseDipercaya(origin)) {
                        request.deny()
                        return
                    }
                    val perluIzinAndroid = mutableListOf<String>()
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources &&
                        ContextCompat.checkSelfPermission(
                            this@AktivitasPerambanMuse,
                            Manifest.permission.RECORD_AUDIO,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        perluIzinAndroid.add(Manifest.permission.RECORD_AUDIO)
                    }
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources &&
                        ContextCompat.checkSelfPermission(
                            this@AktivitasPerambanMuse,
                            Manifest.permission.CAMERA,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        perluIzinAndroid.add(Manifest.permission.CAMERA)
                    }

                    if (perluIzinAndroid.isEmpty()) {
                        request.grant(request.resources)
                    } else {
                        izinWebTertunda?.deny()
                        izinWebTertunda = request
                        peluncurIzinMediaWeb.launch(perluIzinAndroid.toTypedArray())
                    }
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    panggilanUploadFile?.onReceiveValue(null)
                    panggilanUploadFile = filePathCallback
                    val utamaIntent = PengelolaFileWebAndroid.buatIntentPemilihFile(fileChooserParams)
                    return runCatching {
                        peluncurPilihFile.launch(utamaIntent)
                        true
                    }.getOrElse {
                        val cadanganIntent = PengelolaFileWebAndroid.buatIntentCadanganDokumen(fileChooserParams)
                        runCatching {
                            peluncurPilihFile.launch(cadanganIntent)
                            true
                        }.getOrElse {
                            panggilanUploadFile = null
                            false
                        }
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                ): Boolean {
                    val popupWebView = WebView(konteks).apply {
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        @Suppress("DEPRECATION")
                        settings.databaseEnabled = true
                        @Suppress("DEPRECATION")
                        settings.setGeolocationEnabled(false)
                        settings.allowFileAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.userAgentString = if (awalDesktop) {
                            KonstantaMuse.USER_AGENT_DESKTOP
                        } else {
                            KonstantaMuse.bersihkanUserAgentWebView(WebSettings.getDefaultUserAgent(konteks))
                        }
                        if (akun.proxy.aktif) {
                            PembantuWebViewMuse.terapkanSkripAntiBocorProxy(this)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                CookieManager.getInstance().flush()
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

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return false
                                return if (PemilihMimeWeb.apakahSkemaInternal(uri.scheme) &&
                                    PemilihMimeWeb.apakahHostDalamAplikasi(uri.toString())
                                ) {
                                    false
                                } else {
                                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    true
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onCloseWindow(window: WebView?) {
                                saatTutupPopupOAuth()
                            }
                        }
                    }
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    transport.webView = popupWebView
                    resultMsg.sendToTarget()
                    saatPopupOAuth(popupWebView)
                    return true
                }
            }
        }
    }

    private fun tanganiPermintaanUnduh(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        if (url.startsWith("blob:")) {
            val wv = webViewUtama ?: return
            if (!PemilihMimeWeb.apakahOriginMuseDipercaya(wv.url)) {
                Toast.makeText(this, "Unduhan blob dibatasi untuk origin muse.ai.", Toast.LENGTH_SHORT).show()
                return
            }
            val urlAman = url.replace("\\", "\\\\").replace("'", "\\'")
            wv.evaluateJavascript(
                "(function(){if(window.__museKirimBlob){window.__museKirimBlob('$urlAman');}})();",
                null,
            )
            return
        }

        if (url.startsWith("data:")) {
            lifecycleScope.launch(Dispatchers.IO) {
                val nama = PengelolaFileWebAndroid.simpanDataUrlKeDownloads(this@AktivitasPerambanMuse, url)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@AktivitasPerambanMuse,
                        if (nama != null) "Tersimpan ke Downloads: $nama" else "Gagal menyimpan file data",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            unduhanTertunda = PermintaanUnduhanTertunda(url, userAgent, contentDisposition, mimeType)
            peluncurIzinSimpanLama.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }

        prosesUnduhanJaringan(url, userAgent, contentDisposition, mimeType)
    }

    private fun prosesUnduhanJaringan(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        val nama = PengelolaFileWebAndroid.mulaiUnduhJaringan(
            this,
            url,
            userAgent,
            contentDisposition,
            mimeType,
        )
        Toast.makeText(
            this,
            if (nama != null) "Mengunduh $nama ke folder Downloads" else "URL unduhan tidak didukung",
            Toast.LENGTH_SHORT,
        ).show()
    }

    private inner class JembatanUnduhBlob {
        @JavascriptInterface
        fun simpanDariBase64(namaFile: String, mimeType: String, base64Data: String) {
            runOnUiThread {
                val urlSekarang = webViewUtama?.url
                if (!PemilihMimeWeb.apakahOriginMuseDipercaya(urlSekarang)) return@runOnUiThread
                lifecycleScope.launch(Dispatchers.IO) {
                    val bytes = runCatching { Base64.decode(base64Data, Base64.DEFAULT) }.getOrNull()
                    val sukses = if (bytes != null &&
                        bytes.size.toLong() <= PengelolaFileWebAndroid.BATAS_UNDUHAN_BRIDGE_BYTE
                    ) {
                        PengelolaFileWebAndroid.simpanByteKeDownloads(
                            this@AktivitasPerambanMuse,
                            bytes,
                            namaFile,
                            mimeType,
                        )
                    } else {
                        false
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@AktivitasPerambanMuse,
                            if (sukses) "Tersimpan ke Downloads: $namaFile" else "Gagal menyimpan lampiran",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }

        @JavascriptInterface
        fun simpanDataMuse(metaJson: String, avatarDataUrl: String) {
            runOnUiThread {
                val urlSekarang = webViewUtama?.url
                val idTarget = idAkunAktif ?: return@runOnUiThread
                if (!PemilihMimeWeb.apakahOriginMuseDipercaya(urlSekarang)) return@runOnUiThread
                val wadah = (application as MuseApplication).wadah
                lifecycleScope.launch(Dispatchers.IO) {
                    PembantuWebViewMuse.simpanDataMuseDariJs(
                        idAkun = idTarget,
                        metaJson = metaJson,
                        avatarDataUrl = avatarDataUrl,
                        penyimpanResourceMuse = wadah.penyimpanResourceMuse,
                    )
                }
            }
        }

        @JavascriptInterface
        fun hasilChatKantor(requestId: String, sukses: Boolean, teks: String, galat: String) {
            runOnUiThread {
                val urlSekarang = webViewUtama?.url
                if (!PemilihMimeWeb.apakahOriginMuseDipercaya(urlSekarang)) return@runOnUiThread
                PenjagaProsesWebView.pendengarChatKantor?.invoke(requestId, sukses, teks, galat)
            }
        }
    }

    private fun ringkasUrlAman(uri: Uri?): String {
        if (uri == null) return "-"
        val host = uri.host.orEmpty()
        val path = uri.encodedPath.orEmpty()
        return "${uri.scheme ?: ""}://$host$path".take(120)
    }

    private fun kembaliKeBrankas() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        PenjagaProsesWebView.webViewVisual = null
        if (!PenjagaProsesWebView.layananHeadlessAktif) {
            PenjagaProsesWebView.jembatanProxyAktif?.hentikan()
            PenjagaProsesWebView.jembatanProxyAktif = null
        }
        izinWebTertunda?.deny()
        izinWebTertunda = null
        webViewPopup?.destroy()
        webViewPopup = null
        webViewUtama?.destroy()
        webViewUtama = null
        super.onDestroy()
    }

    companion object {
        const val KUNCI_ID_AKUN = "kunci_id_akun"
        const val KUNCI_INDEKS_SLOT = "kunci_indeks_slot"
        const val KUNCI_PAKAI_PROXY = "kunci_pakai_proxy"
        private const val TAG_WEB_DIAG = PembantuWebViewMuse.TAG_WEB_DIAG
    }
}
