package com.example.testapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.testapp.data.models.NMEAPacket
import com.example.testapp.data.models.Protocol
import com.example.testapp.viewmodels.ListenerViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PacketsScreen(viewModel: ListenerViewModel) {
    val packets = remember { mutableStateListOf<NMEAPacket>() }
    val stats by viewModel.stats.collectAsState()
    val listState = rememberLazyListState()

    var protocolFilter by remember { mutableStateOf<Protocol?>(null) }

    // Collect packets and auto-scroll to top (latest first)
    LaunchedEffect(Unit) {
        viewModel.packets.collect { packet ->
            packets.add(0, packet) // Add to beginning for latest-first display
            if (packets.size > 500) {
                packets.removeAt(packets.lastIndex) // Keep only last 500 packets
            }
        }
    }

    // Auto-scroll to top when new packet arrives
    LaunchedEffect(packets.size) {
        if (packets.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    // Calculate additional statistics
    val uniqueSources = remember(packets.size) {
        packets.map { it.source }.toSet().size
    }
    val udpCount = remember(packets.size) {
        packets.count { it.protocol == Protocol.UDP }
    }
    val tcpCount = remember(packets.size) {
        packets.count { it.protocol == Protocol.TCP }
    }
    val serialCount = remember(packets.size) {
        packets.count { it.protocol == Protocol.SERIAL }
    }
    val firstPacketTime = remember(packets.size) {
        packets.lastOrNull()?.timestamp
    }
    val lastPacketTime = remember(packets.size) {
        packets.firstOrNull()?.timestamp
    }

    // Filter packets based on protocol
    val filteredPackets = remember(packets.size, protocolFilter) {
        if (protocolFilter == null) {
            packets
        } else {
            packets.filter { it.protocol == protocolFilter }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Statistics Card
        PacketStatisticsCard(
            totalPackets = packets.size,
            uniqueSources = uniqueSources,
            udpCount = udpCount,
            tcpCount = tcpCount,
            serialCount = serialCount,
            dataVolume = stats.formattedBytesReceived,
            packetsPerSecond = stats.packetsPerSecond,
            firstPacketTime = firstPacketTime,
            lastPacketTime = lastPacketTime
        )

        // Filter & Control Card
        PacketFilterCard(
            currentFilter = protocolFilter,
            onFilterChange = { protocolFilter = it }
        )

        // Section Header with Clear Button
        if (packets.isNotEmpty()) {
            PacketSectionHeader(
                filteredCount = filteredPackets.size,
                onClearAll = { packets.clear() }
            )
        }

        // Packet List or Empty State
        if (packets.isEmpty()) {
            PacketEmptyState()
        } else {
            // Display filtered packets
            filteredPackets.forEach { packet ->
                PacketCard(packet)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PacketStatisticsCard(
    totalPackets: Int,
    uniqueSources: Int,
    udpCount: Int,
    tcpCount: Int,
    serialCount: Int,
    dataVolume: String,
    packetsPerSecond: Float,
    firstPacketTime: java.time.LocalDateTime?,
    lastPacketTime: java.time.LocalDateTime?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Text(
                "Packet Statistics",
                style = MaterialTheme.typography.titleMedium
            )

            HorizontalDivider()

            // Metrics in FlowRow
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatisticMetric(
                    icon = Icons.Default.Public,
                    value = uniqueSources.toString(),
                    label = "Unique"
                )
                StatisticMetric(
                    icon = Icons.Default.Storage,
                    value = dataVolume,
                    label = "Volume"
                )
                StatisticMetric(
                    icon = Icons.Default.Speed,
                    value = String.format("%.1f", packetsPerSecond),
                    label = "Packets/sec"
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 4-Column Packet Counts (with FlowRow for mobile responsiveness)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatisticMetric(
                    icon = Icons.Default.Inbox,
                    value = totalPackets.toString(),
                    label = "Total",
                    modifier = Modifier.weight(1f)
                )
                StatisticMetric(
                    icon = Icons.Default.Wifi,
                    value = udpCount.toString(),
                    label = "UDP",
                    modifier = Modifier.weight(1f)
                )
                StatisticMetric(
                    icon = Icons.Default.Cable,
                    value = tcpCount.toString(),
                    label = "TCP",
                    modifier = Modifier.weight(1f)
                )
                StatisticMetric(
                    icon = Icons.Default.Usb,
                    value = serialCount.toString(),
                    label = "Serial",
                    modifier = Modifier.weight(1f)
                )
            }

            if (firstPacketTime != null && lastPacketTime != null) {
                HorizontalDivider()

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
                        "Recording from ${firstPacketTime.toLocalTime()} to ${lastPacketTime.toLocalTime()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatisticMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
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
private fun PacketFilterCard(
    currentFilter: Protocol?,
    onFilterChange: (Protocol?) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.FilterList,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Filters",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(12.dp))

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = currentFilter == Protocol.UDP,
                    onClick = {
                        onFilterChange(if (currentFilter == Protocol.UDP) null else Protocol.UDP)
                    },
                    label = { Text("UDP") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Wifi,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = currentFilter == Protocol.TCP,
                    onClick = {
                        onFilterChange(if (currentFilter == Protocol.TCP) null else Protocol.TCP)
                    },
                    label = { Text("TCP") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Cable,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = currentFilter == Protocol.SERIAL,
                    onClick = {
                        onFilterChange(if (currentFilter == Protocol.SERIAL) null else Protocol.SERIAL)
                    },
                    label = { Text("Serial") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Usb,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun PacketSectionHeader(filteredCount: Int, onClearAll: () -> Unit) {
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
                Icons.Default.History,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                "Packet History ($filteredCount)",
                style = MaterialTheme.typography.titleMedium
            )
        }
        OutlinedButton(
            onClick = onClearAll,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Clear All")
        }
    }
}

@Composable
private fun PacketEmptyState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                Icons.Default.Inbox,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "No packets received yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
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
                    "Packets will appear here as they're received",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PacketCard(packet: NMEAPacket) {
    var showHex by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (packet.protocol) {
                Protocol.UDP -> MaterialTheme.colorScheme.surfaceVariant
                Protocol.TCP -> MaterialTheme.colorScheme.secondaryContainer
                Protocol.SERIAL -> MaterialTheme.colorScheme.tertiaryContainer
            }
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header: timestamp, protocol, source
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    packet.formattedTimestamp,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                when (packet.protocol) {
                                    Protocol.UDP -> "UDP"
                                    Protocol.TCP -> "TCP"
                                    Protocol.SERIAL -> "Serial"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                when (packet.protocol) {
                                    Protocol.UDP -> Icons.Default.Wifi
                                    Protocol.TCP -> Icons.Default.Cable
                                    Protocol.SERIAL -> Icons.Default.Usb
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = {},
                        label = { Text(packet.source, style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Computer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            // Section header
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (showHex) Icons.Default.DataObject else Icons.Default.TextFields,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    if (showHex) "Hex Dump" else "NMEA Data",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Data display
            if (showHex) {
                // Hex dump view
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        packet.hexDump,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                // ASCII/NMEA view
                packet.decodedStrings.forEach { line ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            line,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            // Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        "${packet.rawBytes.size} bytes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showHex = !showHex }) {
                    Text(if (showHex) "Show ASCII" else "Show Hex")
                }
            }
        }
    }
}

