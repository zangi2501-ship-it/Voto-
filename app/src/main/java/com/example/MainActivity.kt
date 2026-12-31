package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppRoute
import com.example.ui.SheetState
import com.example.ui.VotoViewModel
import com.example.ui.components.SimulacroBanner
import com.example.ui.components.ToastOverlay
import com.example.ui.components.VotoBottomNav
import com.example.ui.components.navTabsFor
import com.example.ui.screens.CaptureScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.GestionScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MapaScreen
import com.example.ui.screens.PanelScreen
import com.example.ui.screens.VotoModalHost
import com.example.ui.theme.VotoControlTheme
import com.example.ui.theme.VotoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: VotoViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            VotoControlTheme(
                darkTheme = state.uiPrefs.oscuro,
                highContrast = state.uiPrefs.contraste,
                textScaleLevel = state.uiPrefs.texto
            ) {
                VotoControlApp(state = state, viewModel = vm)
            }
        }
    }
}

@Composable
private fun VotoControlApp(
    state: com.example.ui.VotoUiState,
    viewModel: VotoViewModel
) {
    val c = VotoTheme.colors

    // Handle back navigation on secondary routes
    BackHandler(enabled = state.user != null && state.backstack.size > 1) {
        viewModel.navigateBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.papel)
            .pointerInput(state.user != null) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        viewModel.touchActivity()
                    }
                }
            }
    ) {
        if (!state.listo) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = c.pri)
                Text("Cargando VotoControl…", style = MaterialTheme.typography.bodyMedium, color = c.suave)
            }
        } else if (state.user == null) {
            LoginScreen(
                errorText = state.loginError,
                busy = state.loginBusy,
                setupStatus = state.setupStatus,
                showSimulacro = viewModel.canShowSimulacro(),
                onLogin = { u, p -> viewModel.login(u, p) },
                onFirstTimeSetup = { n, u, p, c -> viewModel.completeFirstTimeSetup(n, u, p, c) },
                onEnterSimulacro = { rol -> viewModel.enterSimulacro(rol) },
                onOpenPantalla = { viewModel.openSheet(SheetState.Pantalla) }
            )
        } else {
            val user = state.user
            val route = state.route
            val showNav = route !is AppRoute.Detail

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val expanded = maxWidth >= 700.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    if (state.simMode) {
                        SimulacroBanner(onExit = { viewModel.exitSimulacro() })
                    }

                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (expanded && showNav) {
                            NavigationRail(
                                containerColor = c.card,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(Modifier.height(12.dp))
                                navTabsFor(user.rol).forEach { tab ->
                                    val selected = tab.route::class == route::class
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateRoot(tab.route) },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                            Box(Modifier.width(1.dp).fillMaxHeight().background(c.linea))
                        }

                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val contentModifier = if (route is AppRoute.Mapa) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier.fillMaxHeight().widthIn(max = 680.dp).fillMaxWidth()
                            }
                            Box(modifier = contentModifier) {
                                when (route) {
                                    is AppRoute.Home -> HomeScreen(
                                        db = state.db,
                                        user = user,
                                        ahoraMs = state.ahoraMs,
                                        simMode = state.simMode,
                                        online = state.online,
                                        syncStatus = state.syncStatus,
                                        onOpenCasilla = { cas -> viewModel.navigate(AppRoute.Detail(cas.id)) },
                                        onOpenPantalla = { viewModel.openSheet(SheetState.Pantalla) },
                                        onOpenPin = { viewModel.openSheet(SheetState.Pin) },
                                        onLogout = { viewModel.logout() }
                                    )

                                    is AppRoute.Detail -> {
                                        val cas = state.db.casillas.firstOrNull { it.id == route.casillaId }
                                        if (cas != null) {
                                            DetailScreen(
                                                db = state.db,
                                                user = user,
                                                casilla = cas,
                                                ahoraMs = state.ahoraMs,
                                                simMode = state.simMode,
                                                viewModel = viewModel,
                                                onBack = { viewModel.navigateBack() },
                                                onCapture = { viewModel.navigate(AppRoute.Capture(cas.id)) }
                                            )
                                        } else {
                                            viewModel.navigateBack()
                                        }
                                    }

                                    is AppRoute.Capture -> CaptureScreen(
                                        db = state.db,
                                        user = user,
                                        initialCasillaId = route.casillaId,
                                        viewModel = viewModel,
                                        onBack = if (state.backstack.size > 1) ({ viewModel.navigateBack() }) else null
                                    )

                                    is AppRoute.Panel -> PanelScreen(
                                        db = state.db,
                                        user = user,
                                        ahoraMs = state.ahoraMs,
                                        simMode = state.simMode,
                                        viewModel = viewModel,
                                        onOpenCasilla = { cas -> viewModel.navigate(AppRoute.Detail(cas.id)) }
                                    )

                                    is AppRoute.Mapa -> MapaScreen(
                                        db = state.db,
                                        user = user,
                                        geoDataset = state.geoDataset,
                                        geoLoading = state.geoLoading,
                                        viewModel = viewModel,
                                        onOpenCasilla = { cas -> viewModel.navigate(AppRoute.Detail(cas.id)) }
                                    )

                                    is AppRoute.Gestion -> GestionScreen(
                                        db = state.db,
                                        user = user,
                                        simMode = state.simMode,
                                        migrando = state.migrando,
                                        viewModel = viewModel
                                    )
                                }
                            }
                        }
                    }

                    if (!expanded && showNav) {
                        VotoBottomNav(
                            current = route,
                            rol = user.rol,
                            onSelect = { viewModel.navigateRoot(it) }
                        )
                    }
                }
            }
        }

        // Modal Bottom Sheets
        VotoModalHost(
            sheet = state.sheet,
            db = state.db,
            currentUser = state.user,
            uiPrefs = state.uiPrefs,
            viewModel = viewModel,
            onDismiss = { viewModel.openSheet(null) }
        )

        // Floating toast overlay
        ToastOverlay(
            toast = state.toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (state.user != null) 76.dp else 28.dp)
        )
    }
}
