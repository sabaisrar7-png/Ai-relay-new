package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountPreferencesStore
import com.example.data.AccountPrefsState
import com.example.data.AiProvider
import com.example.data.CustomAiTab
import com.example.data.GeminiAiRepository
import com.example.data.GeminiMode
import com.example.data.LocalKeyVault
import com.example.data.OpenRouterRepository
import com.example.data.PreferencesRepository
import com.example.data.onGoogleSignInClicked
import com.example.data.signOut
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateMuted
import com.example.video.Media3ExportManager
import com.example.webview.RelayWebViewPool

enum class StudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT("Chat", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    TEAM("Team", Icons.Rounded.Groups, Icons.Outlined.Groups),
    STUDIO_3D("3D", Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr),
    VIDEO("Video", Icons.Rounded.MovieCreation, Icons.Outlined.MovieCreation),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun AppShell(
    currentUserId: String,
    userEmail: String?,
    isFirebaseConfigured: Boolean = true,
    isSignedIn: Boolean = false,
    canSyncFirestore: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val prefsRepo = remember(context, canSyncFirestore) {
        if (canSyncFirestore) {
            runCatching { PreferencesRepository(context) }.getOrNull()
        } else {
            null
        }
    }
    val keyVault = remember(context) { LocalKeyVault(context) }
    val geminiRepo = remember(isFirebaseConfigured) {
        GeminiAiRepository(isFirebaseConfigured = isFirebaseConfigured)
    }
    val openRouterRepo = remember(keyVault) { OpenRouterRepository(keyVault) }
    val exportManager = remember(context) { Media3ExportManager(context.applicationContext) }

    val accountStore = remember(context) { AccountPreferencesStore(context) }
    val accountState by accountStore.state.collectAsStateWithLifecycle()

    val defaultsPrefs = remember(context) {
        context.getSharedPreferences(AccountPreferencesStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    val initialTeamPresetId = remember(defaultsPrefs, isFirebaseConfigured) {
        defaultsPrefs.getString("default_team_preset_id", null)
            ?: com.example.data.TeamPreset.ID_CLAUDE_SCRIPT_GEMINI
    }

    val chatVm: ChatRelayViewModel = viewModel(
        key = "chat_$currentUserId",
        factory = viewModelFactory {
            initializer {
                ChatRelayViewModel(
                    geminiRepo = geminiRepo,
                    openRouterRepo = openRouterRepo,
                    keyVault = keyVault,
                    isFirebaseConfigured = isFirebaseConfigured,
                    initialFreeRoutersEnabled = accountStore.state.value.freeRoutersEnabled
                )
            }
        }
    )

    val teamVm: TeamViewModel = viewModel(
        key = "team_$currentUserId",
        factory = viewModelFactory {
            initializer {
                TeamViewModel(
                    geminiRepo = geminiRepo,
                    openRouterRepo = openRouterRepo,
                    prefsRepo = prefsRepo,
                    keyVault = keyVault,
                    isFirebaseConfigured = isFirebaseConfigured,
                    initialPresetId = initialTeamPresetId,
                    initialFreeRoutersEnabled = accountStore.state.value.freeRoutersEnabled
                )
            }
        }
    )
    val studio3DVm: Studio3DViewModel = viewModel(
        key = "3d_$currentUserId",
        factory = viewModelFactory { initializer { Studio3DViewModel(geminiRepo) } }
    )
    val videoVm: VideoEditorViewModel = viewModel(
        key = "video_$currentUserId",
        factory = viewModelFactory { initializer { VideoEditorViewModel(context.applicationContext, exportManager) } }
    )
    val settingsVm: SettingsViewModel = viewModel(
        key = "settings_$currentUserId",
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    prefsRepo = prefsRepo,
                    keyVault = keyVault,
                    isFirebaseConfigured = isFirebaseConfigured,
                    isSignedIn = isSignedIn,
                    defaultsPrefs = defaultsPrefs
                )
            }
        }
    )

    val webViewPool = remember(context) {
        RelayWebViewPool(
            appContext = context.applicationContext,
            onBlockedExternalLaunch = { msg -> chatVm.showBlockedBanner(msg) }
        )
    }

    DisposableEffect(webViewPool) {
        onDispose { webViewPool.destroyAll() }
    }

    val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()
    val hasOpenRouterKey by keyVault.hasOpenRouterKey.collectAsStateWithLifecycle()

    // Propagate Free Agent Routers master toggle (OFF by default) into Chat and Team VMs
    LaunchedEffect(accountState.freeRoutersEnabled) {
        chatVm.setFreeRoutersEnabled(accountState.freeRoutersEnabled)
        teamVm.setFreeRoutersEnabled(accountState.freeRoutersEnabled)
    }

    // Apply Firestore-synced defaults into Chat when signed in & preferences update
    LaunchedEffect(settingsState.preferences, canSyncFirestore) {
        if (canSyncFirestore) {
            val p = settingsState.preferences
            chatVm.applySyncedDefaults(
                geminiMode = GeminiMode.fromNameSafe(p.preferredGeminiMode),
                defaultProvider = AiProvider.fromNameSafe(p.defaultProvider),
                defaultOpenRouterModelId = p.defaultOpenRouterModelId,
                relayOrder = p.defaultRelayOrder.map { AiProvider.fromNameSafe(it) }.filter { it.supportsWebView }
            )
        }
    }

    // Apply updated default Team mix immediately when user changes it in Settings
    var lastAppliedTeamDefault by remember { mutableStateOf(initialTeamPresetId) }
    LaunchedEffect(settingsState.defaultTeamPresetId) {
        if (settingsState.defaultTeamPresetId != lastAppliedTeamDefault) {
            lastAppliedTeamDefault = settingsState.defaultTeamPresetId
            teamVm.applyDefaultPresetById(settingsState.defaultTeamPresetId)
        }
    }

    var activeTab by remember { mutableStateOf(StudioTab.CHAT) }
    var isSigningIn by remember { mutableStateOf(false) }

    if (!accountState.onboardingCompleted) {
        OnboardingIntroScreen(
            webViewPool = webViewPool,
            openedProviders = accountState.openedIntroProviders,
            onMarkOpened = { accountStore.markIntroProviderOpened(it) },
            onComplete = { accountStore.completeOnboarding() }
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp

        val triggerGoogleSignIn: () -> Unit = {
            if (!isSigningIn && isFirebaseConfigured) {
                isSigningIn = true
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { isSigningIn = false },
                    onAuthError = { msg ->
                        isSigningIn = false
                        settingsVm.showMessage(msg)
                        activeTab = StudioTab.SETTINGS
                    },
                    onAuthCancelled = { isSigningIn = false },
                    scope = scope
                )
            } else if (!isFirebaseConfigured) {
                settingsVm.showMessage("Add your own app/google-services.json to enable optional Google Sign-In & sync.")
                activeTab = StudioTab.SETTINGS
            }
        }

        val triggerSignOut: () -> Unit = {
            chatVm.stopAllStreams()
            teamVm.cancelPipeline()
            webViewPool.flushCookies()
            signOut(credentialManager, scope)
        }

        if (useRail) {
            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Slim icon-only navigation rail matching attached screenshots
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier
                            .background(ObsidianBg)
                            .padding(vertical = 12.dp)
                            .then(Modifier),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        com.example.ui.components.BrandLogoBadge(
                            sizeDp = 38,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 14.dp))
                        StudioTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            androidx.compose.foundation.layout.Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .background(
                                            if (selected) CobaltBright else androidx.compose.ui.graphics.Color.Transparent,
                                            androidx.compose.foundation.shape.RoundedCornerShape(2.dp)
                                        )
                                        .then(Modifier.padding(horizontal = 1.5.dp, vertical = 12.dp))
                                )
                                androidx.compose.material3.Surface(
                                    onClick = {
                                        webViewPool.flushCookies()
                                        activeTab = tab
                                    },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                                    color = if (selected) CobaltContainer else androidx.compose.ui.graphics.Color.Transparent,
                                    modifier = Modifier
                                        .testTag("nav_tab_${tab.name.lowercase()}")
                                        .padding(end = 8.dp)
                                ) {
                                    Box(
                                        contentAlignment = androidx.compose.ui.Alignment.Center,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            tint = if (selected) CobaltBright else SlateMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Crisp vertical hairline divider
                    androidx.compose.material3.VerticalDivider(
                        thickness = 1.dp,
                        color = com.example.ui.theme.HairlineSubtle
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        ActiveTabContent(
                            activeTab = activeTab,
                            chatVm = chatVm,
                            teamVm = teamVm,
                            studio3DVm = studio3DVm,
                            videoVm = videoVm,
                            settingsVm = settingsVm,
                            webViewPool = webViewPool,
                            accountState = accountState,
                            hasOpenRouterKey = hasOpenRouterKey,
                            hapticsEnabled = settingsState.preferences.hapticsEnabled,
                            isFirebaseConfigured = isFirebaseConfigured,
                            isSignedIn = isSignedIn,
                            isSigningIn = isSigningIn,
                            userEmail = userEmail,
                            onToggleFreeRouters = { accountStore.setFreeRoutersEnabled(it) },
                            onToggleExtraBuiltIn = { p, en -> accountStore.setExtraBuiltInEnabled(p, en) },
                            onAddCustomTab = { name, url -> accountStore.addCustomTab(name, url) },
                            onRemoveCustomTab = { id ->
                                accountStore.removeCustomTab(id)
                                webViewPool.removeAndDestroy(webViewPool.keyForCustom(id))
                            },
                            onMarkIntroOpened = { accountStore.markIntroProviderOpened(it) },
                            onRerunIntro = { accountStore.resetOnboarding() },
                            onSignIn = triggerGoogleSignIn,
                            onSignOut = triggerSignOut,
                            onOpenSettings = {
                                webViewPool.flushCookies()
                                activeTab = StudioTab.SETTINGS
                            }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.material3.HorizontalDivider(
                            thickness = 1.dp,
                            color = com.example.ui.theme.HairlineOutline.copy(alpha = 0.65f)
                        )
                        NavigationBar(
                            containerColor = androidx.compose.ui.graphics.Color(0xFF0C0C11),
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            StudioTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        webViewPool.flushCookies()
                                        activeTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CobaltBright,
                                        selectedTextColor = CobaltBright,
                                        indicatorColor = CobaltContainer.copy(alpha = 0.9f),
                                        unselectedIconColor = SlateMuted,
                                        unselectedTextColor = SlateMuted
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    ActiveTabContent(
                        activeTab = activeTab,
                        chatVm = chatVm,
                        teamVm = teamVm,
                        studio3DVm = studio3DVm,
                        videoVm = videoVm,
                        settingsVm = settingsVm,
                        webViewPool = webViewPool,
                        accountState = accountState,
                        hasOpenRouterKey = hasOpenRouterKey,
                        hapticsEnabled = settingsState.preferences.hapticsEnabled,
                        isFirebaseConfigured = isFirebaseConfigured,
                        isSignedIn = isSignedIn,
                        isSigningIn = isSigningIn,
                        userEmail = userEmail,
                        onToggleFreeRouters = { accountStore.setFreeRoutersEnabled(it) },
                        onToggleExtraBuiltIn = { p, en -> accountStore.setExtraBuiltInEnabled(p, en) },
                        onAddCustomTab = { name, url -> accountStore.addCustomTab(name, url) },
                        onRemoveCustomTab = { id ->
                            accountStore.removeCustomTab(id)
                            webViewPool.removeAndDestroy(webViewPool.keyForCustom(id))
                        },
                        onMarkIntroOpened = { accountStore.markIntroProviderOpened(it) },
                        onRerunIntro = { accountStore.resetOnboarding() },
                        onSignIn = triggerGoogleSignIn,
                        onSignOut = triggerSignOut,
                        onOpenSettings = {
                            webViewPool.flushCookies()
                            activeTab = StudioTab.SETTINGS
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveTabContent(
    activeTab: StudioTab,
    chatVm: ChatRelayViewModel,
    teamVm: TeamViewModel,
    studio3DVm: Studio3DViewModel,
    videoVm: VideoEditorViewModel,
    settingsVm: SettingsViewModel,
    webViewPool: RelayWebViewPool,
    accountState: AccountPrefsState,
    hasOpenRouterKey: Boolean,
    hapticsEnabled: Boolean,
    isFirebaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    userEmail: String?,
    onToggleFreeRouters: (Boolean) -> Unit,
    onToggleExtraBuiltIn: (AiProvider, Boolean) -> Unit,
    onAddCustomTab: (name: String, url: String) -> Result<CustomAiTab>,
    onRemoveCustomTab: (String) -> Unit,
    onMarkIntroOpened: (String) -> Unit,
    onRerunIntro: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onOpenSettings: () -> Unit
) {
    when (activeTab) {
        StudioTab.CHAT -> ChatRelayScreen(
            viewModel = chatVm,
            webViewPool = webViewPool,
            hasOpenRouterKey = hasOpenRouterKey,
            freeRoutersEnabled = accountState.freeRoutersEnabled,
            enabledExtraBuiltIns = accountState.enabledExtraBuiltIns,
            customTabs = accountState.customTabs,
            hapticsEnabled = hapticsEnabled,
            isFirebaseConfigured = isFirebaseConfigured,
            isSignedIn = isSignedIn,
            onSignIn = onSignIn,
            onOpenSettings = onOpenSettings
        )
        StudioTab.TEAM -> TeamScreen(
            viewModel = teamVm,
            hasOpenRouterKey = hasOpenRouterKey,
            isFirebaseConfigured = isFirebaseConfigured
        )
        StudioTab.STUDIO_3D -> Studio3DScreen(viewModel = studio3DVm)
        StudioTab.VIDEO -> VideoEditorScreen(viewModel = videoVm)
        StudioTab.SETTINGS -> SettingsScreen(
            viewModel = settingsVm,
            webViewPool = webViewPool,
            accountState = accountState,
            isFirebaseConfigured = isFirebaseConfigured,
            isSignedIn = isSignedIn,
            isSigningIn = isSigningIn,
            userEmail = userEmail,
            onToggleFreeRouters = onToggleFreeRouters,
            onToggleExtraBuiltIn = onToggleExtraBuiltIn,
            onAddCustomTab = onAddCustomTab,
            onRemoveCustomTab = onRemoveCustomTab,
            onMarkIntroOpened = onMarkIntroOpened,
            onRerunIntro = onRerunIntro,
            onSignIn = onSignIn,
            onSignOut = onSignOut
        )
    }
}
