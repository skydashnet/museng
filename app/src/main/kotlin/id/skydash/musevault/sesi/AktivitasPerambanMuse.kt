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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModePeramban
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executor

private object PenjagaProsesWebView {
    var idAkunTerpasang: String? = null
}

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
            terapkanLingkunganUsSebelumWebView()
        }

        // WebView.setDataDirectorySuffix harus dipanggil tepat satu kali per proses sebelum instance WebView pertama dibuat.
        val terpasangSebelumnya = PenjagaProsesWebView.idAkunTerpasang
        if (terpasangSebelumnya == null) {
            WebView.setDataDirectorySuffix(KonstantaMuse.buatSuffixDirektori(idAkun))
            PenjagaProsesWebView.idAkunTerpasang = idAkun
        } else if (terpasangSebelumnya != idAkun) {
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

    override fun onResume() {
        super.onResume()
        val id = idAkunAktif ?: return
        val wadah = (application as MuseApplication).wadah
        lifecycleScope.launch {
            if (wadah.gudangAkunLokal.ambilAkun(id) is Hasil.Gagal) {
                finishAndRemoveTask()
            }
        }
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        super.onPause()
    }

    private fun terapkanLingkunganUsSebelumWebView() {
        Locale.setDefault(Locale.US)
        LocaleList.setDefault(LocaleList(Locale.US))
        TimeZone.setDefault(TimeZone.getTimeZone(ZONA_WAKTU_US))
        runCatching { Os.setenv("TZ", ZONA_WAKTU_US, true) }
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

    @OptIn(ExperimentalMaterial3Api::class)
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
        var modeDesktop by remember { mutableStateOf(false) }
        var bilahDiperluas by remember { mutableStateOf(false) }
        var lembarPindahAkun by remember { mutableStateOf(false) }
        var tampilPopupOAuth by remember { mutableStateOf(false) }
        var pesanProxy by remember { mutableStateOf<String?>(null) }
        var sedangPakaiRelayLokal by remember { mutableStateOf(false) }
        var sudahFallbackProxyLangsung by remember { mutableStateOf(false) }
        var kunciUlangRenderer by remember { mutableIntStateOf(0) }
        val petaResource by wadah.penyimpanResourceMuse.amatiSemuaResource().collectAsStateWithLifecycle(initialValue = emptyMap())
        val pathAvatarAktif = petaResource[idAkun]?.pathAvatarLokal.orEmpty()

        LaunchedEffect(idAkun) {
            statusMuatData = true
            sudahFallbackProxyLangsung = false
            when (val hasilAkun = wadah.gudangAkunLokal.ambilAkun(idAkun)) {
                is Hasil.Sukses -> {
                    val akun = hasilAkun.data
                    akunAktif = akun
                    modeDesktop = akun.modePeramban == ModePeramban.DESKTOP
                    val semua = wadah.gudangAkunLokal.ambilSemuaAkun()
                    if (semua is Hasil.Sukses) {
                        daftarSemuaAkun = semua.data
                    }
                    val jumlahCookieDiterapkan = terapkanCookieImporJikaPerlu(akun)
                    if (jumlahCookieDiterapkan > 0) {
                        Toast.makeText(
                            this@AktivitasPerambanMuse,
                            "$jumlahCookieDiterapkan cookie sesi diterapkan",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    terapkanProxyAkun(akun.proxy) { siap, info, pakaiRelay ->
                        sedangPakaiRelayLokal = pakaiRelay
                        proxySiap = siap
                        pesanProxy = info
                    }
                    statusMuatData = false
                }
                is Hasil.Gagal -> {
                    pesanKesalahan = hasilAkun.kesalahan.pesan
                    statusMuatData = false
                }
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

        Scaffold(containerColor = token.latarUtama) { paddingDalam ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(bottom = paddingDalam.calculateBottomPadding()),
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
                                TombolUtamaMuse(
                                    teks = "Kembali ke Brankas",
                                    saatKlik = ::kembaliKeBrankas,
                                )
                            }
                        }
                    }

                    proxySiap -> {
                        val akun = akunAktif!!
                        androidx.compose.runtime.key(kunciUlangRenderer) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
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
                                                    terapkanProxyLangsungHttp(akun.proxy) { info ->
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
                                                val detailRelay = jembatanProxy?.kesalahanTerakhir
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
                                        if (akun.proxy.aktif) {
                                            wv.loadUrl(akun.urlAwal, mapOf("Accept-Language" to "en-US,en;q=0.9"))
                                        } else {
                                            wv.loadUrl(akun.urlAwal)
                                        }
                                    }
                                },
                                update = { wv ->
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
                                                    bilahDiperluas = false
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
                        .navigationBarsPadding(),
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
                userAgentString = if (awalDesktop) {
                    KonstantaMuse.USER_AGENT_DESKTOP
                } else {
                    KonstantaMuse.bersihkanUserAgentWebView(WebSettings.getDefaultUserAgent(konteks))
                }
            }

            terapkanSkripDokumenAwalMuse(this)
            if (akun.proxy.aktif) {
                terapkanSkripAntiBocorProxy(this)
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
                        view?.evaluateJavascript(SKRIP_PENANGKAP_BLOB, null)
                        view?.evaluateJavascript(SKRIP_EKSTRAK_RESOURCE, null)
                    }
                    saatProgress(100)
                }

                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    runOnUiThread {
                        if (webViewUtama === view) {
                            webViewUtama = null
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
                    if (cocokHostProxy(host, akun.proxy)) {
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
                            terapkanSkripAntiBocorProxy(this)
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
                                if (cocokHostProxy(host, akun.proxy)) {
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
                    val obj = runCatching { JSONObject(metaJson) }.getOrNull()
                    if (obj != null) {
                        val persen = obj.optInt("persenKuotaMingguan", -1).takeIf { it in 0..100 }
                        val persenEkstra = obj.optInt("persenKuotaEkstra", -1).takeIf { it in 0..100 }
                        val info = InfoResourceMuse(
                            idAkun = idTarget,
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
                            statusAuth = obj.optString("statusAuth", ""),
                            sinkronPadaMillis = System.currentTimeMillis(),
                        )
                        wadah.penyimpanResourceMuse.simpanResource(info)
                    }

                    val indeksData = avatarDataUrl.indexOf("base64,")
                    if (indeksData >= 0) {
                        val base64Bersih = avatarDataUrl.substring(indeksData + 7)
                        val bytes = runCatching { Base64.decode(base64Bersih, Base64.DEFAULT) }.getOrNull()
                        if (bytes != null && bytes.size in 64..524288) {
                            wadah.penyimpanResourceMuse.simpanAvatarByte(idTarget, bytes)
                        }
                    }
                }
            }
        }
    }

    private suspend fun terapkanCookieImporJikaPerlu(akun: AkunMuse): Int {
        if (akun.cookieSesiMentah.isBlank() || akun.cookieSesiVersi <= 0L) return 0
        val prefs = getSharedPreferences("musevault_cookie_sync", MODE_PRIVATE)
        val kunciVersi = "versi_v3_${akun.id}"
        val versiTerpasang = prefs.getLong(kunciVersi, 0L)
        if (akun.cookieSesiVersi <= versiTerpasang) return 0

        val daftarCookie = PenguraiCookieSesi.urai(akun.cookieSesiMentah, akun.urlAwal)
        if (daftarCookie.isEmpty()) return 0

        val cm = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<CookieManager> { lanjut ->
                WebStorage.getInstance().deleteAllData()
                webViewUtama?.clearCache(true)
                val mgr = CookieManager.getInstance()
                mgr.setAcceptCookie(true)
                mgr.removeAllCookies {
                    if (lanjut.isActive) lanjut.resume(mgr)
                }
            }
        }

        var suksesHitung = 0
        for (entri in daftarCookie) {
            val headerUtama = PenguraiCookieSesi.buatHeaderSetCookie(entri)
            var diterima = setSatuCookieAsync(cm, entri.urlOrigin, headerUtama)
            if (!diterima) {
                val namaAman = entri.nama.replace("\r", "").replace("\n", "").trim()
                val nilaiAman = entri.nilai.replace("\r", "").replace("\n", "")
                val pathAman = if (namaAman.startsWith("__Host-")) "/" else entri.path.ifBlank { "/" }
                val domainBagian = if (!namaAman.startsWith("__Host-") && !entri.hostOnly && entri.domain.isNotBlank()) {
                    "; Domain=${entri.domain.trim()}"
                } else {
                    ""
                }
                val amanBagian = if (entri.aman || namaAman.startsWith("__Host-") || namaAman.startsWith("__Secure-")) "; Secure" else ""
                val httpBagian = if (entri.httpOnly) "; HttpOnly" else ""
                val headerSederhana = "$namaAman=$nilaiAman; Path=$pathAman$domainBagian$amanBagian$httpBagian"
                diterima = setSatuCookieAsync(cm, entri.urlOrigin, headerSederhana)
                Log.w(TAG_WEB_DIAG, "Retry cookie ${entri.nama} sederhana: ok=$diterima")
            }
            if (diterima) suksesHitung++ else Log.w(TAG_WEB_DIAG, "Cookie ditolak CookieManager: ${entri.nama}")
        }

        withContext(Dispatchers.Main) {
            cm.flush()
            prefs.edit().putLong(kunciVersi, akun.cookieSesiVersi).apply()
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
        return suksesHitung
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

    private fun terapkanSkripDokumenAwalMuse(webView: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, SKRIP_DOKUMEN_AWAL_MUSE, ORIGIN_MUSE_WEBVIEW)
            }
        }
    }

    private fun terapkanSkripAntiBocorProxy(webView: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, SKRIP_LINGKUNGAN_PROXY, ORIGIN_ANTI_BOCOR)
            }
        }
    }

    private fun cocokHostProxy(hostRequest: String?, proxy: KonfigurasiProxy): Boolean {
        if (!proxy.aktif || proxy.jenis != JenisProxy.HTTP || proxy.namaPengguna.isBlank()) {
            return false
        }
        val bersih = hostRequest?.trim().orEmpty()
        if (bersih.isEmpty()) return false
        return bersih.equals(proxy.host, ignoreCase = true) ||
            bersih.equals("${proxy.host}:${proxy.port}", ignoreCase = true)
    }

    private suspend fun terapkanProxyAkun(
        proxy: KonfigurasiProxy,
        selesai: (Boolean, String?, Boolean) -> Unit,
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            withContext(Dispatchers.Main) {
                if (proxy.aktif) {
                    Toast.makeText(
                        this@AktivitasPerambanMuse,
                        "WebView sistem belum mendukung proxy override.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
                selesai(true, if (proxy.aktif) "Proxy tidak didukung sistem" else null, false)
            }
            return
        }

        jembatanProxy?.hentikan()
        jembatanProxy = null

        val portRelay = if (proxy.aktif) {
            // Set locale dan timezone proses sesi ke US agar Accept-Language, navigator.language, dan Intl timezone konsisten dengan proxy luar negeri.
            terapkanLingkunganUsSebelumWebView()
            withContext(Dispatchers.IO) {
                val relay = JembatanProxyLokal(proxy) { pesan ->
                    Log.w(TAG_PROXY_DIAG, pesan)
                }
                val port = relay.mulai()
                val loopbackSiap = port > 0 && cekPortLoopbackAktif(port)
                if (loopbackSiap) {
                    jembatanProxy = relay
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

    private suspend fun terapkanProxyLangsungHttp(
        proxy: KonfigurasiProxy,
        selesai: (String) -> Unit,
    ) {
        jembatanProxy?.hentikan()
        jembatanProxy = null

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
        jembatanProxy?.hentikan()
        jembatanProxy = null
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
        private const val TAG_WEB_DIAG = "MuseWebDiag"
        private const val TAG_PROXY_DIAG = "MuseProxy"
        private const val ZONA_WAKTU_US = "America/New_York"

        private val ORIGIN_MUSE_WEBVIEW = setOf(
            "https://muse.ai",
            "https://*.muse.ai",
        )

        private val ORIGIN_ANTI_BOCOR = setOf(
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

        private const val SKRIP_DOKUMEN_AWAL_MUSE = """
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
                        var topupBal = typeof s.topupBalance === 'number' ? s.topupBalance : s.topup_balance;
                        var topupTot = typeof s.topupTotal === 'number' ? s.topupTotal : s.topup_total;
                        var extraLabel = '';
                        var extraValue = '';
                        var extraUsedPercent = null;
                        if (topupVal || (typeof topupTot === 'number' && topupTot > 0)) {
                            extraLabel = (typeof s.topupRowLabel === 'string' && s.topupRowLabel.trim()) || 'Extra';
                            if (typeof topupTot === 'number' && topupTot > 0 && typeof topupBal === 'number') {
                                extraUsedPercent = Math.max(0, Math.min(100, Math.round(((topupTot - topupBal) / topupTot) * 100)));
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
                            extraUsedPercent: extraUsedPercent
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

        private const val SKRIP_LINGKUNGAN_PROXY = """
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

        private const val SKRIP_PENANGKAP_BLOB = """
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

        private const val SKRIP_EKSTRAK_RESOURCE = """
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
}
