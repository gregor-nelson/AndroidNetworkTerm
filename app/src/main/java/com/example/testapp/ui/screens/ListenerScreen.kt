package com.example.testapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.testapp.data.models.Protocol
import com.example.testapp.utils.NetworkUtils
import com.example.testapp.viewmodels.ListenerViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListenerScreen(viewModel: ListenerViewModel) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val serialStats by viewModel.serialStats.collectAsState()

    val deviceIp = remember { NetworkUtils.getIPAddress(context) }
    val networkType = remember { NetworkUtils.getNetworkType(context) }

    var portInput by remember { mutableStateOf(config.port.toString()) }
    var bindAddressInput by remember { mutableStateOf(config.bindAddress) }

    // Collect errors and show snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.errors.collect { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    // Collect TCP connection events
    LaunchedEffect(Unit) {
        viewModel.connectionEvents.collect { event ->
            snackbarHostState.showSnackbar(event)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Unified Status Card (Device + Listener Stats)
            val activeStats = if (config.protocol == Protocol.SERIAL) serialStats else stats
            val packetRate = if (config.protocol == Protocol.SERIAL) serialStats.packetsPerSecond else stats.packetsPerSecond

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        config.isActive && packetRate > 0 ->
                            MaterialTheme.colorScheme.primaryContainer
                        config.isActive ->
                            MaterialTheme.colorScheme.secondaryContainer
                        else ->
                            MaterialTheme.colorScheme.surfaceVariant
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header with status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Status", style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Listening status
                            if (config.isActive) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Listening",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "Listening",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Idle",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "Idle",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // Listener metrics - Row 1: Packets received
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Inbox,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${if (config.protocol == Protocol.SERIAL) serialStats.packetCount else stats.packetCount} Packets Received",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Listener metrics - Row 2: Protocol, Rate, Interval
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusMetric(
                            when (config.protocol) {
                                Protocol.UDP -> Icons.Default.Public
                                Protocol.TCP -> Icons.Default.Wifi
                                Protocol.SERIAL -> Icons.Default.Usb
                            },
                            when (config.protocol) {
                                Protocol.UDP -> "UDP"
                                Protocol.TCP -> "TCP"
                                Protocol.SERIAL -> "Serial"
                            },
                            if (config.protocol == Protocol.SERIAL) {
                                serialStats.connectionInfo ?: ""
                            } else {
                                ":${config.port}"
                            }
                        )
                        StatusMetric(
                            Icons.Default.TrendingUp,
                            "%.1f".format(if (config.protocol == Protocol.SERIAL) serialStats.packetsPerSecond else stats.packetsPerSecond),
                            "pkt/s"
                        )
                        val lastInterval = if (config.protocol == Protocol.SERIAL) serialStats.lastPacketInterval else stats.lastPacketInterval
                        lastInterval?.let { interval ->
                            StatusMetric(
                                Icons.Default.Schedule,
                                "%.0f ms".format(interval),
                                ""
                            )
                        }
                    }

                    HorizontalDivider()

                    // Device header
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Smartphone,
                            contentDescription = "Device",
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Device", style = MaterialTheme.typography.titleSmall)
                    }

                    // Device IP
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Place,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            deviceIp,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Device metrics row
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (config.protocol != Protocol.SERIAL) {
                            MetricIcon(Icons.Default.Wifi, networkType)
                        }
                        MetricIcon(
                            Icons.Default.Storage,
                            if (config.protocol == Protocol.SERIAL) serialStats.formattedBytesReceived else stats.formattedBytesReceived
                        )
                        if (config.protocol == Protocol.SERIAL) {
                            serialStats.deviceName?.let { device ->
                                MetricIcon(Icons.Default.Usb, device)
                            }
                        } else {
                            stats.currentSource?.let { source ->
                                MetricIcon(Icons.Default.Send, source)
                            }
                        }
                    }

                    // Helper text
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (config.protocol == Protocol.SERIAL) {
                                "Listening on ${serialStats.deviceName ?: "USB device"}"
                            } else {
                                "Send NMEA data to $deviceIp:${config.port}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Protocol selection
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Protocol", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Protocol.entries.forEach { protocol ->
                            FilterChip(
                                selected = config.protocol == protocol,
                                onClick = {
                                    if (!config.isActive) {
                                        viewModel.updateProtocol(protocol)
                                        if (protocol == Protocol.SERIAL) {
                                            viewModel.scanSerialDevices()
                                        }
                                    }
                                },
                                label = { Text(protocol.name) },
                                leadingIcon = {
                                    Icon(
                                        when (protocol) {
                                            Protocol.UDP -> Icons.Default.Public
                                            Protocol.TCP -> Icons.Default.Wifi
                                            Protocol.SERIAL -> Icons.Default.Usb
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                enabled = !config.isActive
                            )
                        }
                    }
                }
            }

            // Serial Configuration (only show when SERIAL protocol is selected)
            if (config.protocol == Protocol.SERIAL) {
                val availableDevices by viewModel.availableDevices.collectAsState()
                var selectedDeviceId by remember { mutableStateOf(config.serialConfig.deviceId) }
                var expanded by remember { mutableStateOf(false) }
                val baudRates = listOf(9600, 19200, 38400, 57600, 115200, 230400)
                var baudRateExpanded by remember { mutableStateOf(false) }

                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Usb,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Serial Device", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { viewModel.scanSerialDevices() },
                                enabled = !config.isActive
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Scan devices")
                            }
                        }

                        // Device selection dropdown
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { if (!config.isActive) expanded = !expanded }
                        ) {
                            OutlinedTextField(
                                value = availableDevices.firstOrNull { it.deviceId == selectedDeviceId }?.displayName
                                    ?: if (availableDevices.isEmpty()) "No devices found" else "Select a device",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("USB Device") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                enabled = !config.isActive && availableDevices.isNotEmpty()
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                availableDevices.forEach { device ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(device.displayName)
                                                Text(
                                                    if (device.hasPermission) "Permission granted" else "Permission required",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (device.hasPermission)
                                                        MaterialTheme.colorScheme.primary
                                                    else
                                                        MaterialTheme.colorScheme.error
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedDeviceId = device.deviceId
                                            viewModel.updateSerialDevice(device)
                                            expanded = false
                                            if (!device.hasPermission) {
                                                viewModel.requestSerialPermission(device)
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (device.hasPermission) Icons.Default.CheckCircle else Icons.Default.Lock,
                                                contentDescription = null
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // Baud rate selector
                        ExposedDropdownMenuBox(
                            expanded = baudRateExpanded,
                            onExpandedChange = { if (!config.isActive) baudRateExpanded = !baudRateExpanded }
                        ) {
                            OutlinedTextField(
                                value = "${config.serialConfig.baudRate}",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Baud Rate") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = baudRateExpanded) },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                enabled = !config.isActive
                            )
                            ExposedDropdownMenu(
                                expanded = baudRateExpanded,
                                onDismissRequest = { baudRateExpanded = false }
                            ) {
                                baudRates.forEach { rate ->
                                    DropdownMenuItem(
                                        text = { Text("$rate bps") },
                                        onClick = {
                                            viewModel.updateSerialBaudRate(rate)
                                            baudRateExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (availableDevices.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "No USB devices detected. Connect a device and tap refresh.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Port and bind address (only show for UDP/TCP)
            if (config.protocol != Protocol.SERIAL) {
                Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Connection", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = portInput,
                        onValueChange = {
                            portInput = it
                            it.toIntOrNull()?.let { port ->
                                if (port in 1..65535) {
                                    viewModel.updatePort(port)
                                }
                            }
                        },
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !config.isActive,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = bindAddressInput,
                        onValueChange = {
                            bindAddressInput = it
                            viewModel.updateBindAddress(it)
                        },
                        label = { Text("Bind Address (0.0.0.0 = all)") },
                        enabled = !config.isActive,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            }

            // Control buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (config.isActive) {
                            viewModel.stopListening()
                        } else {
                            viewModel.startListening()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.isActive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        if (config.isActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (config.isActive) "Stop" else "Start")
                }

                OutlinedButton(
                    onClick = { viewModel.clearStats() },
                    enabled = !config.isActive
                ) {
                    Text("Clear Stats")
                }
            }

            // Status indicator
            if (config.isActive) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(
                                "Listening via ${config.protocol}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            "Port: ${config.port}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusMetric(icon: ImageVector, value: String, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            buildString {
                append(value)
                if (label.isNotEmpty()) {
                    append(" ")
                    append(label)
                }
            },
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun MetricIcon(icon: ImageVector, value: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
