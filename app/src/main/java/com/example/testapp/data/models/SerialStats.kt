package com.example.testapp.data.models

import java.time.LocalDateTime

data class SerialStats(
    val packetCount: Long = 0,
    val bytesReceived: Long = 0,
    val packetsPerSecond: Float = 0.0f,
    val bytesPerSecond: Float = 0.0f,
    val lastPacketTimestamp: LocalDateTime? = null,
    val lastPacketInterval: Float? = null, // milliseconds
    val deviceName: String? = null,
    val connectionInfo: String? = null, // e.g., "115200 8N1"
    val errorCount: Long = 0 // Serial communication errors
) {
    val formattedBytesReceived: String
        get() = when {
            bytesReceived < 1024 -> "$bytesReceived B"
            bytesReceived < 1024 * 1024 -> String.format("%.2f KB", bytesReceived / 1024.0)
            else -> String.format("%.2f MB", bytesReceived / (1024.0 * 1024.0))
        }
}
