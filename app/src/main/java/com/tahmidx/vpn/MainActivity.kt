package com.tahmidx.vpn

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tahmidx.vpn.data.CatalogResult
import com.tahmidx.vpn.data.CatalogServer
import com.tahmidx.vpn.data.DataStoreLastServerStore
import com.tahmidx.vpn.data.DataStoreServerPreferencesStore
import com.tahmidx.vpn.data.local.EncryptedProfileStore
import com.tahmidx.vpn.data.local.LocalCatalogRepository
import com.tahmidx.vpn.data.ServerSelectionMode
import com.tahmidx.vpn.data.social.SocialLinks
import com.tahmidx.vpn.data.social.SocialPlatform
import com.tahmidx.vpn.privacy.KillSwitchStatus
import com.tahmidx.vpn.privacy.PrivacyPreferences
import com.tahmidx.vpn.privacy.SplitMode
import com.tahmidx.vpn.ui.privacy.PrivacyViewModel
import com.tahmidx.vpn.ui.screens.DnsPickerScreen
import com.tahmidx.vpn.ui.screens.PrivacyScreen
import com.tahmidx.vpn.ui.screens.SplitTunnelScreen
import com.tahmidx.vpn.vpn.AutoServerFailures
import com.tahmidx.vpn.vpn.AutoServerSelector
import com.tahmidx.vpn.vpn.TunnelPolicy
import com.tahmidx.vpn.ui.catalog.CatalogViewModel
import com.tahmidx.vpn.ui.catalog.LoadState
import com.tahmidx.vpn.ui.insights.InsightsScreen
import com.tahmidx.vpn.ui.components.RewireBackgroundBox
import com.tahmidx.vpn.ui.components.glassBackdropLayer
import com.tahmidx.vpn.ui.components.rememberBackdropBlurSupported
import com.tahmidx.vpn.ui.components.rewireBackground
import com.tahmidx.vpn.ui.navigation.AppDestination
import com.tahmidx.vpn.ui.navigation.FloatingNavDock
import com.tahmidx.vpn.ui.profile.ProfilePreparationState
import com.tahmidx.vpn.ui.profile.ProfilePreparationViewModel
import com.tahmidx.vpn.ui.screens.CountryListLogic
import com.tahmidx.vpn.ui.screens.HomeScreen
import com.tahmidx.vpn.ui.screens.LocationsScreen
import com.tahmidx.vpn.ui.screens.SettingsScreen
import com.tahmidx.vpn.ui.settings.SettingsViewModel
import com.tahmidx.vpn.ui.stats.VpnStatsViewModel
import com.tahmidx.vpn.ui.theme.DataStoreVisualPreferencesStore
import com.tahmidx.vpn.ui.theme.TahmidxMotion
import com.tahmidx.vpn.ui.splash.BrandedSplashHost
import com.tahmidx.vpn.ui.theme.TahmidxVpnTheme
import com.tahmidx.vpn.ui.theme.isDark
import com.tahmidx.vpn.ui.update.UpdateDialog
import com.tahmidx.vpn.ui.update.UpdateUiState
import com.tahmidx.vpn.ui.update.UpdateViewModel
import com.tahmidx.vpn.vpn.ServerSwitchAction
import com.tahmidx.vpn.vpn.ServerSwitchPolicy
import com.tahmidx.vpn.vpn.TahmidxVpnService
import com.tahmidx.vpn.vpn.VpnConnectionManager
import com.tahmidx.vpn.vpn.VpnConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val quickAction = MutableStateFlow(QuickAction.None)

    override fun onCreate(savedInstanceState: Bundle?) {
        // The manifest applies the branded splash/starting theme; switch to the
        // real app theme before the first frame.
        setTheme(R.style.Theme_TahmidxVpn)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleQuickAction(intent)
        setContent { TahmidxVpnApp(quickAction) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickAction(intent)
    }

    private fun handleQuickAction(intent: Intent?) {
        when (intent?.getStringExtra(EXTRA_QUICK_ACTION)) {
            ACTION_CONNECT_LAST -> quickAction.value = QuickAction.ConnectLast
            ACTION_OPEN_LOCATIONS -> quickAction.value = QuickAction.OpenLocations
            else -> Unit
        }
        intent?.removeExtra(EXTRA_QUICK_ACTION)
    }

    companion object {
        const val EXTRA_QUICK_ACTION = "com.tahmidx.vpn.extra.QUICK_ACTION"
        const val ACTION_CONNECT_LAST = "connect_last"
        const val ACTION_OPEN_LOCATIONS = "open_locations"
    }
}

