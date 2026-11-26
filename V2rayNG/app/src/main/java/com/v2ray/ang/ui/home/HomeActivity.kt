package com.v2ray.ang.ui.home

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.enums.PermissionType
import com.v2ray.ang.extension.toast
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.base.HelperBaseComponentActivity
import com.v2ray.ang.ui.main.MainActivity
import com.v2ray.ang.ui.main.MainRepository
import com.v2ray.ang.util.Utils

class HomeActivity : HelperBaseComponentActivity() {

    private val homeViewModel: HomeViewModel by viewModels {
        HomeViewModel.Factory(application, MainRepository(application as AngApplication))
    }

    private val requestVpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) startV2Ray()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkAndRequestPermission(PermissionType.POST_NOTIFICATIONS) {}
    }

    override fun onStart() {
        super.onStart()
        homeViewModel.onAction(HomeAction.Refresh)
    }

    @Composable
    override fun ScreenContent() {
        BackHandler { moveTaskToBack(false) }
        val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
        HomeScreen(
            uiState = uiState,
            onAction = { action ->
                when (action) {
                    HomeAction.ToggleConnection -> handleToggleConnection()
                    HomeAction.Refresh -> homeViewModel.onAction(action)
                }
            },
            onOpenMyConfigs = { startActivity(Intent(this, MainActivity::class.java)) },
            onOpenTelegram = { Utils.openUri(this, AppConfig.AIMOBIX_TG_URL) },
            onOpenGithub = { Utils.openUri(this, AppConfig.AIMOBIX_GITHUB_URL) },
            onComingSoon = { toast(R.string.home_coming_soon) }
        )
    }

    private fun handleToggleConnection() {
        if (homeViewModel.uiState.value.isRunning) {
            LauncherManager.stopService(this)
        } else {
            requestServiceStart()
        }
    }

    private fun requestServiceStart() {
        if (!SettingsManager.isVpnMode()) {
            startV2Ray()
            return
        }
        val intent = VpnService.prepare(this)
        if (intent == null) startV2Ray() else requestVpnPermission.launch(intent)
    }

    private fun startV2Ray() {
        if (homeViewModel.uiState.value.selectedGuid.isNullOrEmpty()) {
            toast(R.string.app_tile_first_use)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            checkAndRequestPermission(PermissionType.ACCESS_LOCAL_NETWORK) {}
        }
        homeViewModel.onConnectingStarted()
        LauncherManager.startService(this)
    }
}
