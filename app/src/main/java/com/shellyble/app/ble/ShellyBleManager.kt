package com.shellyble.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiscoveredBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
)

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED,
}

data class ShellyBleState(
    val isBleHardwareAvailable: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val discoveredDevices: List<DiscoveredBleDevice> = emptyList(),
    val selectedAddress: String? = null,
    val connectedDeviceName: String? = null,
    val isBusy: Boolean = false,
    val relayOn: Boolean? = null,
    val temperatureC: Double? = null,
    val staIp: String? = null,
    val staConnected: Boolean = false,
    val staEnabled: Boolean? = null,
    val apEnabled: Boolean? = null,
    val statusMessage: String? = null,
    val rpcLog: List<String> = emptyList(),
)

class ShellyBleManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(
        ShellyBleState(
            isBleHardwareAvailable = context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
                bluetoothAdapter != null,
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
        ),
    )
    val state: StateFlow<ShellyBleState> = _state.asStateFlow()

    private var scanner: BluetoothLeScanner? = null
    private var scanTimeoutJob: Job? = null
    private var connectJob: Job? = null
    private var gattSetupJob: Job? = null

    @Volatile
    private var activeGatt: BluetoothGatt? = null
    private var negotiatedMtu: Int = 23

    private var txControlChar: BluetoothGattCharacteristic? = null
    private var rxControlChar: BluetoothGattCharacteristic? = null
    private var rpcDataChar: BluetoothGattCharacteristic? = null

    private val commandChannel = Channel<ShellyRpcCommand>(Channel.UNLIMITED)

    @Volatile
    private var pendingServicesReady: CompletableDeferred<Int>? = null

    @Volatile
    private var pendingMtuReady: CompletableDeferred<Int>? = null

    @Volatile
    private var pendingCharWrite: CompletableDeferred<Int>? = null

    @Volatile
    private var pendingCharRead: CompletableDeferred<ByteArray?>? = null

    @Volatile
    private var pendingDescriptorWrite: CompletableDeferred<Int>? = null

    @Volatile
    private var latestRxLengthNotification: Int = 0

    init {
        startCommandWorker()
    }

    fun refreshBluetoothStatus() {
        val hasHardware = context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
            bluetoothAdapter != null
        val enabled = bluetoothAdapter?.isEnabled == true
        _state.update {
            it.copy(
                isBleHardwareAvailable = hasHardware,
                isBluetoothEnabled = enabled,
            )
        }
    }

    fun hasRequiredBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_SCAN) &&
                hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshBluetoothStatus()
        if (!_state.value.isBleHardwareAvailable) {
            _state.update { it.copy(statusMessage = "Bluetooth LE non supportato") }
            return
        }
        if (!_state.value.isBluetoothEnabled) {
            _state.update { it.copy(statusMessage = "Attiva il Bluetooth per eseguire la scansione") }
            return
        }
        if (!hasRequiredBlePermissions()) {
            _state.update { it.copy(statusMessage = "Permessi Bluetooth mancanti") }
            return
        }
        if (_state.value.connectionState == BleConnectionState.CONNECTED ||
            _state.value.connectionState == BleConnectionState.CONNECTING
        ) {
            disconnect()
        }

        val leScanner = bluetoothAdapter?.bluetoothLeScanner
        if (leScanner == null) {
            _state.update { it.copy(statusMessage = "Scanner BLE non disponibile") }
            return
        }

        stopScanInternal()
        scanner = leScanner
        _state.update {
            it.copy(
                connectionState = BleConnectionState.SCANNING,
                discoveredDevices = emptyList(),
                statusMessage = null,
            )
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        leScanner.startScan(null, settings, scanCallback)
        appendLog("SCAN: Avviata scansione BLE")

        scanTimeoutJob = scope.launch {
            delay(20_000L)
            if (_state.value.connectionState == BleConnectionState.SCANNING) {
                stopScan()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        stopScanInternal()
        if (_state.value.connectionState == BleConnectionState.SCANNING) {
            _state.update { it.copy(connectionState = BleConnectionState.DISCONNECTED) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        if (hasScanPermissionSafe()) {
            runCatching { scanner?.stopScan(scanCallback) }
        }
    }

    private fun hasScanPermissionSafe(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun hasConnectPermissionSafe(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true
        }

    fun selectDevice(address: String) {
        _state.update { it.copy(selectedAddress = address) }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        refreshBluetoothStatus()
        if (!hasRequiredBlePermissions() || !hasConnectPermissionSafe()) {
            _state.update { it.copy(statusMessage = "Permessi Bluetooth mancanti") }
            return
        }
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            _state.update { it.copy(statusMessage = "Bluetooth disattivato") }
            return
        }

        val wasScanning = _state.value.connectionState == BleConnectionState.SCANNING
        val hadActiveGatt = activeGatt != null
        stopScanInternal()
        connectJob?.cancel()
        closeGattInternal()

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            _state.update { it.copy(statusMessage = "Indirizzo MAC non valido: $address") }
            return
        }

        _state.update {
            it.copy(
                selectedAddress = address,
                connectionState = BleConnectionState.CONNECTING,
                statusMessage = null,
                relayOn = null,
                temperatureC = null,
                staIp = null,
                staConnected = false,
                staEnabled = null,
                apEnabled = null,
            )
        }
        appendLog("CONN: Connessione a $address...")

        connectJob = scope.launch {
            if (wasScanning || hadActiveGatt) {
                // Give Android's Bluetooth stack a brief breath after stopping scan / closing old GATT.
                delay(200L)
            }
            if (_state.value.connectionState != BleConnectionState.CONNECTING) return@launch

            val gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            if (gatt == null) {
                appendLog("ERR: Impossibile avviare connectGatt")
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.DISCONNECTED,
                        statusMessage = "Connessione BLE non avviata",
                    )
                }
                return@launch
            }
            activeGatt = gatt

            // Watchdog in case weak signal prevents onConnectionStateChange from firing.
            delay(12_000L)
            if (activeGatt === gatt && _state.value.connectionState == BleConnectionState.CONNECTING) {
                appendLog("ERR: Timeout connessione BLE (12 s)")
                closeGattInternal()
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.DISCONNECTED,
                        connectedDeviceName = null,
                        isBusy = false,
                        statusMessage = "Timeout connessione BLE: riprova più vicino",
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        stopScanInternal()
        connectJob?.cancel()
        connectJob = null
        closeGattInternal()
        _state.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                connectedDeviceName = null,
                isBusy = false,
                relayOn = null,
                temperatureC = null,
                staIp = null,
                staConnected = false,
                staEnabled = null,
                apEnabled = null,
                statusMessage = null,
            )
        }
        appendLog("CONN: Disconnesso")
    }

    @SuppressLint("MissingPermission")
    private fun closeGattInternal() {
        gattSetupJob?.cancel()
        gattSetupJob = null
        txControlChar = null
        rxControlChar = null
        rpcDataChar = null

        pendingServicesReady?.complete(GATT_INTERNAL_ABORTED)
        pendingMtuReady?.complete(23)
        pendingCharWrite?.complete(GATT_INTERNAL_ABORTED)
        pendingCharRead?.complete(null)
        pendingDescriptorWrite?.complete(GATT_INTERNAL_ABORTED)

        while (commandChannel.tryReceive().isSuccess) {
            // Drain stale commands from previous session
        }

        val gattToClose = activeGatt
        activeGatt = null
        if (gattToClose != null && hasConnectPermissionSafe()) {
            runCatching {
                gattToClose.disconnect()
                gattToClose.close()
            }
        }
    }

    fun sendCommand(command: ShellyRpcCommand) {
        if (_state.value.connectionState != BleConnectionState.CONNECTED) {
            _state.update { it.copy(statusMessage = "Dispositivo non connesso") }
            return
        }
        commandChannel.trySend(command)
    }

    fun clearLogs() {
        _state.update { it.copy(rpcLog = emptyList()) }
    }

    fun close() {
        stopScanInternal()
        connectJob?.cancel()
        closeGattInternal()
        commandChannel.close()
        scope.cancel()
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val name = if (hasConnectPermissionSafe()) {
                result.scanRecord?.deviceName ?: device.name ?: ""
            } else {
                result.scanRecord?.deviceName ?: ""
            }
            val displayName = name.ifBlank { "Sconosciuto" }
            val entry = DiscoveredBleDevice(
                address = address,
                name = displayName,
                rssi = result.rssi,
            )
            _state.update { current ->
                val updated = current.discoveredDevices.toMutableList()
                val idx = updated.indexOfFirst { it.address == address }
                if (idx >= 0) {
                    val prev = updated[idx]
                    val resolvedName = if (displayName == "Sconosciuto" && prev.name != "Sconosciuto") {
                        prev.name
                    } else {
                        displayName
                    }
                    updated[idx] = entry.copy(name = resolvedName)
                } else {
                    updated.add(entry)
                }
                current.copy(discoveredDevices = updated.sortedByDescending { it.rssi })
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _state.update {
                it.copy(
                    connectionState = BleConnectionState.DISCONNECTED,
                    statusMessage = "Errore scansione BLE (codice $errorCode)",
                )
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt !== activeGatt) {
                if (hasConnectPermissionSafe()) {
                    runCatching { gatt.close() }
                }
                return
            }

            if (status != BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_DISCONNECTED) {
                connectJob?.cancel()
                appendLog("ERR: GATT disconnesso (status=$status)")
                closeGattInternal()
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.DISCONNECTED,
                        connectedDeviceName = null,
                        isBusy = false,
                        relayOn = null,
                        temperatureC = null,
                        staIp = null,
                        staConnected = false,
                        staEnabled = null,
                        apEnabled = null,
                        statusMessage = "Connessione persa (GATT $status)",
                    )
                }
                return
            }

            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectJob?.cancel()
                val deviceName = if (hasConnectPermissionSafe()) {
                    gatt.device?.name ?: gatt.device?.address ?: "Shelly"
                } else {
                    gatt.device?.address ?: "Shelly"
                }
                appendLog("CONN: Connesso a $deviceName, richiesta MTU 500...")

                gattSetupJob?.cancel()
                gattSetupJob = scope.launch {
                    if (hasConnectPermissionSafe()) {
                        runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
                    }
                    // Allow link-layer connection parameter negotiation to settle before GATT requests.
                    delay(200L)
                    if (gatt !== activeGatt) return@launch

                    val mtuDeferred = CompletableDeferred<Int>().also { pendingMtuReady = it }
                    val mtuRequested = if (hasConnectPermissionSafe()) {
                        gatt.requestMtu(500)
                    } else {
                        false
                    }
                    negotiatedMtu = if (mtuRequested) {
                        withTimeoutOrNull(3000L) { mtuDeferred.await() } ?: 23
                    } else {
                        23
                    }
                    appendLog("GATT: MTU negoziato = $negotiatedMtu")

                    // Short pause after MTU exchange avoids GATT busy races on Shelly Gen3 / Android.
                    delay(150L)
                    if (gatt !== activeGatt) return@launch

                    val discovered = discoverShellyServicesWithRetry(gatt)
                    if (gatt !== activeGatt) return@launch

                    if (!discovered) {
                        appendLog("ERR: Servizio Shelly RPC non trovato")
                        _state.update {
                            it.copy(
                                connectionState = BleConnectionState.DISCONNECTED,
                                connectedDeviceName = null,
                                statusMessage = "Servizio Shelly BLE RPC non trovato su questo dispositivo",
                            )
                        }
                        closeGattInternal()
                        return@launch
                    }

                    enableRxControlNotificationsIfSupported(gatt)
                    delay(150L)
                    if (gatt !== activeGatt) return@launch

                    _state.update {
                        it.copy(
                            connectionState = BleConnectionState.CONNECTED,
                            connectedDeviceName = deviceName,
                            statusMessage = null,
                        )
                    }
                    appendLog("READY: Servizio Shelly RPC pronto")

                    commandChannel.trySend(ShellyRpcCommand.SwitchGetStatus)
                    commandChannel.trySend(ShellyRpcCommand.WifiGetStatus)
                    commandChannel.trySend(ShellyRpcCommand.WifiGetConfig)
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connectJob?.cancel()
                closeGattInternal()
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.DISCONNECTED,
                        connectedDeviceName = null,
                        isBusy = false,
                        relayOn = null,
                        temperatureC = null,
                        staIp = null,
                        staConnected = false,
                        staEnabled = null,
                        apEnabled = null,
                    )
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (gatt !== activeGatt) return
            pendingMtuReady?.complete(if (status == BluetoothGatt.GATT_SUCCESS) mtu else 23)
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt !== activeGatt) return
            pendingServicesReady?.complete(status)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (gatt !== activeGatt) return
            pendingCharWrite?.complete(status)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (gatt !== activeGatt) return
            @Suppress("DEPRECATION")
            val value = if (status == BluetoothGatt.GATT_SUCCESS) characteristic.value else null
            pendingCharRead?.complete(value)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (gatt !== activeGatt) return
            pendingCharRead?.complete(if (status == BluetoothGatt.GATT_SUCCESS) value else null)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (gatt !== activeGatt) return
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            handleCharacteristicNotification(characteristic, value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (gatt !== activeGatt) return
            handleCharacteristicNotification(characteristic, value)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (gatt !== activeGatt) return
            pendingDescriptorWrite?.complete(status)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun discoverShellyServicesWithRetry(gatt: BluetoothGatt): Boolean {
        repeat(2) { attempt ->
            if (gatt !== activeGatt || !hasConnectPermissionSafe()) return false
            if (attempt > 0) {
                appendLog("GATT: Nuovo tentativo discovery servizi...")
                refreshDeviceCache(gatt)
                delay(350L)
                if (gatt !== activeGatt) return false
            }

            val servicesDeferred = CompletableDeferred<Int>().also { pendingServicesReady = it }
            val started = gatt.discoverServices()
            if (!started) {
                delay(250L)
                return@repeat
            }

            val status = withTimeoutOrNull(8000L) { servicesDeferred.await() }
            if (gatt !== activeGatt) return false

            if (status == BluetoothGatt.GATT_SUCCESS && bindShellyCharacteristics(gatt)) {
                return true
            }

            if (status == null) {
                appendLog("WARN: Timeout discovery servizi (tentativo ${attempt + 1}/2)")
            } else if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("WARN: Discovery servizi status=$status (tentativo ${attempt + 1}/2)")
            } else {
                appendLog("WARN: Servizio Shelly UUID non presente in cache (tentativo ${attempt + 1}/2)")
            }
        }
        return false
    }

    private fun bindShellyCharacteristics(gatt: BluetoothGatt): Boolean {
        val rpcService = gatt.getService(ShellyBleUuids.SERVICE_UUID) ?: return false
        val tx = rpcService.getCharacteristic(ShellyBleUuids.TX_CONTROL_UUID)
        val rx = rpcService.getCharacteristic(ShellyBleUuids.RX_CONTROL_UUID)
        val data = rpcService.getCharacteristic(ShellyBleUuids.RPC_DATA_UUID)
        if (tx == null || data == null) return false
        txControlChar = tx
        rxControlChar = rx
        rpcDataChar = data
        return true
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun refreshDeviceCache(gatt: BluetoothGatt) {
        runCatching {
            val refreshMethod = gatt.javaClass.getMethod("refresh")
            refreshMethod.invoke(gatt)
        }
    }

    private fun handleCharacteristicNotification(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
    ) {
        if (characteristic.uuid == ShellyBleUuids.RX_CONTROL_UUID && value.size >= 4) {
            latestRxLengthNotification = ShellyProtocolCodec.decodeLengthBigEndian(value)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun enableRxControlNotificationsIfSupported(gatt: BluetoothGatt) {
        val rxChar = rxControlChar ?: return
        val props = rxChar.properties
        val supportsNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
        val supportsIndicate = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
        if (!supportsNotify && !supportsIndicate) return

        val cccd = rxChar.getDescriptor(ShellyBleUuids.CCCD_UUID) ?: return
        if (!hasConnectPermissionSafe()) return

        gatt.setCharacteristicNotification(rxChar, true)
        val descriptorValue = if (supportsNotify) {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }

        val deferred = CompletableDeferred<Int>().also { pendingDescriptorWrite = it }
        val started = writeDescriptorCompat(gatt, cccd, descriptorValue)
        if (started) {
            withTimeoutOrNull(2500L) { deferred.await() }
        }
    }

    private fun startCommandWorker() {
        scope.launch {
            for (cmd in commandChannel) {
                executeRpcCommand(cmd)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeRpcCommand(command: ShellyRpcCommand) {
        val gatt = activeGatt ?: return
        val txCtrl = txControlChar ?: return
        val rpcData = rpcDataChar ?: return
        if (!hasConnectPermissionSafe()) return

        _state.update { it.copy(isBusy = true) }
        try {
            val payload = command.payloadBytes
            val lenBytes = ShellyProtocolCodec.encodeLengthBigEndian(payload.size)
            val hexLen = ShellyProtocolCodec.formatLengthBytes(lenBytes)

            appendLog("TX [${command.label}] (${payload.size} B | $hexLen): ${command.payloadJson}")

            latestRxLengthNotification = 0

            val writeLenStatus = writeCharacteristicWithRetry(gatt, txCtrl, lenBytes)
            if (writeLenStatus != BluetoothGatt.GATT_SUCCESS) {
                appendLog("ERR: Scrittura lunghezza su TX_CONTROL fallita (code=$writeLenStatus)")
                _state.update { it.copy(statusMessage = "Errore invio lunghezza su TX_CONTROL ($writeLenStatus)") }
                return
            }

            val writeDataStatus = writeCharacteristicWithRetry(gatt, rpcData, payload)
            if (writeDataStatus != BluetoothGatt.GATT_SUCCESS) {
                appendLog("ERR: Scrittura payload su RPC_DATA fallita (code=$writeDataStatus)")
                _state.update { it.copy(statusMessage = "Errore invio comando su RPC_DATA ($writeDataStatus)") }
                return
            }

            var expectedResponseLen = latestRxLengthNotification
            val rxCtrl = rxControlChar
            if (expectedResponseLen <= 0 && rxCtrl != null) {
                repeat(4) { attempt ->
                    if (latestRxLengthNotification > 0) {
                        expectedResponseLen = latestRxLengthNotification
                        return@repeat
                    }
                    delay(if (attempt == 0) 60L else 90L)
                    val lenBuf = readCharacteristicCompat(gatt, rxCtrl)
                    if (lenBuf != null && lenBuf.size >= 4) {
                        val parsedLen = ShellyProtocolCodec.decodeLengthBigEndian(lenBuf)
                        if (parsedLen > 0) {
                            expectedResponseLen = parsedLen
                            return@repeat
                        }
                    }
                }
            }

            val responseBytes = mutableListOf<Byte>()
            if (expectedResponseLen > 0) {
                var guard = 0
                while (responseBytes.size < expectedResponseLen && guard < 16) {
                    guard++
                    val chunk = readCharacteristicCompat(gatt, rpcData) ?: break
                    if (chunk.isEmpty()) break
                    chunk.forEach { responseBytes.add(it) }
                    if (chunk.size < (negotiatedMtu - 3).coerceAtLeast(20) &&
                        responseBytes.size >= expectedResponseLen
                    ) {
                        break
                    }
                }
            } else {
                delay(80L)
                val singleRead = readCharacteristicCompat(gatt, rpcData)
                singleRead?.forEach { responseBytes.add(it) }
            }

            val rawResponse = responseBytes.toByteArray().toString(Charsets.UTF_8).trim()
            if (rawResponse.isEmpty()) {
                appendLog("WARN: Risposta vuota da RPC_DATA")
                return
            }

            appendLog("RX (${responseBytes.size} B): $rawResponse")
            val parsed = ShellyProtocolCodec.parseRpcResponse(rawResponse)
            _state.update { current ->
                current.copy(
                    relayOn = parsed?.relayOn ?: current.relayOn,
                    temperatureC = parsed?.temperatureC ?: current.temperatureC,
                    staIp = if (parsed?.staIpChecked == true) parsed.staIp else current.staIp,
                    staConnected = if (parsed?.staIpChecked == true) (parsed.staIp != null) else current.staConnected,
                    staEnabled = parsed?.staEnabled ?: current.staEnabled,
                    apEnabled = parsed?.apEnabled ?: current.apEnabled,
                    statusMessage = null,
                )
            }

            when (command) {
                ShellyRpcCommand.SwitchToggle -> commandChannel.trySend(ShellyRpcCommand.SwitchGetStatus)
                ShellyRpcCommand.WifiSetApOn,
                ShellyRpcCommand.WifiSetApOff,
                -> commandChannel.trySend(ShellyRpcCommand.WifiGetConfig)

                ShellyRpcCommand.WifiSetStaOn,
                ShellyRpcCommand.WifiSetStaOff,
                -> {
                    commandChannel.trySend(ShellyRpcCommand.WifiGetConfig)
                    delay(250L)
                    commandChannel.trySend(ShellyRpcCommand.WifiGetStatus)
                }

                else -> Unit
            }

            // Brief pause between back-to-back RPC commands reduces GATT busy collisions.
            delay(40L)
        } finally {
            _state.update { it.copy(isBusy = false) }
        }
    }

    private suspend fun writeCharacteristicWithRetry(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray,
    ): Int {
        var lastCode = GATT_INTERNAL_ABORTED
        val backoffMs = longArrayOf(120L, 220L, 350L)
        for (attempt in 0..backoffMs.size) {
            if (gatt !== activeGatt) return GATT_INTERNAL_ABORTED
            lastCode = writeCharacteristicCompat(gatt, characteristic, data)
            if (lastCode == BluetoothGatt.GATT_SUCCESS) return BluetoothGatt.GATT_SUCCESS
            if (attempt < backoffMs.size) {
                delay(backoffMs[attempt])
            }
        }
        return lastCode
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeCharacteristicCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray,
    ): Int {
        if (!hasConnectPermissionSafe() || gatt !== activeGatt) return GATT_INTERNAL_ABORTED
        val writeType = if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val deferred = CompletableDeferred<Int>().also { pendingCharWrite = it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val initiateCode = gatt.writeCharacteristic(characteristic, data, writeType)
            if (initiateCode != BluetoothStatusCodes.SUCCESS) {
                return initiateCode
            }
        } else {
            @Suppress("DEPRECATION")
            characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            characteristic.value = data
            @Suppress("DEPRECATION")
            if (!gatt.writeCharacteristic(characteristic)) {
                return GATT_INITIATE_FAILED
            }
        }
        return withTimeoutOrNull(3500L) { deferred.await() } ?: GATT_TIMEOUT
    }

    @SuppressLint("MissingPermission")
    private suspend fun readCharacteristicCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
    ): ByteArray? {
        if (!hasConnectPermissionSafe() || gatt !== activeGatt) return null
        val deferred = CompletableDeferred<ByteArray?>().also { pendingCharRead = it }
        val initiated = gatt.readCharacteristic(characteristic)
        if (!initiated) return null
        return withTimeoutOrNull(3500L) { deferred.await() }
    }

    @SuppressLint("MissingPermission")
    private fun writeDescriptorCompat(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        value: ByteArray,
    ): Boolean {
        if (!hasConnectPermissionSafe()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    private fun appendLog(entry: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val formatted = "[$timestamp] $entry"
        _state.update { current ->
            val updated = (current.rpcLog + formatted).takeLast(200)
            current.copy(rpcLog = updated)
        }
    }

    private companion object {
        const val GATT_INITIATE_FAILED = -1
        const val GATT_TIMEOUT = -2
        const val GATT_INTERNAL_ABORTED = -3
    }
}