private enum class QuickAction {
    None,
    ConnectLast,
    OpenLocations,
}

private val DockGap = 10.dp
private val DockClearance = 84.dp

@Composable
private fun TahmidxVpnApp(quickAction: MutableStateFlow<QuickAction>) {
    var destination by remember { mutableStateOf(AppDestination.Home) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var pendingSwitchServerId by remember { mutableStateOf<Long?>(null) }
    var countryQuery by rememberSaveable { mutableStateOf("") }
    var expandedCountryIds by rememberSaveable { mutableStateOf(longArrayOf()) }
    val context = LocalContext.current
    val pendingQuickAction by quickAction.collectAsStateWithLifecycle()
    val lastServerStore = remember { DataStoreLastServerStore(context.applicationContext) }
    var lastServerId by remember { mutableStateOf<Long?>(null) }
    var lastServerLoaded by remember { mutableStateOf(false) }

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(DataStoreVisualPreferencesStore(context.applicationContext)),
    )
    val preferences by settingsViewModel.state.collectAsStateWithLifecycle()

    val privacyViewModel: PrivacyViewModel = viewModel()
    val privacy by privacyViewModel.preferences.collectAsStateWithLifecycle()
    val killSwitchStatus by privacyViewModel.killSwitch.collectAsStateWithLifecycle()
    val installedApps by privacyViewModel.apps.collectAsStateWithLifecycle()
    var privacyRoute by remember { mutableStateOf<PrivacyRoute?>(null) }
    var appliedPrivacyFingerprint by remember { mutableStateOf(privacy.fingerprint()) }

    BackHandler(enabled = privacyRoute != null) {
        privacyRoute = if (privacyRoute == PrivacyRoute.MAIN) null else PrivacyRoute.MAIN
    }

    val appContext = context.applicationContext
    val serverPreferencesStore = remember { DataStoreServerPreferencesStore(appContext) }
    val repository = remember { LocalCatalogRepository(EncryptedProfileStore(appContext)) }
    val viewModel: CatalogViewModel = viewModel(
        factory = CatalogViewModel.factory(repository, serverPreferencesStore),
    )
    val catalogState by viewModel.state.collectAsStateWithLifecycle()
    val importScope = rememberCoroutineScope()
    var profileMessage by remember { mutableStateOf<String?>(null) }
    var deleteProfileId by remember { mutableStateOf<Long?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importScope.launch {
            profileMessage = "Importing profile…"
            val result = withContext(Dispatchers.IO) {
                try {
                    val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: return@withContext "Unable to identify the selected file."
                    if (!name.endsWith(".ovpn", ignoreCase = true)) return@withContext "Choose an .ovpn file."
                    val input = context.contentResolver.openInputStream(uri) ?: return@withContext "Unable to open the selected file."
                    val bytes = input.use { stream ->
                        val buffer = ByteArray(8192)
                        val output = java.io.ByteArrayOutputStream()
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            if (output.size() + count > 512 * 1024) return@withContext "Profile exceeds 512 KB."
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                    val content = try { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString() } finally { bytes.fill(0) }
                    repository.import(name.dropLast(5).take(120).ifBlank { "Imported profile" }, content)
                } catch (_: Exception) { "Unable to import this profile." }
            }
            profileMessage = result ?: "Profile imported."
            if (result == null) viewModel.refreshAll()
        }
    }

    val profileViewModel: ProfilePreparationViewModel = viewModel(factory = ProfilePreparationViewModel.factory(repository))
    val preparation by profileViewModel.state.collectAsStateWithLifecycle()
    val connectionState by VpnConnectionManager.state.collectAsStateWithLifecycle()
    val connectedServerId by VpnConnectionManager.connectedServerId.collectAsStateWithLifecycle()

    val statsViewModel: VpnStatsViewModel = viewModel()
    val stats by statsViewModel.state.collectAsStateWithLifecycle()

    val updateViewModel: UpdateViewModel = viewModel()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()

    val appConfig = (catalogState.config as? LoadState.Data)?.value
    val selectedServer = catalogState.selectedServer
    val selectionMode = catalogState.selectionMode
    val eligibleServers = remember(catalogState.servers) {
        (catalogState.servers as? LoadState.Data)?.value.orEmpty()
    }
    val activeServer = remember(selectedServer, eligibleServers, connectionState, connectedServerId) {
        if (connectionState is VpnConnectionState.Connected) {
            eligibleServers.firstOrNull { it.id == connectedServerId } ?: selectedServer
        } else {
            selectedServer
        }
    }
    val coroutineScope = rememberCoroutineScope()
    var autoConnectJob by remember { mutableStateOf<Job?>(null) }
    var pendingDirectConnectServerId by remember { mutableStateOf<Long?>(null) }

    val startVpnService = {
        ContextCompat.startForegroundService(
            context,
            Intent(context, TahmidxVpnService::class.java).setAction(TahmidxVpnService.ACTION_CONNECT),
        )
    }
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            startVpnService()
        } else {
            VpnConnectionManager.clearPendingProfile()
            viewModel.clearAutomaticDisplay()
            pendingDirectConnectServerId = null
            pendingSwitchServerId = null
            VpnConnectionManager.reportError("Android VPN permission was denied.")
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    val startAutomaticConnection: () -> Unit = auto@{
        val busy = connectionState is VpnConnectionState.Connected ||
            connectionState is VpnConnectionState.Connecting ||
            connectionState is VpnConnectionState.Reconnecting ||
            connectionState is VpnConnectionState.Preparing ||
            connectionState is VpnConnectionState.Disconnecting
        if (busy) return@auto
        if (!privacy.splitPolicyValid) {
            VpnConnectionManager.reportError("Select at least one app for Only selected mode.")
            return@auto
        }
        val config = appConfig
        if (config == null) {
            VpnConnectionManager.reportError("The catalog is still loading. Try again in a moment.")
            return@auto
        }
        if (eligibleServers.none(AutoServerSelector::isEligible)) {
            VpnConnectionManager.reportError("No eligible servers are available. Choose a location or try again later.")
            return@auto
        }
        autoConnectJob?.cancel()
        autoConnectJob = coroutineScope.launch {
            val excluded = mutableSetOf<Long>()
            val lastId = lastServerId
            var started = false
            for (attempt in 0 until AutoServerSelector.MAX_PREPARATION_ATTEMPTS) {
                val healthy = AutoServerFailures.health.healthy(eligibleServers)
                val candidate = AutoServerSelector.select(
                    candidates = healthy,
                    lastConnectedServerId = lastId,
                    excludedIds = excluded,
                ) ?: break
                excluded += candidate.id
                // Show the actual selected server as soon as the attempt begins.
                viewModel.displayAutomaticTarget(candidate)
                VpnConnectionManager.markConnectionTarget(candidate.id)
                VpnConnectionManager.beginConnecting()
                when (val result = repository.profile(candidate.id)) {
                    is CatalogResult.Success -> {
                        AutoServerFailures.health.markSuccess(candidate.id)
                        VpnConnectionManager.setPendingProfile(result.value.toCharArray())
                        TunnelPolicy.apply(privacy)
                        requestNotificationPermission()
                        val consent = VpnService.prepare(context)
                        started = true
                        if (consent == null) startVpnService() else vpnPermissionLauncher.launch(consent)
                        break
                    }
                    is CatalogResult.Failure -> {
                        AutoServerFailures.health.markFailure(candidate.id)
                        VpnConnectionManager.clearConnectionTarget()
                        viewModel.displayAutomaticTarget(null)
                    }
                }
            }
            if (!started) {
                viewModel.displayAutomaticTarget(null)
                VpnConnectionManager.clearPendingProfile()
                VpnConnectionManager.clearConnectionTarget()
                VpnConnectionManager.reportError("Could not prepare an eligible server. Try again in a moment.")
            }
        }
    }

    val startSelectedConnection = start@{
        val busy = connectionState is VpnConnectionState.Connected ||
            connectionState is VpnConnectionState.Connecting ||
            connectionState is VpnConnectionState.Reconnecting ||
            connectionState is VpnConnectionState.Preparing ||
            connectionState is VpnConnectionState.Disconnecting
        if (busy) return@start
        if (!privacy.splitPolicyValid) {
            VpnConnectionManager.reportError("Select at least one app for Only selected mode.")
            return@start
        }
        if (selectionMode == ServerSelectionMode.AUTO) {
            startAutomaticConnection()
            return@start
        }
        val server = selectedServer
        val profile = server?.let { profileViewModel.takePreparedProfileChars(it.id) }
        if (server == null || profile == null) {
            VpnConnectionManager.reportError("The server is still preparing. Try again in a moment.")
        } else {
            VpnConnectionManager.setPendingProfile(profile)
            VpnConnectionManager.markConnectionTarget(server.id)
            VpnConnectionManager.beginConnecting()
            TunnelPolicy.apply(privacy)
            requestNotificationPermission()
            val consent = VpnService.prepare(context)
            if (consent == null) {
                startVpnService()
            } else {
                vpnPermissionLauncher.launch(consent)
            }
        }
    }

    LaunchedEffect(selectedServer?.id) {
        profileViewModel.onSelectedServerChanged(selectedServer?.id)
    }
    LaunchedEffect(lastServerLoaded, lastServerId) {
        if (lastServerLoaded) viewModel.initializeSelection(lastServerId)
    }
    LaunchedEffect(connectionState) {
        if (connectionState is VpnConnectionState.Disconnected ||
            connectionState is VpnConnectionState.Idle ||
            connectionState is VpnConnectionState.Error
        ) {
            viewModel.clearAutomaticDisplay()
        }
    }
    // Seamless manual profile preparation: the encrypted local profile is read
    // on selection, on every resume, and after a disconnect. During an explicit
    // switch, prepare the new profile while the old tunnel is up.
    LaunchedEffect(
        selectedServer?.id,
        selectionMode,
        resumeTick,
        connectionState,
        pendingSwitchServerId,
    ) {
        if (selectionMode != ServerSelectionMode.MANUAL) return@LaunchedEffect
        val active = connectionState is VpnConnectionState.Connected ||
            connectionState is VpnConnectionState.Connecting ||
            connectionState is VpnConnectionState.Reconnecting
        if (pendingSwitchServerId == null && active) {
            return@LaunchedEffect
        }
        profileViewModel.ensurePrepared(selectedServer)
    }
    // Direct connect from Locations in manual mode waits for the prepared profile.
    LaunchedEffect(
        pendingDirectConnectServerId,
        selectedServer?.id,
        privacy.splitPolicyValid,
        preparation,
        connectionState,
    ) {
        val targetId = pendingDirectConnectServerId ?: return@LaunchedEffect
        val server = selectedServer
        if (server == null || server.id != targetId) {
            if (server != null) pendingDirectConnectServerId = null
            return@LaunchedEffect
        }
        if (!privacy.splitPolicyValid) {
            pendingDirectConnectServerId = null
            VpnConnectionManager.reportError("Select at least one app for Only selected mode.")
            return@LaunchedEffect
        }
        val idle = connectionState is VpnConnectionState.Idle ||
            connectionState is VpnConnectionState.Disconnected ||
            connectionState is VpnConnectionState.Error
        if (!idle) {
            pendingDirectConnectServerId = null
            return@LaunchedEffect
        }
        when (preparation) {
            is ProfilePreparationState.Ready -> {
                val profile = profileViewModel.takePreparedProfileChars(targetId) ?: return@LaunchedEffect
                pendingDirectConnectServerId = null
                VpnConnectionManager.setPendingProfile(profile)
                VpnConnectionManager.markConnectionTarget(targetId)
                VpnConnectionManager.beginConnecting()
                TunnelPolicy.apply(privacy)
                requestNotificationPermission()
                val consent = VpnService.prepare(context)
                if (consent == null) startVpnService() else vpnPermissionLauncher.launch(consent)
            }
            is ProfilePreparationState.Error -> pendingDirectConnectServerId = null
            else -> Unit
        }
    }
    LaunchedEffect(connectionState, connectedServerId) {
        if (connectionState is VpnConnectionState.Connected && connectedServerId != null) {
            lastServerStore.setLastServerId(connectedServerId!!)
        }
    }
    // A privacy policy change only reconnects an already active tunnel; new
    // connections pick the policy up directly from TunnelPolicy.
    LaunchedEffect(privacy) {
        val fingerprint = privacy.fingerprint()
        if (fingerprint != appliedPrivacyFingerprint) {
            appliedPrivacyFingerprint = fingerprint
            if (connectionState is VpnConnectionState.Connected) {
                context.startService(
                    Intent(context, TahmidxVpnService::class.java)
                        .setAction(TahmidxVpnService.ACTION_RECONNECT),
                )
            }
        }
    }
    LaunchedEffect(Unit) { privacyViewModel.refreshKillSwitch() }
    LaunchedEffect(Unit) {
        lastServerStore.lastServerId.collect { id ->
            lastServerId = id
            lastServerLoaded = true
        }
    }
    LaunchedEffect(
        lastServerId,
        lastServerLoaded,
        catalogState.servers,
        catalogState.selectedServer,
        catalogState.selectionMode,
        catalogState.manualServerId,
    ) {
        if (!lastServerLoaded) return@LaunchedEffect
        if (catalogState.selectionMode != ServerSelectionMode.MANUAL) return@LaunchedEffect
        val targetId = catalogState.manualServerId ?: lastServerId ?: return@LaunchedEffect
        viewModel.restoreLastServer(targetId)
    }
    LaunchedEffect(
        pendingSwitchServerId,
        preparation,
        connectionState,
        connectedServerId,
        selectedServer?.id,
    ) {
        val targetId = pendingSwitchServerId ?: return@LaunchedEffect
        val busy = connectionState is VpnConnectionState.Connected ||
            connectionState is VpnConnectionState.Connecting ||
            connectionState is VpnConnectionState.Reconnecting ||
            connectionState is VpnConnectionState.Preparing
        when (
            ServerSwitchPolicy.decide(
                targetServerId = targetId,
                selectedServerId = selectedServer?.id,
                profileReady = preparation is ProfilePreparationState.Ready,
                activeServerId = connectedServerId,
                busy = busy,
                disconnecting = connectionState is VpnConnectionState.Disconnecting,
            )
        ) {
            ServerSwitchAction.Wait -> Unit
            ServerSwitchAction.Clear -> pendingSwitchServerId = null
            ServerSwitchAction.Disconnect -> {
                context.startService(
                    Intent(context, TahmidxVpnService::class.java)
                        .setAction(TahmidxVpnService.ACTION_DISCONNECT),
                )
            }
            ServerSwitchAction.Connect -> {
                val profile = profileViewModel.takePreparedProfileChars(targetId)
                if (profile != null) {
                    VpnConnectionManager.setPendingProfile(profile)
                    VpnConnectionManager.markConnectionTarget(targetId)
                    VpnConnectionManager.beginConnecting()
                    requestNotificationPermission()
                    val consent = VpnService.prepare(context)
                    pendingSwitchServerId = null
                    if (consent == null) {
                        startVpnService()
                    } else {
                        vpnPermissionLauncher.launch(consent)
                    }
                }
            }
        }
    }
    LaunchedEffect(
        pendingQuickAction,
        lastServerId,
        lastServerLoaded,
        catalogState.servers,
        catalogState.selectedServer,
        catalogState.rememberedServerMessage,
        selectionMode,
        catalogState.manualServerId,
        preparation,
        connectionState,
    ) {
        when (pendingQuickAction) {
            QuickAction.OpenLocations -> {
                destination = AppDestination.Locations
                quickAction.value = QuickAction.None
            }
            QuickAction.ConnectLast -> {
                if (!lastServerLoaded) return@LaunchedEffect
                if (catalogState.servers is LoadState.Loading) return@LaunchedEffect
                val idle = connectionState is VpnConnectionState.Idle ||
                    connectionState is VpnConnectionState.Disconnected ||
                    connectionState is VpnConnectionState.Error
                if (!idle) {
                    quickAction.value = QuickAction.None
                    return@LaunchedEffect
                }
                if (selectionMode == ServerSelectionMode.AUTO) {
                    if (catalogState.servers is LoadState.Empty ||
                        catalogState.servers is LoadState.Error ||
                        eligibleServers.none(AutoServerSelector::isEligible)
                    ) {
                        destination = AppDestination.Locations
                        quickAction.value = QuickAction.None
                        return@LaunchedEffect
                    }
                    startSelectedConnection()
                    quickAction.value = QuickAction.None
                    return@LaunchedEffect
                }
                val targetId = catalogState.manualServerId ?: lastServerId
                if (targetId == null) {
                    destination = AppDestination.Locations
                    quickAction.value = QuickAction.None
                    return@LaunchedEffect
                }
                viewModel.restoreLastServer(targetId)
                if (catalogState.rememberedServerMessage != null ||
                    catalogState.servers is LoadState.Empty ||
                    catalogState.servers is LoadState.Error
                ) {
                    destination = AppDestination.Locations
                    quickAction.value = QuickAction.None
                    return@LaunchedEffect
                }
                val selected = catalogState.selectedServer
                if (selected == null) return@LaunchedEffect
                if (selected.id != targetId) {
                    // The persisted manual target is not available; let the user choose.
                    destination = AppDestination.Locations
                    quickAction.value = QuickAction.None
                    return@LaunchedEffect
                }
                if (preparation is ProfilePreparationState.Ready) {
                    startSelectedConnection()
                    quickAction.value = QuickAction.None
                }
            }
            QuickAction.None -> Unit
        }
    }

    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    profileViewModel.clear()
                    statsViewModel.setForeground(false)
                }
                Lifecycle.Event.ON_START -> {
                    statsViewModel.setForeground(true)
                    privacyViewModel.refreshKillSwitch()
                    resumeTick += 1
                }
                else -> Unit
            }
        }
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    val dockBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val blurSupported = rememberBackdropBlurSupported()
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    val showDock = privacyRoute == null
    LaunchedEffect(showDock) {
        if (!showDock) dockBounds = null
    }

    TahmidxVpnTheme(
        darkTheme = preferences.themeMode.isDark(),
    ) {
        BrandedSplashHost(reduceMotion = preferences.reduceMotion) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // Page surface owns the neutral background artwork so the floating
            // dock can sample real page pixels behind it (API 31+ hardware blur).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassBackdropLayer(
                        bounds = if (showDock && blurSupported) dockBounds else null,
                        cornerRadius = 32.dp,
                        blurRadius = 20.dp,
                        enabled = blurSupported,
                    )
                    .rewireBackground(),
            ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
            ) { innerPadding ->
                val contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + DockClearance,
                )
                AnimatedContent(
                    targetState = destination,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        fadeIn(tween(if (preferences.reduceMotion) 0 else TahmidxMotion.standard)) togetherWith
                            fadeOut(tween(if (preferences.reduceMotion) 0 else TahmidxMotion.quick))
                    },
                    label = "destination",
                ) { currentDestination ->
                    when (currentDestination) {
                        AppDestination.Home -> HomeScreen(
                            selectedServer = activeServer,
                            selectionMode = selectionMode,
                            config = catalogState.config,
                            reduceMotion = preferences.reduceMotion,
                            preparation = preparation,
                            connectionState = connectionState,
                            canConnect = privacy.splitPolicyValid &&
                                if (selectionMode == ServerSelectionMode.AUTO) {
                                    eligibleServers.any(AutoServerSelector::isEligible)
                                } else {
                                    selectedServer?.connectionAvailable == true &&
                                        preparation is ProfilePreparationState.Ready
                                },
                            switching = pendingSwitchServerId != null,
                            rememberedServerMessage = catalogState.rememberedServerMessage,
                            stats = stats,
                            appName = stringResource(R.string.app_name),
                            onLocationClick = { destination = AppDestination.Locations },
                            onRetryPreparation = { profileViewModel.retry(selectedServer) },
                            onConnect = startSelectedConnection,
                            onDisconnect = {
                                pendingSwitchServerId = null
                                pendingDirectConnectServerId = null
                                if (autoConnectJob?.isActive == true) {
                                    autoConnectJob?.cancel()
                                    autoConnectJob = null
                                    VpnConnectionManager.clearPendingProfile()
                                    VpnConnectionManager.clearConnectionTarget()
                                    viewModel.clearAutomaticDisplay()
                                    VpnConnectionManager.post(VpnConnectionState.Disconnected)
                                } else {
                                    viewModel.clearAutomaticDisplay()
                                    context.startService(
                                        Intent(context, TahmidxVpnService::class.java)
                                            .setAction(TahmidxVpnService.ACTION_DISCONNECT),
                                    )
                                }
                            },
                            onRetryCatalog = viewModel::refreshAll,
                            protection = privacy,
                            onAdBlockingChange = privacyViewModel::setAdBlocking,
                            onOpenDns = { privacyRoute = PrivacyRoute.DNS },
                            onOpenSplit = {
                                privacyViewModel.loadApps()
                                privacyRoute = PrivacyRoute.SPLIT
                            },
                            contentPadding = contentPadding,
                        )

                        AppDestination.Locations -> LocationsScreen(
                            countries = catalogState.countries,
                            servers = catalogState.servers,
                            selectedServerId = activeServer?.id,
                            connectedServerId = if (connectionState is VpnConnectionState.Connected) {
                                connectedServerId
                            } else {
                                null
                            },
                            selectionMode = selectionMode,
                            favoriteServerIds = catalogState.favoriteServerIds,
                            canLoadMore = catalogState.nextServerPage != null,
                            isLoadingMore = catalogState.isLoadingMore,
                            reduceMotion = preferences.reduceMotion,
                            query = countryQuery,
                            onQueryChange = { countryQuery = it },
                            expandedCountryIds = expandedCountryIds,
                            onToggleCountry = { id ->
                                expandedCountryIds = CountryListLogic.toggle(expandedCountryIds, id)
                            },
                            onSelectAutomatic = { viewModel.selectAutomatic() },
                            onServerSelected = { server ->
                                val active = connectionState is VpnConnectionState.Connected ||
                                    connectionState is VpnConnectionState.Connecting ||
                                    connectionState is VpnConnectionState.Reconnecting
                                pendingSwitchServerId = if (
                                    active &&
                                    connectedServerId != null &&
                                    connectedServerId != server.id
                                ) {
                                    server.id
                                } else {
                                    null
                                }
                                pendingDirectConnectServerId = null
                                viewModel.selectServer(server)
                                destination = AppDestination.Home
                            },
                            onServerConnect = { server ->
                                viewModel.selectServer(server)
                                destination = AppDestination.Home
                                val active = connectionState is VpnConnectionState.Connected ||
                                    connectionState is VpnConnectionState.Connecting ||
                                    connectionState is VpnConnectionState.Reconnecting
                                when {
                                    active && connectedServerId == server.id -> Unit
                                    active && connectedServerId != null -> {
                                        pendingDirectConnectServerId = null
                                        pendingSwitchServerId = server.id
                                    }
                                    !active -> {
                                        pendingSwitchServerId = null
                                        pendingDirectConnectServerId = server.id
                                    }
                                }
                            },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onRetry = viewModel::refreshAll,
                            onLoadMore = viewModel::loadMoreServers,
                            onImport = { importLauncher.launch(arrayOf("application/x-openvpn-profile", "application/octet-stream", "text/plain")) },
                            onDeleteSelected = { deleteProfileId = catalogState.selectedServer?.id },
                            profileMessage = profileMessage,
                            contentPadding = contentPadding,
                        )

                        AppDestination.Insights -> InsightsScreen(
                            reduceMotion = preferences.reduceMotion,
                            connectionState = connectionState,
                            activeServer = activeServer,
                            stats = stats,
                            catalogServers = eligibleServers,
                            contentPadding = contentPadding,
                        )

                        AppDestination.Settings -> SettingsScreen(
                            preferences = preferences,
                            connectionState = connectionState,
                            selectedLocation = activeServer?.let { "${it.country.name} · ${it.name}" },
                            selectionMode = selectionMode,
                            appVersion = updateViewModel.installedVersionName,
                            checkingForUpdates = updateState is UpdateUiState.Checking,
                            onThemeModeChanged = settingsViewModel::setThemeMode,
                            onReduceMotionChanged = settingsViewModel::setReduceMotion,
                            onCheckForUpdates = { updateViewModel.checkForUpdates(manual = true) },
                            onOpenSocial = { platform -> openSocial(context, platform) },
                            onOpenPrivacy = { privacyRoute = PrivacyRoute.MAIN },
                            onOpenLocations = { destination = AppDestination.Locations },
                            contentPadding = contentPadding,
                        )
                    }
                }
            }
            }

            if (showDock) {
                FloatingNavDock(
                    selected = destination,
                    onSelect = { destination = it },
                    reduceMotion = preferences.reduceMotion,
                    blurEnabled = blurSupported,
                    onBoundsChanged = { dockBounds = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = dockBottomInset + DockGap),
                )
            }

            deleteProfileId?.let { id ->
                AlertDialog(
                    onDismissRequest = { deleteProfileId = null },
                    title = { Text("Remove profile?") },
                    text = { Text("This removes the saved local profile. Disconnect before removing an active profile.") },
                    confirmButton = {
                        TextButton(onClick = {
                            deleteProfileId = null
                            if (connectionState is VpnConnectionState.Connected || connectionState is VpnConnectionState.Connecting || connectionState is VpnConnectionState.Reconnecting) {
                                profileMessage = "Disconnect before removing a profile."
                            } else importScope.launch {
                                profileMessage = if (repository.delete(id)) "Profile removed." else "Could not remove profile."
                                profileViewModel.clear()
                                viewModel.selectAutomatic()
                                viewModel.refreshAll()
                            }
                        }) { Text("Remove") }
                    },
                    dismissButton = { TextButton(onClick = { deleteProfileId = null }) { Text("Cancel") } },
                )
            }

            UpdateDialog(
                state = updateState,
                onDismiss = updateViewModel::dismiss,
            )

            privacyRoute?.let { route ->
                RewireBackgroundBox(Modifier.fillMaxSize()) {
                    when (route) {
                        PrivacyRoute.MAIN -> PrivacyScreen(
                            preferences = privacy,
                            connectionState = connectionState,
                            killSwitch = killSwitchStatus,
                            onBack = { privacyRoute = null },
                            onAdBlockingChange = privacyViewModel::setAdBlocking,
                            onUseAdGuard = privacyViewModel::useAdGuardDns,
                            onOpenDns = { privacyRoute = PrivacyRoute.DNS },
                            onOpenSplit = {
                                privacyViewModel.loadApps()
                                privacyRoute = PrivacyRoute.SPLIT
                            },
                            onOpenVpnSettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(android.provider.Settings.ACTION_VPN_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                            onResume = privacyViewModel::refreshKillSwitch,
                        )

                        PrivacyRoute.DNS -> DnsPickerScreen(
                            preferences = privacy,
                            onBack = { privacyRoute = PrivacyRoute.MAIN },
                            onAutomatic = privacyViewModel::setAutomaticDns,
                            onProvider = privacyViewModel::setDnsProvider,
                            onCustom = privacyViewModel::setCustomDns,
                        )

                        PrivacyRoute.SPLIT -> SplitTunnelScreen(
                            preferences = privacy,
                            apps = installedApps,
                            onBack = { privacyRoute = PrivacyRoute.MAIN },
                            onMode = privacyViewModel::setSplitMode,
                            onTogglePackage = { pkg ->
                                val updated = if (pkg in privacy.splitPackages) {
                                    privacy.splitPackages - pkg
                                } else {
                                    privacy.splitPackages + pkg
                                }
                                privacyViewModel.setSplitPackages(updated)
                            },
                            onClear = { privacyViewModel.setSplitPackages(emptySet()) },
                            onLoad = privacyViewModel::loadApps,
                        )
                    }
                }
            }
        }
        }
    }
}

private enum class PrivacyRoute { MAIN, DNS, SPLIT }

private fun openSocial(context: android.content.Context, platform: SocialPlatform) {
    platform.url?.let { openExternalUrl(context, it) }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    if (!SocialLinks.isSafeWebUrl(url)) return
    val uri = Uri.parse(url)
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
