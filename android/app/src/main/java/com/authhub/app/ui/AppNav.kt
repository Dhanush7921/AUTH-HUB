package com.authhub.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.authhub.app.AppContainer
import com.authhub.app.ui.screens.AccountEditorScreen
import com.authhub.app.ui.screens.HomeScreen
import com.authhub.app.ui.screens.LockScreen
import com.authhub.app.ui.screens.OnboardingScreen
import com.authhub.app.ui.screens.PinSetupScreen
import com.authhub.app.ui.screens.ScanScreen
import com.authhub.app.ui.screens.SessionsScreen
import com.authhub.app.ui.screens.SettingsScreen

val LocalContainer = compositionLocalOf<AppContainer> { error("No container") }

/** Actions that need the Activity (browser sign-in, biometric prompt). */
interface HubActions {
    fun runAction(kcAction: String?)
    fun enrollBiometric(done: (Boolean) -> Unit)
}
val LocalHubActions = compositionLocalOf<HubActions> { error("No actions") }

private enum class Gate { Onboarding, SetPin, Locked, Open }

@Composable
fun AuthHubRoot(container: AppContainer, biometricAvailable: Boolean, onBiometricUnlock: () -> Unit, openRequest: String?, consumeOpen: () -> Unit) {
    val unlocked by container.lock.unlocked.collectAsState()
    var onboarded by remember { mutableStateOf(container.settings.onboarded && container.lock.hasPin()) }
    var showOnboarding by remember { mutableStateOf(!container.settings.onboarded) }
    val gate = when {
        showOnboarding -> Gate.Onboarding
        !onboarded -> Gate.SetPin
        !unlocked -> Gate.Locked
        else -> Gate.Open
    }
    AnimatedContent(gate, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gate") { g ->
        when (g) {
            Gate.Onboarding -> OnboardingScreen { showOnboarding = false }
            Gate.SetPin -> PinSetupScreen { container.settings.onboarded = true; onboarded = true }
            Gate.Locked -> LockScreen(biometricAvailable && container.settings.biometricEnabled, onBiometricUnlock)
            Gate.Open -> MainNav(container, biometricAvailable, openRequest, consumeOpen)
        }
    }
}

@Composable
private fun MainNav(container: AppContainer, biometricAvailable: Boolean, openRequest: String?, consumeOpen: () -> Unit) {
    val nav = rememberNavController()
    LaunchedEffect(Unit) { container.vault.load() }
    LaunchedEffect(openRequest) { if (openRequest == "sessions" && container.auth.signedIn) { nav.navigate("sessions"); consumeOpen() } }
    NavHost(nav, startDestination = "home",
        enterTransition = { slideInHorizontally { it / 4 } + fadeIn() }, exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() }, popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() }) {
        composable("home") {
            HomeScreen(onScan = { nav.navigate("scan") }, onManual = { nav.navigate("manual") },
                onEdit = { nav.navigate("edit/$it") }, onSettings = { nav.navigate("settings") })
        }
        composable("scan") { ScanScreen(onBack = { nav.popBackStack() }, onAdded = { nav.popBackStack("home", false) }, onManual = { nav.navigate("manual") { popUpTo("home") } }) }
        composable("manual") { AccountEditorScreen(null, onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack("home", false) }) }
        composable("edit/{id}") { e -> AccountEditorScreen(e.arguments?.getString("id"), onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() }) }
        composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }, onChangePin = { nav.navigate("change_pin") }, onSessions = { nav.navigate("sessions") }, biometricAvailable = biometricAvailable) }
        composable("change_pin") { PinSetupScreen { nav.popBackStack() } }
        composable("sessions") { SessionsScreen(onBack = { nav.popBackStack() }) }
    }
}
