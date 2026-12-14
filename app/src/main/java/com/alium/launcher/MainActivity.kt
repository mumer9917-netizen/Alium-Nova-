package com.alium.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alium.launcher.ui.home.HomeScreen
import com.alium.launcher.ui.home.HomeViewModel
import com.alium.launcher.ui.theme.AliumTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels {
        val container = (application as AliumApplication).container
        HomeViewModel.Factory(
            settingsRepository = container.settingsRepository,
            appRepository = container.appRepository,
            homeLayoutRepository = container.homeLayoutRepository,
            packageHelper = container.packageHelper,
            iconCache = container.iconCache
        )
    }

    private val defaultHomeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDefaultLauncherStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            BackHandler(enabled = state.isAllAppsOpen || state.isDefaultLauncher) {
                if (state.isAllAppsOpen) {
                    viewModel.setAllAppsOpen(false)
                }
            }

            AliumTheme(settings = state.settings) {
                HomeScreen(
                    state = state,
                    iconCache = viewModel.iconCache,
                    loadIcon = viewModel::loadIcon,
                    onLaunchApp = viewModel::launchApp,
                    onSetDefaultHomeClick = ::openDefaultHomeChooser,
                    onToggleAllApps = viewModel::setAllAppsOpen,
                    onCycleThemeMode = viewModel::cycleThemeMode,
                    onDismissLaunchError = viewModel::dismissLaunchError
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherResumed()
    }

    override fun onPause() {
        viewModel.onLauncherPaused()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.setAllAppsOpen(false)
    }

    private fun openDefaultHomeChooser() {
        runCatching {
            defaultHomeLauncher.launch(viewModel.createDefaultHomeIntent())
        }
    }
}
