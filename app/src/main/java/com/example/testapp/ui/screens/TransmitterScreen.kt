package com.example.testapp.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.testapp.data.models.FixQuality
import com.example.testapp.data.models.Protocol
import com.example.testapp.viewmodels.TransmitterViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransmitterScreen(viewModel: TransmitterViewModel) {
    val config by viewModel.config.collectAsState()
    val packetCount by viewModel.packetCount.collectAsState()
    val hasLocationPermission by viewModel.hasLocationPermission.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    val gpsStatus by viewModel.gpsStatus.collectAsState()

    var targetIpInput by remember { mutableStateOf(config.targetIp) }
    var targetPortInput by remember { mutableStateOf(config.targetPort.toString()) }
    var intervalInput by remember { mutableStateOf(config.interval.toString()) }

    // Permission launcher for location
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            viewModel.checkLocationPermission()
            viewModel.startLocationUpdates()
        }
    }

    // Request location permission at startup if not granted
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Collect errors and show snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.errors.collect { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    // Collect connection status for TCP
    LaunchedEffect(Unit) {
        viewModel.connectionStatus.collect { status ->
            snackbarHostState.showSnackbar(status)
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
            // Unified Status Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        config.isActive && gpsStatus.fixQuality in listOf(FixQuality.GOOD, FixQuality.EXCELLENT) ->
                            MaterialTheme.colorScheme.primaryContainer
                        config.isActive -> MaterialTheme.colorScheme.secondaryContainer
                        gpsStatus.fixQuality == FixQuality.NO_FIX -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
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
                            // Transmission status
                            if (config.isActive) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Active",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "Active",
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

                    // Transmission metrics - Row 1: Packets sent
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "$packetCount Packets Sent",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Transmission metrics - Row 2: Protocol, Interval, Messages
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusMetric(
                            if (config.protocol == Protocol.UDP) Icons.Default.Public else Icons.Default.Wifi,
                            config.protocol.name,
                            ":${config.targetPort}"
                        )
                        StatusMetric(Icons.Default.Schedule, "${config.interval}s", "Interval")

                        // Show enabled messages
                        val enabledMessages = buildList {
                            if (config.enableHDT) add("HDT")
                            if (config.enableGGA) add("GGA")
                            if (config.enableRMC) add("RMC")
                        }
                        if (enabledMessages.isNotEmpty()) {
                            StatusMetric(
                                Icons.Default.Satellite,
                                enabledMessages.joinToString(","),
                                ""
                            )
                        }
                    }

                    HorizontalDivider()

                    // GPS header with quality
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = "GPS",
                                modifier = Modifier.size(20.dp)
                            )
                            Text("GPS", style = MaterialTheme.typography.titleSmall)
                        }

                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    gpsStatus.fixQuality.description,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.FiberManualRecord,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = when (gpsStatus.fixQuality) {
                                    FixQuality.NO_FIX -> MaterialTheme.colorScheme.error
                                    FixQuality.POOR -> MaterialTheme.colorScheme.tertiary
                                    FixQuality.FAIR -> MaterialTheme.colorScheme.secondary
                                    FixQuality.GOOD, FixQuality.EXCELLENT -> MaterialTheme.colorScheme.primary
                                },
                                labelColor = when (gpsStatus.fixQuality) {
                                    FixQuality.NO_FIX -> MaterialTheme.colorScheme.onError
                                    FixQuality.POOR -> MaterialTheme.colorScheme.onTertiary
                                    FixQuality.FAIR -> MaterialTheme.colorScheme.onSecondary
                                    FixQuality.GOOD, FixQuality.EXCELLENT -> MaterialTheme.colorScheme.onPrimary
                                },
                                leadingIconContentColor = when (gpsStatus.fixQuality) {
                                    FixQuality.NO_FIX -> MaterialTheme.colorScheme.onError
                                    FixQuality.POOR -> MaterialTheme.colorScheme.onTertiary
                                    FixQuality.FAIR -> MaterialTheme.colorScheme.onSecondary
                                    FixQuality.GOOD, FixQuality.EXCELLENT -> MaterialTheme.colorScheme.onPrimary
                                }
                            )
                        )
                    }

                    if (gpsStatus.hasFix) {
                        // Position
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
                                "%.6f, %.6f".format(gpsStatus.latitude, gpsStatus.longitude),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        // GPS metrics row
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GpsMetricIcon(Icons.Default.Terrain, "%.1fm".format(gpsStatus.altitude))
                            GpsMetricIcon(Icons.Default.DirectionsRun, "%.1f kts".format(gpsStatus.speedKnots))
                            GpsMetricIcon(Icons.Default.Navigation, gpsStatus.formattedBearing)
                            GpsMetricIcon(Icons.Default.MyLocation, gpsStatus.formattedAccuracy)
                        }

                        // Last update
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                gpsStatus.timeSinceUpdate,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Error,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                if (hasLocationPermission) "Waiting for GPS fix..." else "Location permission required",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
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
                                    }
                                },
                                label = { Text(protocol.name) },
                                leadingIcon = {
                                    Icon(
                                        if (protocol == Protocol.UDP) Icons.Default.Public else Icons.Default.Wifi,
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

            // Target configuration
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Language,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Target", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedTextField(
                        value = targetIpInput,
                        onValueChange = {
                            targetIpInput = it
                            viewModel.updateTargetIp(it)
                        },
                        label = { Text("IP Address") },
                        enabled = !config.isActive,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = targetPortInput,
                        onValueChange = {
                            targetPortInput = it
                            it.toIntOrNull()?.let { port ->
                                if (port in 1..65535) {
                                    viewModel.updateTargetPort(port)
                                }
                            }
                        },
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !config.isActive,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Message configuration
            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Message Configuration", style = MaterialTheme.typography.titleMedium)
                    }

                    // Show current GPS location
                    if (currentLocation != null) {
                        val (lat, lon, alt) = currentLocation!!
                        Text(
                            "GPS: %.6f, %.6f (%.1fm)".format(lat, lon, alt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            "GPS: Waiting for fix...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Divider()

                    OutlinedTextField(
                        value = intervalInput,
                        onValueChange = {
                            intervalInput = it
                            it.toFloatOrNull()?.let { interval ->
                                if (interval > 0) {
                                    viewModel.updateInterval(interval)
                                }
                            }
                        },
                        label = { Text("Interval (seconds)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        enabled = !config.isActive,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Divider()

                    // HDT message type
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Explore,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text("HDT - Heading True", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "True heading from device GPS bearing",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = config.enableHDT,
                            onCheckedChange = { viewModel.updateEnableHDT(it) },
                            enabled = !config.isActive
                        )
                    }

                    Divider()

                    // GGA message type
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text("GGA - GPS Fix Data", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Position, altitude, fix quality",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = config.enableGGA,
                            onCheckedChange = { viewModel.updateEnableGGA(it) },
                            enabled = !config.isActive
                        )
                    }

                    Divider()

                    // RMC message type
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Map,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text("RMC - Recommended Minimum", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Position, speed, track, date/time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = config.enableRMC,
                            onCheckedChange = { viewModel.updateEnableRMC(it) },
                            enabled = !config.isActive
                        )
                    }
                }
            }

            // Control buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hasEnabledMessages = config.enableHDT || config.enableGGA || config.enableRMC

                Button(
                    onClick = {
                        if (config.isActive) {
                            viewModel.stopTransmitting()
                        } else {
                            viewModel.startTransmitting()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = hasEnabledMessages,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.isActive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        if (config.isActive) Icons.Default.Stop else Icons.Default.Send,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (config.isActive) "Stop" else "Start")
                }

                OutlinedButton(
                    onClick = { viewModel.clearStats() },
                    enabled = !config.isActive
                ) {
                    Text("Clear")
                }
            }

            // Warning if no messages enabled
            if (!config.enableHDT && !config.enableGGA && !config.enableRMC && !config.isActive) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        "Enable at least one message type to start transmitting",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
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
                                "Transmitting via ${config.protocol}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        // Show which messages are enabled
                        val enabledMessages = buildList {
                            if (config.enableHDT) add("HDT")
                            if (config.enableGGA) add("GGA")
                            if (config.enableRMC) add("RMC")
                        }

                        if (enabledMessages.isNotEmpty()) {
                            Text(
                                "Messages: ${enabledMessages.joinToString(", ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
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
private fun GpsMetricIcon(icon: ImageVector, value: String) {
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
