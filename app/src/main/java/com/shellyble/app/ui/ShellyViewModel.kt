package com.shellyble.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shellyble.app.ble.BleConnectionState
import com.shellyble.app.ble.DiscoveredBleDevice
import com.shellyble.app.ble.ShellyBleManager
import com.shellyble.app.ble.ShellyBleState
import com.shellyble.app.ble.ShellyRpcCommand
import com.shellyble.app.update.AppUpdateManager
import com.shellyble.app.update.AppUpdateState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ShellyUiState(
    val ble: ShellyBleState = ShellyBleState(),
    val hasBlePermissions: Boolean = false,
    val showOnlyShelly: Boolean = true,
    val isConsoleExpanded: Boolean = false,
    val update: AppUpdateState = AppUpdateState(),
) {
    val visibleDevices: List<DiscoveredBleDevice>
        get() = if (showOnlyShelly) {
            ble.discoveredDevices.filter { it.name.contains("Shelly", ignoreCase = true) }
        } else {
            ble.discoveredDevices
        }

    val isConnected: Boolean
        get() = ble.connectionState == BleConnectionState.CONNECTED
}

class ShellyViewModel(application: Application) : AndroidViewModel(application) {

    private val bleManager = ShellyBleManager(application.applicationContext)
    private val updateManager = AppUpdateManager(application.applicationContext)
    private val hasPermissions = MutableStateFlow(bleManager.hasRequiredBlePermissions())
    private val showOnlyShelly = MutableStateFlow(true)
    private val consoleExpanded = MutableStateFlow(false)

    val uiState: StateFlow<ShellyUiState> = combine(
        bleManager.state,
        hasPermissions,
        showOnlyShelly,
        consoleExpanded,
        updateManager.state,
    ) { ble, perms, filterShelly, expanded, update ->
        ShellyUiState(
            ble = ble,
            hasBlePermissions = perms,
            showOnlyShelly = filterShelly,
            isConsoleExpanded = expanded,
            update = update,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ShellyUiState(
            ble = bleManager.state.value,
            hasBlePermissions = bleManager.hasRequiredBlePermissions(),
            update = updateManager.state.value,
        ),
    )

    fun refreshPermissionsAndBluetooth() {
        hasPermissions.value = bleManager.hasRequiredBlePermissions()
        bleManager.refreshBluetoothStatus()
    }

    fun startScan() {
        refreshPermissionsAndBluetooth()
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun toggleFilterShelly(onlyShelly: Boolean) {
        showOnlyShelly.value = onlyShelly
    }

    fun selectAndConnect(address: String) {
        bleManager.selectDevice(address)
        bleManager.connect(address)
    }

    fun connectSelected() {
        val address = uiState.value.ble.selectedAddress ?: return
        bleManager.connect(address)
    }

    fun disconnect() {
        bleManager.disconnect()
    }

    fun toggleBleAction() {
        when (uiState.value.ble.connectionState) {
            BleConnectionState.CONNECTED,
            BleConnectionState.CONNECTING,
            -> disconnect()

            BleConnectionState.SCANNING -> stopScan()
            BleConnectionState.DISCONNECTED -> startScan()
        }
    }

    fun toggleRelay() {
        bleManager.sendCommand(ShellyRpcCommand.SwitchToggle)
    }

    fun refreshRelayStatus() {
        bleManager.sendCommand(ShellyRpcCommand.SwitchGetStatus)
    }

    fun toggleStaFromIcon() {
        if (uiState.value.ble.staConnected) {
            setStaEnabled(false)
        } else {
            setStaEnabled(true)
        }
    }

    fun toggleApFromIcon() {
        if (uiState.value.ble.apEnabled == true) {
            setApEnabled(false)
        } else {
            setApEnabled(true)
        }
    }

    fun setApEnabled(enabled: Boolean) {
        bleManager.sendCommand(
            if (enabled) ShellyRpcCommand.WifiSetApOn else ShellyRpcCommand.WifiSetApOff,
        )
    }

    fun setStaEnabled(enabled: Boolean) {
        bleManager.sendCommand(
            if (enabled) ShellyRpcCommand.WifiSetStaOn else ShellyRpcCommand.WifiSetStaOff,
        )
    }

    fun refreshWifiStatus() {
        bleManager.sendCommand(ShellyRpcCommand.WifiGetStatus)
    }

    fun refreshWifiConfig() {
        bleManager.sendCommand(ShellyRpcCommand.WifiGetConfig)
    }

    fun refreshAll() {
        bleManager.sendCommand(ShellyRpcCommand.SwitchGetStatus)
        bleManager.sendCommand(ShellyRpcCommand.WifiGetStatus)
        bleManager.sendCommand(ShellyRpcCommand.WifiGetConfig)
    }

    fun toggleConsoleExpanded() {
        consoleExpanded.update { !it }
    }

    fun clearLogs() {
        bleManager.clearLogs()
    }

    fun saveUpdateRepositoryUrl(url: String): Boolean = updateManager.updateRepositoryUrl(url)

    fun checkForAppUpdates() {
        updateManager.checkForUpdates()
    }

    fun installAppUpdate() {
        updateManager.downloadAndInstallUpdate()
    }

    fun onAppResumed() {
        refreshPermissionsAndBluetooth()
        updateManager.onAppResumed()
    }

    override fun onCleared() {
        super.onCleared()
        bleManager.close()
        updateManager.close()
    }
}
