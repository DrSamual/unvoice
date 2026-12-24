package com.example.unvoice.navigation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.theme.LocalGlassPalette
import com.example.unvoice.core.config.UnvoiceCopy
import com.example.unvoice.core.util.UpdateLinkHelper
import com.example.unvoice.data.models.MatchingState
import com.example.unvoice.ui.UnvoiceViewModel
import com.example.unvoice.ui.components.UpdateDialog
import com.example.unvoice.ui.screens.HomeScreen
import com.example.unvoice.ui.screens.PreferencesScreen
import com.example.unvoice.ui.screens.SafetyCenterScreen
import com.example.unvoice.ui.screens.SafetyOnboardingScreen
import com.example.unvoice.ui.screens.SearchingScreen
import com.example.unvoice.ui.screens.SettingsScreen
import com.example.unvoice.ui.screens.SplashScreen
import com.example.unvoice.ui.screens.VoiceCallScreen
import com.example.unvoice.ui.screens.WelcomeScreen
import kotlinx.coroutines.launch

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val SAFETY_ONBOARDING = "safety_onboarding"
    const val HOME = "home"
    const val PREFERENCES = "preferences"
    const val SEARCHING = "searching"
    const val CALL = "call"
    const val SAFETY_CENTER = "safety_center"
    const val SETTINGS = "settings"
}

@Composable
fun UnvoiceNavHost(viewModel: UnvoiceViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            navController.navigate(Routes.SEARCHING)
            viewModel.startMatching()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission is required for voice calls.")
            }
        }
    }

    fun launchMatchingFlow() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            navController.navigate(Routes.SEARCHING)
            viewModel.startMatching()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(uiState.isSplashComplete, uiState.safetyAccepted) {
        if (uiState.isSplashComplete && navController.currentDestination?.route == Routes.SPLASH) {
            val dest = if (uiState.safetyAccepted) Routes.HOME else Routes.WELCOME
            navController.navigate(dest) {
                popUpTo(Routes.SPLASH) { inclusive = true }
            }
        }
    }

    LaunchedEffect(uiState.matchingState) {
        if (uiState.matchingState is MatchingState.Matched &&
            navController.currentDestination?.route != Routes.CALL
        ) {
            navController.navigate(Routes.CALL) {
                popUpTo(Routes.SEARCHING) { inclusive = true }
            }
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH
        ) {
            composable(Routes.SPLASH) {
                SplashScreen()
            }
            composable(Routes.WELCOME) {
                WelcomeScreen(
                    onGetStarted = { navController.navigate(Routes.SAFETY_ONBOARDING) }
                )
            }
            composable(Routes.SAFETY_ONBOARDING) {
                SafetyOnboardingScreen(
                    onBack = { navController.popBackStack() },
                    onContinue = {
                        viewModel.acceptSafetyPledge()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.WELCOME) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    uiState = uiState,
                    onStartTalking = { launchMatchingFlow() },
                    onOpenPreferences = { navController.navigate(Routes.PREFERENCES) },
                    onOpenSafety = { navController.navigate(Routes.SAFETY_CENTER) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenTelegram = {
                        val opened = UpdateLinkHelper.openExternalLink(context, uiState.telegramChannelUrl)
                        if (!opened) {
                            viewModel.showMessage(UnvoiceCopy.forLocale(uiState.appLocale).linkOpenError)
                        }
                    },
                    onVibeCheck = { viewModel.submitVibeCheck(it) },
                    onDismissVibeCheck = { viewModel.dismissVibeCheck() }
                )
            }
            composable(Routes.PREFERENCES) {
                PreferencesScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSave = { lang, interests, mode ->
                        viewModel.savePreferences(lang, interests, mode)
                    }
                )
            }
            composable(Routes.SEARCHING) {
                SearchingScreen(
                    uiState = uiState,
                    onCancel = {
                        viewModel.cancelMatching()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onRetry = { viewModel.startMatching() }
                )
            }
            composable(Routes.CALL) {
                VoiceCallScreen(
                    uiState = uiState,
                    onToggleMute = { viewModel.toggleMute() },
                    onCycleAudioOutput = { viewModel.cycleAudioOutput() },
                    onNext = {
                        viewModel.nextPartner()
                        navController.navigate(Routes.SEARCHING) {
                            popUpTo(Routes.CALL) { inclusive = true }
                        }
                    },
                    onEndCall = {
                        viewModel.endCurrentCall()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onRetryConnection = { viewModel.retryIce() },
                    onReport = { cat, details ->
                        viewModel.reportPartner(cat, details) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onBlock = {
                        viewModel.blockPartnerAndLeave { msg ->
                            navController.popBackStack(Routes.HOME, inclusive = false)
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onSendReaction = { viewModel.sendReaction(it) },
                    onShufflePrompt = { viewModel.shuffleSparkPrompt() }
                )
            }
            composable(Routes.SAFETY_CENTER) {
                SafetyCenterScreen(
                    onBack = { navController.popBackStack() },
                    onEmergencyDisconnect = {
                        viewModel.endCurrentCall("emergency_disconnect")
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenPreferences = { navController.navigate(Routes.PREFERENCES) },
                    onThemeChange = { viewModel.setThemeMode(it) },
                    onAudioOutputChange = { viewModel.setAudioOutput(it) },
                    onLocaleChange = { viewModel.setAppLocale(it) },
                    onCheckUpdate = { viewModel.checkForUpdates(manual = true) },
                    onOpenTelegram = {
                        val opened = UpdateLinkHelper.openExternalLink(context, uiState.telegramChannelUrl)
                        if (!opened) {
                            viewModel.showMessage(UnvoiceCopy.forLocale(uiState.appLocale).linkOpenError)
                        }
                    },
                    onDeleteLocalData = {
                        viewModel.deleteAllLocalData()
                        navController.navigate(Routes.WELCOME) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }

        val pendingUpdate = uiState.availableUpdate
        if (uiState.showUpdateDialog && pendingUpdate != null) {
            UpdateDialog(
                update = pendingUpdate,
                isForce = uiState.isForceUpdate,
                appLocale = uiState.appLocale,
                onUpdateClick = { url ->
                    val opened = UpdateLinkHelper.openExternalLink(context, url)
                    if (!opened) {
                        viewModel.showMessage(UnvoiceCopy.forLocale(uiState.appLocale).linkOpenError)
                    }
                },
                onOpenChannelClick = { url ->
                    val opened = UpdateLinkHelper.openExternalLink(context, url)
                    if (!opened) {
                        viewModel.showMessage(UnvoiceCopy.forLocale(uiState.appLocale).linkOpenError)
                    }
                },
                onDismiss = { viewModel.dismissUpdateDialog() }
            )
        }

        val g = LocalGlassPalette.current
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = g.bgMid,
                contentColor = g.textPrimary
            )
        }
    }
}
