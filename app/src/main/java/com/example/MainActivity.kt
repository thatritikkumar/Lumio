package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.LumioFloatingDock
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SavedWidgetsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LumioTheme
import com.example.viewmodel.LumioTab
import com.example.viewmodel.LumioViewModel
import com.example.widget.LumioAppWidgetProvider

private object LumioRoutes {
    const val ONBOARDING = "onboarding"
    const val GALLERY = "gallery"
    const val STUDIO = "studio"
    const val SAVED = "saved"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                        viewModel = viewModel,
                    )
                }
            }
        }
    }
}

@Composable
private fun LumioAppContent(
    uiState: com.example.viewmodel.LumioUiState,
    useDarkTheme: Boolean,
    snackbarMessage: String?,
    viewModel: LumioViewModel,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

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
                    onToggleChecklistItem = viewModel::toggleChecklistItem,
                    onToggleHabitDay = viewModel::toggleHabitDay,
                    onOpenWidgetInStudio = { type, size ->
                        viewModel.openWidgetInStudio(type, size)
                        navigateToTab(LumioTab.STUDIO)
                    },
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
                    onToggleChecklistItem = viewModel::toggleChecklistItem,
                    onToggleHabitDay = viewModel::toggleHabitDay,
                    onPinToHome = {
                        viewModel.saveCurrentStudioWidget { persisted ->
                            val requested = LumioAppWidgetProvider.requestPinToHomeScreen(context, persisted)
                            if (requested) {
                                viewModel.notifyMessage("Saved \"${persisted.customTitle}\" & opened home pin prompt")
                            }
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
    }
}
