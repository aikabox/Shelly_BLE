package com.shellyble.app.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shellyble.app.BuildConfig
import com.shellyble.app.R
import com.shellyble.app.ble.BleConnectionState
import com.shellyble.app.ble.DiscoveredBleDevice
import com.shellyble.app.ui.theme.OnStateOffYellow
import com.shellyble.app.ui.theme.OnStateOnGreen
import com.shellyble.app.ui.theme.StateOffYellow
import com.shellyble.app.ui.theme.StateOnGreen
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ShellyHomeScreen(
    uiState: ShellyUiState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onToggleFilterShelly: (Boolean) -> Unit,
    onSelectAndConnect: (String) -> Unit,
    onConnectSelected: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleBleTile: () -> Unit,
    onToggleStaTile: () -> Unit,
    onToggleRelay: () -> Unit,
    onToggleApTile: () -> Unit,
    onRefreshRelayStatus: () -> Unit,
    onSetApEnabled: (Boolean) -> Unit,
    onSetStaEnabled: (Boolean) -> Unit,
    onRefreshWifiStatus: () -> Unit,
    onRefreshWifiConfig: () -> Unit,
    onRefreshAll: () -> Unit,
    onToggleConsole: () -> Unit,
    onClearLogs: () -> Unit,
    onSaveUpdateRepo: (String) -> Boolean,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface,
        ),
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
            ) {
                val isWide = maxWidth >= 640.dp

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 44.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        HeaderSection(
                            uiState = uiState,
                            onRefreshAll = onRefreshAll,
                        )
                    }

                    if (!uiState.hasBlePermissions || !uiState.ble.isBluetoothEnabled || !uiState.ble.isBleHardwareAvailable) {
                        item {
                            PermissionOrBluetoothBanner(
                                isBleAvailable = uiState.ble.isBleHardwareAvailable,
                                hasPermissions = uiState.hasBlePermissions,
                                isBluetoothEnabled = uiState.ble.isBluetoothEnabled,
                                onRequestPermissions = onRequestPermissions,
                                onEnableBluetooth = onEnableBluetooth,
                            )
                        }
                    }

                    uiState.ble.statusMessage?.let { msg ->
                        item { StatusMessageBanner(message = msg) }
                    }

                    item {
                        ConnectionControlBar(
                            uiState = uiState,
                            onStartScan = onStartScan,
                            onStopScan = onStopScan,
                            onConnectSelected = onConnectSelected,
                            onDisconnect = onDisconnect,
                        )
                    }

                    if (!uiState.isConnected) {
                        item {
                            ScannerSection(
                                uiState = uiState,
                                onToggleFilterShelly = onToggleFilterShelly,
                                onSelectAndConnect = onSelectAndConnect,
                            )
                        }
                    }

                    item {
                        QuickStatusTilesRow(
                            uiState = uiState,
                            onToggleBleTile = onToggleBleTile,
                            onToggleStaTile = onToggleStaTile,
                            onToggleRelayTile = onToggleRelay,
                            onToggleApTile = onToggleApTile,
                        )
                    }

                    if (isWide) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    RelayControlCard(
                                        uiState = uiState,
                                        onToggleRelay = onToggleRelay,
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    WifiControlCard(
                                        uiState = uiState,
                                        onSetApEnabled = onSetApEnabled,
                                        onSetStaEnabled = onSetStaEnabled,
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            RelayControlCard(
                                uiState = uiState,
                                onToggleRelay = onToggleRelay,
                            )
                        }
                        item {
                            WifiControlCard(
                                uiState = uiState,
                                onSetApEnabled = onSetApEnabled,
                                onSetStaEnabled = onSetStaEnabled,
                            )
                        }
                    }

                    item {
                        ManualRefreshCard(
                            uiState = uiState,
                            onRefreshRelayStatus = onRefreshRelayStatus,
                            onRefreshWifiStatus = onRefreshWifiStatus,
                            onRefreshWifiConfig = onRefreshWifiConfig,
                        )
                    }

                    item {
                        RpcDiagnosticsCard(
                            uiState = uiState,
                            onToggleExpand = onToggleConsole,
                            onClearLogs = onClearLogs,
                        )
                    }

                    item {
                        AppUpdateCard(
                            updateState = uiState.update,
                            onSaveRepositoryUrl = onSaveUpdateRepo,
                            onCheckUpdates = onCheckUpdates,
                            onInstallUpdate = onInstallUpdate,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderSection(
    uiState: ShellyUiState,
    onRefreshAll: () -> Unit,
) {
    val bleState = uiState.ble.connectionState
    val statusText = when (bleState) {
        BleConnectionState.DISCONNECTED -> stringResource(R.string.status_disconnected)
        BleConnectionState.SCANNING -> stringResource(R.string.status_scanning)
        BleConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
        BleConnectionState.CONNECTED -> stringResource(R.string.status_connected)
    }

    val badgeColor by animateColorAsState(
        targetValue = when (bleState) {
            BleConnectionState.CONNECTED -> MaterialTheme.colorScheme.secondaryContainer
            BleConnectionState.SCANNING,
            BleConnectionState.CONNECTING,
            -> MaterialTheme.colorScheme.primaryContainer
            BleConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = spring(),
        label = "badge_bg",
    )

    val badgeContentColor by animateColorAsState(
        targetValue = when (bleState) {
            BleConnectionState.CONNECTED -> MaterialTheme.colorScheme.onSecondaryContainer
            BleConnectionState.SCANNING,
            BleConnectionState.CONNECTING,
            -> MaterialTheme.colorScheme.onPrimaryContainer
            BleConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(),
        label = "badge_fg",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = uiState.ble.connectedDeviceName
                    ?: stringResource(R.string.subtitle_ble_control, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = if (uiState.isConnected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (uiState.isConnected) {
                IconButton(
                    onClick = onRefreshAll,
                    enabled = !uiState.ble.isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_all_button"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Surface(
                color = badgeColor,
                contentColor = badgeContentColor,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            when (bleState) {
                                BleConnectionState.CONNECTED -> R.drawable.ic_bluetooth_connected
                                BleConnectionState.SCANNING -> R.drawable.ic_bluetooth_searching
                                BleConnectionState.CONNECTING -> R.drawable.ic_bluetooth
                                BleConnectionState.DISCONNECTED -> R.drawable.ic_bluetooth_disabled
                            },
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionOrBluetoothBanner(
    isBleAvailable: Boolean,
    hasPermissions: Boolean,
    isBluetoothEnabled: Boolean,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                !isBleAvailable -> {
                    Text(
                        text = stringResource(R.string.status_ble_unavailable),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                !hasPermissions -> {
                    Text(
                        text = stringResource(R.string.perm_banner_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.perm_banner_desc),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = onRequestPermissions,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grant_ble_permissions_button"),
                    ) {
                        Text(text = stringResource(R.string.btn_grant_permissions))
                    }
                }

                !isBluetoothEnabled -> {
                    Text(
                        text = stringResource(R.string.status_bt_disabled),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(
                        onClick = onEnableBluetooth,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("enable_bluetooth_button"),
                    ) {
                        Text(text = stringResource(R.string.btn_enable_bt))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusMessageBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ConnectionControlBar(
    uiState: ShellyUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectSelected: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val bleState = uiState.ble.connectionState
    val isScanning = bleState == BleConnectionState.SCANNING
    val isConnected = bleState == BleConnectionState.CONNECTED
    val isConnecting = bleState == BleConnectionState.CONNECTING

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = if (isScanning) onStopScan else onStartScan,
                    enabled = uiState.hasBlePermissions && uiState.ble.isBluetoothEnabled && !isConnecting,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(if (isScanning) "stop_scan_button" else "scan_ble_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isScanning) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
                ) {
                    Text(
                        text = stringResource(if (isScanning) R.string.btn_stop else R.string.btn_scan),
                        maxLines = 1,
                    )
                }

                if (isConnected || isConnecting) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("disconnect_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text(text = stringResource(R.string.btn_disconnect), maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onConnectSelected,
                        enabled = uiState.ble.selectedAddress != null && uiState.hasBlePermissions,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("connect_selected_button"),
                    ) {
                        Text(text = stringResource(R.string.btn_connect), maxLines = 1)
                    }
                }
            }

            if (isScanning || isConnecting || uiState.ble.isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ScannerSection(
    uiState: ShellyUiState,
    onToggleFilterShelly: (Boolean) -> Unit,
    onSelectAndConnect: (String) -> Unit,
) {
    val devices = uiState.visibleDevices

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sensors),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.scanner_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = uiState.showOnlyShelly,
                        onClick = { onToggleFilterShelly(true) },
                        label = { Text(stringResource(R.string.scanner_filter_shelly)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("filter_shelly_chip"),
                    )
                    FilterChip(
                        selected = !uiState.showOnlyShelly,
                        onClick = { onToggleFilterShelly(false) },
                        label = { Text(stringResource(R.string.scanner_filter_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("filter_all_ble_chip"),
                    )
                }
            }

            if (devices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.showOnlyShelly) {
                                R.string.scanner_empty_shelly
                            } else {
                                R.string.scanner_empty_all
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    devices.take(12).forEach { device ->
                        DeviceListItem(
                            device = device,
                            isSelected = device.address == uiState.ble.selectedAddress,
                            onClick = { onSelectAndConnect(device.address) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceListItem(
    device: DiscoveredBleDevice,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val isShelly = device.name.contains("Shelly", ignoreCase = true)
    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .testTag("device_item_${device.address}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name.ifBlank { stringResource(R.string.label_device_unnamed) },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isShelly) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "${device.rssi} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickStatusTilesRow(
    uiState: ShellyUiState,
    onToggleBleTile: () -> Unit,
    onToggleStaTile: () -> Unit,
    onToggleRelayTile: () -> Unit,
    onToggleApTile: () -> Unit,
) {
    val isBlinkingBle = uiState.ble.connectionState == BleConnectionState.SCANNING ||
        uiState.ble.connectionState == BleConnectionState.CONNECTING
    var blinkOn by remember { mutableStateOf(true) }

    LaunchedEffect(isBlinkingBle) {
        if (!isBlinkingBle) {
            blinkOn = false
        } else {
            while (true) {
                blinkOn = true
                delay(450L)
                blinkOn = false
                delay(450L)
            }
        }
    }

    val bleIconRes = when (uiState.ble.connectionState) {
        BleConnectionState.CONNECTED -> R.drawable.bt_on
        BleConnectionState.SCANNING,
        BleConnectionState.CONNECTING,
        -> if (blinkOn) R.drawable.bt_act else R.drawable.bt_off
        BleConnectionState.DISCONNECTED -> R.drawable.bt_off
    }
    val bleTileLit = when (uiState.ble.connectionState) {
        BleConnectionState.CONNECTED -> true
        BleConnectionState.SCANNING,
        BleConnectionState.CONNECTING,
        -> blinkOn
        BleConnectionState.DISCONNECTED -> false
    }

    val staIconRes = if (uiState.ble.staConnected) R.drawable.sta_on else R.drawable.sta_off
    val lampIconRes = if (uiState.ble.relayOn == true) R.drawable.lamp_on else R.drawable.lamp_off
    val apIconRes = if (uiState.ble.apEnabled == true) R.drawable.ap_on else R.drawable.ap_off

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatusIconTile(
            label = stringResource(R.string.tile_ble),
            iconRes = bleIconRes,
            contentDescription = stringResource(R.string.cd_ble_icon),
            isActive = bleTileLit,
            activeAccent = MaterialTheme.colorScheme.primary,
            enabled = uiState.hasBlePermissions && uiState.ble.isBluetoothEnabled,
            onClick = onToggleBleTile,
            testTag = "tile_ble_button",
            modifier = Modifier.weight(1f),
        )
        StatusIconTile(
            label = stringResource(R.string.tile_sta),
            iconRes = staIconRes,
            contentDescription = stringResource(R.string.cd_sta_icon),
            isActive = uiState.ble.staConnected,
            activeAccent = MaterialTheme.colorScheme.secondary,
            enabled = uiState.isConnected && !uiState.ble.isBusy,
            onClick = onToggleStaTile,
            testTag = "tile_sta_button",
            modifier = Modifier.weight(1f),
        )
        StatusIconTile(
            label = stringResource(R.string.tile_relay),
            iconRes = lampIconRes,
            contentDescription = stringResource(R.string.cd_relay_icon),
            isActive = uiState.ble.relayOn == true,
            activeAccent = MaterialTheme.colorScheme.tertiary,
            enabled = uiState.isConnected && !uiState.ble.isBusy,
            onClick = onToggleRelayTile,
            testTag = "tile_relay_button",
            modifier = Modifier.weight(1f),
        )
        StatusIconTile(
            label = stringResource(R.string.tile_ap),
            iconRes = apIconRes,
            contentDescription = stringResource(R.string.cd_ap_icon),
            isActive = uiState.ble.apEnabled == true,
            activeAccent = MaterialTheme.colorScheme.primary,
            enabled = uiState.isConnected && !uiState.ble.isBusy,
            onClick = onToggleApTile,
            testTag = "tile_ap_button",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatusIconTile(
    label: String,
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    activeAccent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (isActive) activeAccent else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "tile_border",
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(38.dp),
                alpha = if (enabled || isActive) 1f else 0.45f,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RelayControlCard(
    uiState: ShellyUiState,
    onToggleRelay: () -> Unit,
) {
    val relayOn = uiState.ble.relayOn
    val tempText = uiState.ble.temperatureC?.let {
        String.format(Locale.getDefault(), stringResource(R.string.temp_format), it)
    } ?: stringResource(R.string.temp_placeholder)

    val relayBadgeBg = when (relayOn) {
        true -> MaterialTheme.colorScheme.tertiaryContainer
        false, null -> MaterialTheme.colorScheme.surfaceVariant
    }
    val relayBadgeFg = when (relayOn) {
        true -> MaterialTheme.colorScheme.onTertiaryContainer
        false, null -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_power),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.section_relay),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                Surface(
                    color = relayBadgeBg,
                    contentColor = relayBadgeFg,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = when (relayOn) {
                            true -> stringResource(R.string.relay_on)
                            false -> stringResource(R.string.relay_off)
                            null -> stringResource(R.string.relay_unknown)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_thermostat),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.label_temperature),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = tempText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Button(
                onClick = onToggleRelay,
                enabled = uiState.isConnected && !uiState.ble.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_relay_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (relayOn == true) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
            ) {
                Text(text = stringResource(R.string.btn_toggle_relay))
            }
        }
    }
}

@Composable
private fun WifiControlCard(
    uiState: ShellyUiState,
    onSetApEnabled: (Boolean) -> Unit,
    onSetStaEnabled: (Boolean) -> Unit,
) {
    val ipDisplay = uiState.ble.staIp ?: stringResource(R.string.status_disconnected)
    val apDisplay = when (uiState.ble.apEnabled) {
        true -> stringResource(R.string.ap_enabled)
        false -> stringResource(R.string.ap_disabled)
        null -> stringResource(R.string.ap_unknown)
    }

    val isApActive: Boolean? = if (uiState.isConnected) uiState.ble.apEnabled else null
    val isStaActive: Boolean? = if (uiState.isConnected) {
        when {
            uiState.ble.staConnected -> true
            uiState.ble.staEnabled != null -> uiState.ble.staEnabled
            else -> null
        }
    } else {
        null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_router),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.section_wifi),
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_wifi),
                                contentDescription = null,
                                tint = if (uiState.ble.staConnected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.label_sta_ip),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = ipDisplay,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.ble.staConnected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_wifi_tethering),
                                contentDescription = null,
                                tint = if (uiState.ble.apEnabled == true) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.label_ap_state),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = apDisplay,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.ble.apEnabled == true) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            StateToggleButtonPair(
                onLabel = stringResource(R.string.btn_ap_on),
                offLabel = stringResource(R.string.btn_ap_off),
                isOnState = isApActive,
                enabled = uiState.isConnected && !uiState.ble.isBusy,
                onClickOn = { onSetApEnabled(true) },
                onClickOff = { onSetApEnabled(false) },
                onTestTag = "ap_on_button",
                offTestTag = "ap_off_button",
            )

            StateToggleButtonPair(
                onLabel = stringResource(R.string.btn_sta_on),
                offLabel = stringResource(R.string.btn_sta_off),
                isOnState = isStaActive,
                enabled = uiState.isConnected && !uiState.ble.isBusy,
                onClickOn = { onSetStaEnabled(true) },
                onClickOff = { onSetStaEnabled(false) },
                onTestTag = "sta_on_button",
                offTestTag = "sta_off_button",
            )
        }
    }
}

@Composable
private fun StateToggleButtonPair(
    onLabel: String,
    offLabel: String,
    isOnState: Boolean?,
    enabled: Boolean,
    onClickOn: () -> Unit,
    onClickOff: () -> Unit,
    onTestTag: String,
    offTestTag: String,
) {
    val onLit = isOnState == true
    val offLit = isOnState == false

    val onContainer by animateColorAsState(
        targetValue = if (onLit) StateOnGreen else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        animationSpec = spring(),
        label = "on_bg",
    )
    val onContent by animateColorAsState(
        targetValue = if (onLit) OnStateOnGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(),
        label = "on_fg",
    )
    val onBorder by animateColorAsState(
        targetValue = if (onLit) StateOnGreen else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "on_border",
    )

    val offContainer by animateColorAsState(
        targetValue = if (offLit) StateOffYellow else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        animationSpec = spring(),
        label = "off_bg",
    )
    val offContent by animateColorAsState(
        targetValue = if (offLit) OnStateOffYellow else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(),
        label = "off_fg",
    )
    val offBorder by animateColorAsState(
        targetValue = if (offLit) StateOffYellow else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "off_border",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onClickOn,
            enabled = enabled,
            border = BorderStroke(1.dp, if (enabled || onLit) onBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = onContainer,
                contentColor = onContent,
                disabledContainerColor = onContainer.copy(alpha = 0.45f),
                disabledContentColor = onContent.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag(onTestTag),
        ) {
            Text(text = onLabel, maxLines = 1, fontWeight = if (onLit) FontWeight.Bold else FontWeight.Medium)
        }

        OutlinedButton(
            onClick = onClickOff,
            enabled = enabled,
            border = BorderStroke(1.dp, if (enabled || offLit) offBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = offContainer,
                contentColor = offContent,
                disabledContainerColor = offContainer.copy(alpha = 0.45f),
                disabledContentColor = offContent.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag(offTestTag),
        ) {
            Text(text = offLabel, maxLines = 1, fontWeight = if (offLit) FontWeight.Bold else FontWeight.Medium)
        }
    }
}

@Composable
private fun ManualRefreshCard(
    uiState: ShellyUiState,
    onRefreshRelayStatus: () -> Unit,
    onRefreshWifiStatus: () -> Unit,
    onRefreshWifiConfig: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sync),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.section_manual_refresh),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.subtitle_manual_refresh),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRefreshRelayStatus,
                    enabled = uiState.isConnected && !uiState.ble.isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("relay_status_button"),
                ) {
                    Text(
                        text = stringResource(R.string.btn_relay_status),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onRefreshWifiStatus,
                    enabled = uiState.isConnected && !uiState.ble.isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("wifi_status_button"),
                ) {
                    Text(
                        text = stringResource(R.string.btn_wifi_status),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onRefreshWifiConfig,
                    enabled = uiState.isConnected && !uiState.ble.isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("wifi_config_button"),
                ) {
                    Text(
                        text = stringResource(R.string.btn_wifi_config),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RpcDiagnosticsCard(
    uiState: ShellyUiState,
    onToggleExpand: () -> Unit,
    onClearLogs: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("diagnostics_toggle_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_terminal),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.section_diagnostics),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.ble.isBusy) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                            ),
                    )
                    Text(
                        text = stringResource(
                            if (uiState.ble.isBusy) R.string.label_busy else R.string.label_idle,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        painter = painterResource(
                            if (uiState.isConsoleExpanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more,
                        ),
                        contentDescription = stringResource(R.string.cd_expand_console),
                    )
                }
            }

            AnimatedVisibility(visible = uiState.isConsoleExpanded) {
                val context = LocalContext.current
                val logText = uiState.ble.rpcLog.joinToString(separator = "\n")
                val scrollState = rememberScrollState()
                val exportSubject = stringResource(R.string.export_log_subject)
                val exportChooser = stringResource(R.string.export_log_chooser)

                LaunchedEffect(uiState.ble.rpcLog.size, uiState.isConsoleExpanded) {
                    if (uiState.isConsoleExpanded && uiState.ble.rpcLog.isNotEmpty()) {
                        scrollState.animateScrollTo(scrollState.maxValue)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 260.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(12.dp),
                        ) {
                            if (uiState.ble.rpcLog.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.log_empty),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                SelectionContainer {
                                    Text(
                                        text = logText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("rpc_log_text"),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, exportSubject)
                                    putExtra(Intent.EXTRA_TEXT, logText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, exportChooser))
                                }
                            },
                            enabled = uiState.ble.rpcLog.isNotEmpty(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("export_logs_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.btn_export_log))
                        }

                        TextButton(
                            onClick = onClearLogs,
                            enabled = uiState.ble.rpcLog.isNotEmpty(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_logs_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.label_clear_log))
                        }
                    }
                }
            }
        }
    }
}
