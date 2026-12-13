package com.shellyble.app

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shellyble.app.ui.ShellyHomeScreen
import com.shellyble.app.ui.ShellyViewModel
import com.shellyble.app.ui.theme.ShellyBleTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ShellyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ShellyBleTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                ) {
                    viewModel.refreshPermissionsAndBluetooth()
                    val latest = viewModel.uiState.value
                    if (latest.hasBlePermissions && latest.ble.isBluetoothEnabled) {
                        viewModel.startScan()
                    }
                }

                val enableBluetoothLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) {
                    viewModel.refreshPermissionsAndBluetooth()
                    val latest = viewModel.uiState.value
                    if (latest.hasBlePermissions && latest.ble.isBluetoothEnabled) {
                        viewModel.startScan()
                    }
                }

                val requestBlePermissions: () -> Unit = {
                    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        arrayOf(
                            Manifest.permission.BLUETOOTH_SCAN,
                            Manifest.permission.BLUETOOTH_CONNECT,
                        )
                    } else {
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    permissionLauncher.launch(requiredPermissions)
                }

                val requestEnableBluetooth: () -> Unit = {
                    val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                    enableBluetoothLauncher.launch(intent)
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.onAppResumed()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.refreshPermissionsAndBluetooth()
                    if (!uiState.hasBlePermissions) {
                        requestBlePermissions()
                    }
                }

                ShellyHomeScreen(
                    uiState = uiState,
                    onRequestPermissions = requestBlePermissions,
                    onEnableBluetooth = requestEnableBluetooth,
                    onStartScan = { viewModel.startScan() },
                    onStopScan = { viewModel.stopScan() },
                    onToggleFilterShelly = { viewModel.toggleFilterShelly(it) },
                    onSelectAndConnect = { viewModel.selectAndConnect(it) },
                    onConnectSelected = { viewModel.connectSelected() },
                    onDisconnect = { viewModel.disconnect() },
                    onToggleBleTile = { viewModel.toggleBleAction() },
                    onToggleStaTile = { viewModel.toggleStaFromIcon() },
                    onToggleRelay = { viewModel.toggleRelay() },
                    onToggleApTile = { viewModel.toggleApFromIcon() },
                    onRefreshRelayStatus = { viewModel.refreshRelayStatus() },
                    onSetApEnabled = { viewModel.setApEnabled(it) },
                    onSetStaEnabled = { viewModel.setStaEnabled(it) },
                    onRefreshWifiStatus = { viewModel.refreshWifiStatus() },
                    onRefreshWifiConfig = { viewModel.refreshWifiConfig() },
                    onRefreshAll = { viewModel.refreshAll() },
                    onToggleConsole = { viewModel.toggleConsoleExpanded() },
                    onClearLogs = { viewModel.clearLogs() },
                    onSaveUpdateRepo = { viewModel.saveUpdateRepositoryUrl(it) },
                    onCheckUpdates = { viewModel.checkForAppUpdates() },
                    onInstallUpdate = { viewModel.installAppUpdate() },
                )
            }
        }
    }
}
