package com.example

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.audio.LumioMediaCoordinator
import com.example.data.local.SavedWidgetEntity
import com.example.model.WidgetType
import com.example.ui.components.DeliveryManagerSheet
import com.example.ui.components.LumioFloatingDock
import com.example.ui.components.NotesManagerSheet
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SavedWidgetsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LumioTheme
import com.example.viewmodel.LumioTab
import com.example.viewmodel.LumioViewModel
import com.example.widget.LumioAppWidgetProvider
import com.example.widget.PinWidgetResult

private object LumioRoutes {
    const val ONBOARDING = "onboarding"
    const val GALLERY = "gallery"
    const val STUDIO = "studio"
    const val SAVED = "saved"
}

class MainActivity : ComponentActivity() {

    private var openDeliveryManagerSignal by mutableStateOf(0)
    private var openNotesManagerSignal by mutableStateOf(0)
    private var pendingSharedNote by mutableStateOf<Pair<String?, String>?>(null)

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        if (incoming.getBooleanExtra(EXTRA_OPEN_DELIVERY_MANAGER, false)) {
            openDeliveryManagerSignal++
        }
        if (incoming.getBooleanExtra(EXTRA_OPEN_NOTES_MANAGER, false)) {
            openNotesManagerSignal++
        }
        if (incoming.action == Intent.ACTION_SEND && incoming.type?.startsWith("text/") == true) {
            val sharedBody = incoming.getStringExtra(Intent.EXTRA_TEXT)
            val sharedSubject = incoming.getStringExtra(Intent.EXTRA_SUBJECT)
            if (!sharedBody.isNullOrBlank()) {
                pendingSharedNote = sharedSubject to sharedBody
                incoming.action = null
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: LumioViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = uiState.appDarkThemeOverride ?: systemDark

            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            LumioTheme(darkTheme = useDarkTheme) {
                if (uiState.isReady) {
                    LumioAppContent(
                        uiState = uiState,
                        useDarkTheme = useDarkTheme,
                        snackbarMessage = snackbarMessage,
                        openDeliveryManagerSignal = openDeliveryManagerSignal,
                        openNotesManagerSignal = openNotesManagerSignal,
                        pendingSharedNote = pendingSharedNote,
                        onConsumedSharedNote = { pendingSharedNote = null },
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    companion object {
        const val EXTRA_OPEN_DELIVERY_MANAGER = "extra_lumio_open_delivery_manager"
        const val EXTRA_OPEN_NOTES_MANAGER = "extra_lumio_open_notes_manager"
    }
}

@Composable
private fun LumioAppContent(
    uiState: com.example.viewmodel.LumioUiState,
    useDarkTheme: Boolean,
    snackbarMessage: String?,
    openDeliveryManagerSignal: Int,
    openNotesManagerSignal: Int,
    pendingSharedNote: Pair<String?, String>?,
    onConsumedSharedNote: () -> Unit,
    viewModel: LumioViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingUnsupportedPinEntity by remember { mutableStateOf<SavedWidgetEntity?>(null) }
    var pendingPinAfterPermissions by remember { mutableStateOf<SavedWidgetEntity?>(null) }
    var showDeliveryManager by remember { mutableStateOf(false) }
    var showNotesManager by remember { mutableStateOf(false) }

    LaunchedEffect(openDeliveryManagerSignal) {
        if (openDeliveryManagerSignal > 0) {
            showDeliveryManager = true
        }
    }

    LaunchedEffect(openNotesManagerSignal) {
        if (openNotesManagerSignal > 0) {
            showNotesManager = true
        }
    }

    LaunchedEffect(pendingSharedNote) {
        if (pendingSharedNote != null) {
            viewModel.importSharedNote(pendingSharedNote.first, pendingSharedNote.second)
            showNotesManager = true
            onConsumedSharedNote()
        }
    }

    val linkNotesFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.linkNotesFile(uri)
        }
    }

    val openNotificationAccessSettings: () -> Unit = {
        runCatching {
            context.startActivity(LumioMediaCoordinator.openNotificationAccessSettingsIntent())
        }.onFailure {
            viewModel.notifyMessage("Open Settings > Notification access > Lumio to sync audio, deliveries & notes")
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val executePinToHome: (SavedWidgetEntity) -> Unit = { entity ->
        when (LumioAppWidgetProvider.requestPinToHomeScreen(context, entity)) {
            PinWidgetResult.PromptOpened -> {
                viewModel.notifyMessage("Ready to add \"${entity.customTitle}\" to your Home Screen")
            }

            PinWidgetResult.UnsupportedLauncher -> {
                pendingUnsupportedPinEntity = entity
            }
        }
    }

    val livePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.onPermissionsUpdated()
        val calendarGranted = results[Manifest.permission.READ_CALENDAR] == true
        val locationGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val deferredPin = pendingPinAfterPermissions
        pendingPinAfterPermissions = null

        if (deferredPin != null) {
            executePinToHome(deferredPin)
        } else if (calendarGranted || locationGranted) {
            viewModel.notifyMessage("Live device auto-sync connected")
        }
    }

    val requestLivePermissions: () -> Unit = {
        val missing = buildList {
            if (!uiState.telemetry.calendarPermissionGranted) add(Manifest.permission.READ_CALENDAR)
            if (!uiState.telemetry.locationPermissionGranted) add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (missing.isNotEmpty()) {
            livePermissionsLauncher.launch(missing.toTypedArray())
        } else {
            viewModel.onPermissionsUpdated()
            viewModel.notifyMessage("Live device auto-sync is active")
        }
    }

    val pinEntityWithLiveSync: (SavedWidgetEntity) -> Unit = { entity ->
        val widgetType = entity.resolvedType()
        val neededPermission = when (widgetType) {
            WidgetType.AGENDA, WidgetType.CALENDAR, WidgetType.DAY_PLANNER ->
                if (!uiState.telemetry.calendarPermissionGranted) Manifest.permission.READ_CALENDAR else null
            WidgetType.WEATHER_PREMIUM, WidgetType.FORECAST ->
                if (!uiState.telemetry.locationPermissionGranted) Manifest.permission.ACCESS_COARSE_LOCATION else null
            else -> null
        }
        if (neededPermission != null) {
            pendingPinAfterPermissions = entity
            livePermissionsLauncher.launch(arrayOf(neededPermission))
        } else {
            executePinToHome(entity)
        }
    }

    LaunchedEffect(snackbarMessage) {
        if (snackbarMessage != null) {
            snackbarHostState.showSnackbar(snackbarMessage)
            viewModel.clearSnackbar()
        }
    }

    val startDestination = if (uiState.onboardingCompleted) LumioRoutes.GALLERY else LumioRoutes.ONBOARDING

    val navigateToTab: (LumioTab) -> Unit = { tab ->
        val route = when (tab) {
            LumioTab.GALLERY -> LumioRoutes.GALLERY
            LumioTab.STUDIO -> LumioRoutes.STUDIO
            LumioTab.SAVED -> LumioRoutes.SAVED
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(LumioRoutes.ONBOARDING) {
                OnboardingScreen(
                    onFinish = {
                        viewModel.completeOnboarding()
                        navController.navigate(LumioRoutes.GALLERY) {
                            popUpTo(LumioRoutes.ONBOARDING) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(LumioRoutes.GALLERY) {
                GalleryScreen(
                    uiState = uiState,
                    onToggleAppTheme = { viewModel.toggleAppDarkTheme(useDarkTheme) },
                    onSelectPreset = viewModel::selectGalleryPreset,
                    onSelectCategory = viewModel::selectCategory,
                    onToggleMusicPlay = viewModel::toggleMusicPlay,
                    onToggleMusicFavorite = viewModel::toggleMusicFavorite,
                    onMusicPrevious = viewModel::skipMusicPrevious,
                    onMusicNext = viewModel::skipMusicNext,
                    onToggleMusicShuffle = viewModel::toggleMusicShuffle,
                    onToggleChecklistItem = viewModel::toggleChecklistItem,
                    onToggleHabitDay = viewModel::toggleHabitDay,
                    onOpenWidgetInStudio = { type, size ->
                        viewModel.openWidgetInStudio(type, size)
                        navigateToTab(LumioTab.STUDIO)
                    },
                    onPinWidget = { type, size ->
                        viewModel.saveQuickPinWidget(
                            widgetType = type,
                            size = size,
                            surfaceTheme = uiState.galleryPreset,
                        ) { persisted ->
                            pinEntityWithLiveSync(persisted)
                        }
                    },
                    onRequestLivePermissions = requestLivePermissions,
                    onOpenMediaSyncSettings = openNotificationAccessSettings,
                    onOpenDeliveryManager = { showDeliveryManager = true },
                    onOpenNotesManager = { showNotesManager = true },
                )
            }

            composable(LumioRoutes.STUDIO) {
                StudioScreen(
                    uiState = uiState,
                    onBackToGallery = { navigateToTab(LumioTab.GALLERY) },
                    onToggleAppTheme = { viewModel.toggleAppDarkTheme(useDarkTheme) },
                    onSelectSize = viewModel::updateStudioSize,
                    onSelectSurface = viewModel::updateStudioSurface,
                    onSelectAccent = viewModel::updateStudioAccent,
                    onToggleMusicPlay = viewModel::toggleMusicPlay,
                    onToggleMusicFavorite = viewModel::toggleMusicFavorite,
                    onMusicPrevious = viewModel::skipMusicPrevious,
                    onMusicNext = viewModel::skipMusicNext,
                    onToggleMusicShuffle = viewModel::toggleMusicShuffle,
                    onToggleChecklistItem = viewModel::toggleChecklistItem,
                    onToggleHabitDay = viewModel::toggleHabitDay,
                    onOpenNotificationAccess = openNotificationAccessSettings,
                    onManageDeliveries = { showDeliveryManager = true },
                    onManageNotes = { showNotesManager = true },
                    onPinToHome = {
                        viewModel.saveCurrentStudioWidget { persisted ->
                            pinEntityWithLiveSync(persisted)
                        }
                    },
                )
            }

            composable(LumioRoutes.SAVED) {
                SavedWidgetsScreen(
                    uiState = uiState,
                    onToggleAppTheme = { viewModel.toggleAppDarkTheme(useDarkTheme) },
                    onSelectSyncMode = viewModel::selectSyncMode,
                    onEditWidget = { entity ->
                        viewModel.openSavedWidgetInStudio(entity)
                        navigateToTab(LumioTab.STUDIO)
                    },
                    onPinWidget = { entity ->
                        pinEntityWithLiveSync(entity)
                    },
                    onDeleteWidget = viewModel::deleteSavedWidget,
                    onBrowseGallery = { navigateToTab(LumioTab.GALLERY) },
                )
            }
        }

        if (currentRoute != null && currentRoute != LumioRoutes.ONBOARDING) {
            val activeTab = when (currentRoute) {
                LumioRoutes.STUDIO -> LumioTab.STUDIO
                LumioRoutes.SAVED -> LumioTab.SAVED
                else -> LumioTab.GALLERY
            }
            LumioFloatingDock(
                currentTab = activeTab,
                onSelectTab = navigateToTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
        )

        if (showDeliveryManager) {
            DeliveryManagerSheet(
                deliveryState = uiState.deliveryState,
                onDismiss = { showDeliveryManager = false },
                onOpenNotificationAccess = openNotificationAccessSettings,
                onRescanNotifications = viewModel::rescanDeliveryNotifications,
                onSaveDelivery = viewModel::saveManualDelivery,
                onTogglePin = viewModel::togglePinDelivery,
                onAdvanceStage = viewModel::advanceDeliveryStage,
                onDeleteDelivery = viewModel::deleteDelivery,
                onClearDelivered = viewModel::clearDeliveredOrders,
            )
        }

        if (showNotesManager) {
            NotesManagerSheet(
                notesState = uiState.notesState,
                onDismiss = { showNotesManager = false },
                onOpenNotificationAccess = openNotificationAccessSettings,
                onRescanNotifications = viewModel::rescanNotesNotifications,
                onLinkFile = {
                    linkNotesFileLauncher.launch(arrayOf("text/markdown", "text/plain", "text/*"))
                },
                onSyncLinkedFile = viewModel::syncLinkedNotesFile,
                onUnlinkFile = viewModel::unlinkNotesFile,
                onUpdateListMeta = viewModel::updateNotesListMeta,
                onAddTasks = viewModel::addNotesTasks,
                onToggleItem = viewModel::toggleChecklistItem,
                onEditItem = viewModel::editNotesItem,
                onDeleteItem = viewModel::deleteNotesItem,
                onClearCompleted = viewModel::clearCompletedNotes,
            )
        }

        pendingUnsupportedPinEntity?.let { entity ->
            AlertDialog(
                onDismissRequest = { pendingUnsupportedPinEntity = null },
                title = {
                    Text(
                        text = "Add \"${entity.customTitle}\" to Home Screen",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Text(
                        text = "Your launcher does not support one-tap widget pinning. Long-press an empty area on your Home Screen, tap Widgets, and drag the Lumio Widget onto your screen. \"${entity.customTitle}\" is already bound and will auto-sync live device data.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { pendingUnsupportedPinEntity = null }) {
                        Text("Got it")
                    }
                },
            )
        }
    }
}
