package id.skydash.musevault.sesi

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.os.Process
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import id.skydash.musevault.MainActivity
import id.skydash.musevault.MuseApplication
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KonstantaMuse
import id.skydash.musevault.designsystem.AvatarInisialAkun
import id.skydash.musevault.designsystem.BilahKacaMengambang
import id.skydash.musevault.designsystem.ChipStatusMuse
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TemaMuseVault
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModePeramban
import id.skydash.musevault.domain.model.ModeTema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor

private object PenjagaProsesWebView {
    var idAkunTerpasang: String? = null
}

abstract class AktivitasPerambanMuse : ComponentActivity() {

    private var panggilanUploadFile: ValueCallback<Array<Uri>>? = null
    private var webViewUtama: WebView? = null
    private var webViewPopup: WebView? = null

    private val peluncurPilihFile = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { hasil ->
        val uris = WebChromeClient.FileChooserParams.parseResult(hasil.resultCode, hasil.data)
        panggilanUploadFile?.onReceiveValue(uris)
        panggilanUploadFile = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val idAkun = intent.getStringExtra(KUNCI_ID_AKUN)
        val indeksSlot = intent.getIntExtra(KUNCI_INDEKS_SLOT, 0)

        if (idAkun.isNullOrBlank()) {
            super.onCreate(savedInstanceState)
            finish()
            return
        }

        // WebView.setDataDirectorySuffix harus dipanggil tepat satu kali per proses sebelum instance WebView pertama dibuat.
        val terpasangSebelumnya = PenjagaProsesWebView.idAkunTerpasang
        if (terpasangSebelumnya == null) {
            WebView.setDataDirectorySuffix(KonstantaMuse.buatSuffixDirektori(idAkun))
            PenjagaProsesWebView.idAkunTerpasang = idAkun
        } else if (terpasangSebelumnya != idAkun) {
            super.onCreate(savedInstanceState)
            restartProsesUntukAkun(idAkun, indeksSlot)
            return
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val wadah = (application as MuseApplication).wadah

        setContent {
            val pengaturan by wadah.kelolaPengaturan.amati().collectAsStateWithLifecycle(
                initialValue = id.skydash.musevault.domain.model.PengaturanAplikasi(),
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

    private fun restartProsesUntukAkun(idAkun: String, indeksSlot: Int) {
        val intentBaru = Intent(this, this::class.java).apply {
            putExtra(KUNCI_ID_AKUN, idAkun)
            putExtra(KUNCI_INDEKS_SLOT, indeksSlot)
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

        LaunchedEffect(idAkun) {
            statusMuatData = true
            when (val hasilAkun = wadah.gudangAkunLokal.ambilAkun(idAkun)) {
                is Hasil.Sukses -> {
                    val akun = hasilAkun.data
                    akunAktif = akun
                    modeDesktop = akun.modePeramban == ModePeramban.DESKTOP
                    val semua = wadah.gudangAkunLokal.ambilSemuaAkun()
                    if (semua is Hasil.Sukses) {
                        daftarSemuaAkun = semua.data
                    }
                    terapkanProxyAkun(akun.proxy) { siap, info ->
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
                                id.skydash.musevault.designsystem.TombolUtamaMuse(
                                    teks = "Kembali ke Brankas",
                                    saatKlik = ::kembaliKeBrankas,
                                )
                            }
                        }
                    }

                    proxySiap -> {
                        val akun = akunAktif!!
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
                                ).also { wv ->
                                    webViewUtama = wv
                                    wv.loadUrl(akun.urlAwal)
                                }
                            },
                            update = { wv ->
                                val uaTarget = if (modeDesktop) KonstantaMuse.USER_AGENT_DESKTOP else null
                                if (wv.settings.userAgentString != uaTarget && uaTarget != null) {
                                    wv.settings.userAgentString = uaTarget
                                    wv.settings.useWideViewPort = true
                                    wv.settings.loadWithOverviewMode = true
                                } else if (!modeDesktop) {
                                    val uaDefault = WebSettings.getDefaultUserAgent(wv.context)
                                    if (wv.settings.userAgentString != uaDefault) {
                                        wv.settings.userAgentString = uaDefault
                                    }
                                }
                            },
                        )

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

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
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
                                            tint = token.aksenUtama,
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

                            BilahKacaMengambang(
                                modifier = Modifier.clickable { bilahDiperluas = !bilahDiperluas },
                            ) {
                                AvatarInisialAkun(
                                    nama = akun.alias,
                                    warnaHex = akun.warnaPenanda.kodeHex,
                                    aktif = true,
                                    modifier = Modifier.size(34.dp),
                                )
                                Column(modifier = Modifier.width(108.dp)) {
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
                                AvatarInisialAkun(
                                    nama = target.alias,
                                    warnaHex = target.warnaPenanda.kodeHex,
                                    aktif = sedangIni,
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
                databaseEnabled = true
                allowFileAccess = false
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                if (awalDesktop) {
                    userAgentString = KonstantaMuse.USER_AGENT_DESKTOP
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    saatProgress(10)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    saatProgress(100)
                }

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?,
                ) {
                    if (akun.proxy.aktif &&
                        akun.proxy.jenis == JenisProxy.HTTP &&
                        akun.proxy.namaPengguna.isNotBlank() &&
                        host.equals(akun.proxy.host, ignoreCase = true)
                    ) {
                        handler?.proceed(akun.proxy.namaPengguna, akun.proxy.kataSandi)
                    } else {
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    val skema = uri.scheme?.lowercase()
                    if (skema == "http" || skema == "https") {
                        return false
                    }
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                    return true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    saatProgress(newProgress)
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    panggilanUploadFile?.onReceiveValue(null)
                    panggilanUploadFile = filePathCallback
                    val intent = fileChooserParams?.createIntent() ?: return false
                    return runCatching {
                        peluncurPilihFile.launch(intent)
                        true
                    }.getOrElse {
                        panggilanUploadFile = null
                        false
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
                        settings.databaseEnabled = true
                        settings.allowFileAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webViewClient = WebViewClient()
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

    private suspend fun terapkanProxyAkun(
        proxy: KonfigurasiProxy,
        selesai: (Boolean, String?) -> Unit,
    ) = withContext(Dispatchers.Main) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            if (proxy.aktif) {
                Toast.makeText(
                    this@AktivitasPerambanMuse,
                    "WebView sistem belum mendukung proxy override.",
                    Toast.LENGTH_LONG,
                ).show()
            }
            selesai(true, if (proxy.aktif) "Proxy tidak didukung sistem" else null)
            return@withContext
        }

        val executor = Executor { perintah -> perintah.run() }
        if (!proxy.aktif) {
            ProxyController.getInstance().clearProxyOverride(executor) {
                selesai(true, null)
            }
            return@withContext
        }

        val alamatProxy = when (proxy.jenis) {
            JenisProxy.HTTP -> "http://${proxy.host}:${proxy.port}"
            JenisProxy.SOCKS5 -> "socks://${proxy.host}:${proxy.port}"
            JenisProxy.TANPA_PROXY -> {
                selesai(true, null)
                return@withContext
            }
        }
        val aturan = ProxyConfig.Builder()
            .addProxyRule(alamatProxy)
            .build()
        ProxyController.getInstance().setProxyOverride(aturan, executor) {
            selesai(true, "${proxy.jenis.label} aktif")
        }
    }

    private fun kembaliKeBrankas() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        webViewPopup?.destroy()
        webViewPopup = null
        webViewUtama?.destroy()
        webViewUtama = null
        super.onDestroy()
    }

    companion object {
        const val KUNCI_ID_AKUN = "kunci_id_akun"
        const val KUNCI_INDEKS_SLOT = "kunci_indeks_slot"
    }
}
