package id.skydash.musevault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.designsystem.TemaMuseVault
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.ui.screens.DialogPembaruanAplikasi
import id.skydash.musevault.ui.screens.LayarBeranda
import id.skydash.musevault.ui.screens.LayarFormulirAkun
import id.skydash.musevault.ui.screens.LayarKunciPin
import id.skydash.musevault.ui.screens.LayarPengaturan
import id.skydash.musevault.ui.viewmodel.BerandaViewModel
import id.skydash.musevault.ui.viewmodel.FormulirAkunViewModel
import id.skydash.musevault.ui.viewmodel.PembaruanViewModel
import id.skydash.musevault.ui.viewmodel.PengaturanViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object RuteBeranda

@Serializable
data class RuteFormulirAkun(val idAkun: String? = null)

@Serializable
data object RutePengaturan

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val wadah = (application as MuseApplication).wadah

        setContent {
            AplikasiMuseVault(wadah = wadah)
        }
    }
}

@Composable
private fun AplikasiMuseVault(wadah: WadahAplikasi) {
    val pengaturan by wadah.kelolaPengaturan.amati().collectAsStateWithLifecycle(
        initialValue = id.skydash.musevault.domain.model.PengaturanAplikasi(),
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
            val statePembaruan by pembaruanVm.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                pembaruanVm.periksaOtomatisSekali()
            }

            NavHost(
                navController = navController,
                startDestination = RuteBeranda,
            ) {
                composable<RuteBeranda> {
                    val vm: BerandaViewModel = viewModel(factory = BerandaViewModel.Factory(wadah))
                    LayarBeranda(
                        viewModel = vm,
                        temaGelapAktif = temaGelap,
                        saatUbahTemaCepat = {
                            scope.launch {
                                val target = if (temaGelap) ModeTema.TERANG else ModeTema.GELAP
                                wadah.kelolaPengaturan.ubahTema(target)
                            }
                        },
                        saatTambahAkun = {
                            navController.navigate(RuteFormulirAkun(idAkun = null))
                        },
                        saatUbahAkun = { idAkun ->
                            navController.navigate(RuteFormulirAkun(idAkun = idAkun))
                        },
                        saatBukaPengaturan = {
                            navController.navigate(RutePengaturan)
                        },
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

                composable<RutePengaturan> {
                    val vm: PengaturanViewModel = viewModel(factory = PengaturanViewModel.Factory(wadah))
                    LayarPengaturan(
                        viewModel = vm,
                        pembaruanViewModel = pembaruanVm,
                        saatKembali = { navController.popBackStack() },
                    )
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
