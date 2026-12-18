package id.skydash.musevault

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.skydash.musevault.domain.model.ModeAutoApprove
import id.skydash.musevault.sesi.LayananPenjagaAutoApprove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TemaMuseVault
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import id.skydash.musevault.ui.screens.BilahNavigasiUtama
import id.skydash.musevault.ui.screens.DialogPembaruanAplikasi
import id.skydash.musevault.ui.screens.LayarBeranda
import id.skydash.musevault.ui.screens.LayarFormulirAkun
import id.skydash.musevault.ui.screens.LayarKantor
import id.skydash.musevault.ui.screens.LayarKunciPin
import id.skydash.musevault.ui.screens.LayarMonitor
import id.skydash.musevault.ui.screens.LayarPengaturan
import id.skydash.musevault.ui.screens.LayarSesiRam
import id.skydash.musevault.ui.screens.TabUtama
import id.skydash.musevault.ui.viewmodel.BerandaViewModel
import id.skydash.musevault.ui.viewmodel.FormulirAkunViewModel
import id.skydash.musevault.ui.viewmodel.KantorViewModel
import id.skydash.musevault.ui.viewmodel.MonitorViewModel
import id.skydash.musevault.ui.viewmodel.PembaruanViewModel
import id.skydash.musevault.ui.viewmodel.PengaturanViewModel
import id.skydash.musevault.widget.WidgetMuseKantorProvider
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object RuteBeranda

@Serializable
data object RuteMonitor

@Serializable
data object RuteKantor

@Serializable
data object RuteSesiRam

@Serializable
data object RutePengaturan

@Serializable
data class RuteFormulirAkun(val idAkun: String? = null)

class MainActivity : ComponentActivity() {
    private val tabTujuanWidget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tabTujuanWidget.value = intent?.getStringExtra(WidgetMuseKantorProvider.EXTRA_TAB_TUJUAN)
        val wadah = (application as MuseApplication).wadah

        setContent {
            AplikasiMuseVault(
                wadah = wadah,
                tabTujuan = tabTujuanWidget.value,
                saatKonsumsiTabTujuan = { tabTujuanWidget.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        tabTujuanWidget.value = intent.getStringExtra(WidgetMuseKantorProvider.EXTRA_TAB_TUJUAN)
    }

    override fun onResume() {
        super.onResume()
        val wadah = (application as MuseApplication).wadah
        lifecycleScope.launch(Dispatchers.IO) {
            val flagAktif = wadah.penyimpanLogAutoApprove.apakahLatarAktif()
            if (!flagAktif || LayananPenjagaAutoApprove.apakahSedangBerjalan(this@MainActivity)) return@launch
            val semua = (wadah.gudangAkunLokal.ambilSemuaAkun() as? Hasil.Sukses)?.data.orEmpty()
            val adaKandidat = semua.any { it.modeAutoApprove != ModeAutoApprove.MATI }
            if (adaKandidat) {
                withContext(Dispatchers.Main) {
                    runCatching { LayananPenjagaAutoApprove.mulai(applicationContext) }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        WidgetMuseKantorProvider.perbaruiSemuaWidget(this)
    }
}

@Composable
private fun AplikasiMuseVault(
    wadah: WadahAplikasi,
    tabTujuan: String? = null,
    saatKonsumsiTabTujuan: () -> Unit = {},
) {
    val pengaturan by wadah.kelolaPengaturan.amati().collectAsStateWithLifecycle(
        initialValue = PengaturanAplikasi(),
    )
    val sistemGelap = isSystemInDarkTheme()
    val temaGelap = when (pengaturan.modeTema) {
        ModeTema.SISTEM -> sistemGelap
        ModeTema.TERANG -> false
        ModeTema.GELAP -> true
    }

    var pinTerbuka by rememberSaveable { mutableStateOf(false) }
    var pesanPinSalah by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    TemaMuseVault(temaGelap = temaGelap) {
        val token = LocalTokenMuse.current
        if (pengaturan.pinAktif && !pinTerbuka) {
            LayarKunciPin(
                pesanKesalahan = pesanPinSalah,
                saatVerifikasiPin = { pinInput ->
                    scope.launch {
                        when (val hasil = wadah.kelolaPengaturan.verifikasiPin(pinInput)) {
                            is Hasil.Sukses -> {
                                if (hasil.data) {
                                    pesanPinSalah = null
                                    pinTerbuka = true
                                } else {
                                    pesanPinSalah = "PIN tidak cocok. Silakan coba lagi."
                                }
                            }
                            is Hasil.Gagal -> pesanPinSalah = hasil.kesalahan.pesan
                        }
                    }
                },
            )
        } else {
            val navController = rememberNavController()
            val pembaruanVm: PembaruanViewModel = viewModel(factory = PembaruanViewModel.Factory(wadah))
            val monitorVm: MonitorViewModel = viewModel(factory = MonitorViewModel.Factory(wadah))
            val statePembaruan by pembaruanVm.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val entriNavigasi by navController.currentBackStackEntryAsState()
            val ruteSekarang = entriNavigasi?.destination?.route.orEmpty()

            val tabAktif = when {
                ruteSekarang.contains("RuteMonitor") -> TabUtama.MONITOR
                ruteSekarang.contains("RuteKantor") -> TabUtama.KANTOR
                ruteSekarang.contains("RuteSesiRam") -> TabUtama.SESI_RAM
                ruteSekarang.contains("RutePengaturan") -> TabUtama.PENGATURAN
                ruteSekarang.contains("RuteBeranda") -> TabUtama.BERANDA
                else -> null
            }

            val tampilkanPesan: (String) -> Unit = { teks ->
                scope.launch {
                    snackbarHostState.showSnackbar(teks)
                }
            }

            LaunchedEffect(Unit) {
                pembaruanVm.periksaOtomatisSekali()
            }

            LaunchedEffect(tabTujuan) {
                val targetRute: Any? = when (tabTujuan) {
                    WidgetMuseKantorProvider.TAB_KANTOR -> RuteKantor
                    WidgetMuseKantorProvider.TAB_BERANDA -> RuteBeranda
                    else -> null
                }
                if (targetRute != null) {
                    navController.navigate(targetRute) {
                        popUpTo(RuteBeranda) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                    saatKonsumsiTabTujuan()
                }
            }

            Scaffold(
                containerColor = token.latarUtama,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (tabAktif != null) 78.dp else 0.dp),
                    )
                },
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(token.latarUtama),
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = RuteBeranda,
                    ) {
                        composable<RuteBeranda> {
                            val vm: BerandaViewModel = viewModel(factory = BerandaViewModel.Factory(wadah))
                            LayarBeranda(
                                viewModel = vm,
                                saatTambahAkun = {
                                    navController.navigate(RuteFormulirAkun(idAkun = null))
                                },
                                saatUbahAkun = { idAkun ->
                                    navController.navigate(RuteFormulirAkun(idAkun = idAkun))
                                },
                                saatTampilkanPesan = tampilkanPesan,
                            )
                        }

                        composable<RuteMonitor> {
                            LayarMonitor(
                                viewModel = monitorVm,
                                saatTambahAkun = {
                                    navController.navigate(RuteFormulirAkun(idAkun = null))
                                },
                                saatTampilkanPesan = tampilkanPesan,
                            )
                        }

                        composable<RuteKantor> {
                            val vm: KantorViewModel = viewModel(factory = KantorViewModel.Factory(wadah))
                            LayarKantor(
                                viewModel = vm,
                                saatTambahAkun = {
                                    navController.navigate(RuteFormulirAkun(idAkun = null))
                                },
                                saatTampilkanPesan = tampilkanPesan,
                            )
                        }

                        composable<RuteSesiRam> {
                            LayarSesiRam(
                                viewModel = monitorVm,
                                saatTambahAkun = {
                                    navController.navigate(RuteFormulirAkun(idAkun = null))
                                },
                                saatTampilkanPesan = tampilkanPesan,
                            )
                        }

                        composable<RutePengaturan> {
                            val vm: PengaturanViewModel = viewModel(factory = PengaturanViewModel.Factory(wadah))
                            LayarPengaturan(
                                viewModel = vm,
                                pembaruanViewModel = pembaruanVm,
                                saatTambahAkun = {
                                    navController.navigate(RuteFormulirAkun(idAkun = null))
                                },
                                saatTampilkanPesan = tampilkanPesan,
                            )
                        }

                        composable<RuteFormulirAkun> { entry ->
                            val rute = entry.toRoute<RuteFormulirAkun>()
                            val vm: FormulirAkunViewModel = viewModel(
                                key = rute.idAkun ?: "baru",
                                factory = FormulirAkunViewModel.Factory(rute.idAkun, wadah),
                            )
                            LayarFormulirAkun(
                                viewModel = vm,
                                saatKembali = { navController.popBackStack() },
                            )
                        }
                    }

                    if (tabAktif != null) {
                        BilahNavigasiUtama(
                            tabAktif = tabAktif,
                            saatPilihTab = { tab ->
                                val target: Any = when (tab) {
                                    TabUtama.BERANDA -> RuteBeranda
                                    TabUtama.MONITOR -> RuteMonitor
                                    TabUtama.KANTOR -> RuteKantor
                                    TabUtama.SESI_RAM -> RuteSesiRam
                                    TabUtama.PENGATURAN -> RutePengaturan
                                }
                                navController.navigate(target) {
                                    popUpTo(RuteBeranda) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            saatTambahAkun = {
                                navController.navigate(RuteFormulirAkun(idAkun = null))
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }

            DialogPembaruanAplikasi(
                state = statePembaruan,
                saatMulaiUnduh = pembaruanVm::mulaiUnduhDanPasang,
                saatTutup = pembaruanVm::tutupDialog,
            )
        }
    }
}
