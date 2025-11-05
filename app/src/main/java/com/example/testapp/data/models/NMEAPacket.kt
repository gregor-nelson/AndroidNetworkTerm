package com.example.testapp.data.models

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class NMEAPacket(
    val timestamp: LocalDateTime = LocalDateTime.now(),
    val sourceAddress: String,
    val sourcePort: Int,
    val protocol: Protocol,
    val rawBytes: ByteArray,
    val decodedStrings: List<String>,
    val hexDump: String
) {
    val formattedTimestamp: String
        get() = timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"))

    val source: String
        get() = "$sourceAddress:$sourcePort"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as NMEAPacket

        if (timestamp != other.timestamp) return false
        if (sourceAddress != other.sourceAddress) return false
        if (sourcePort != other.sourcePort) return false
        if (protocol != other.protocol) return false
        if (!rawBytes.contentEquals(other.rawBytes)) return false
        if (decodedStrings != other.decodedStrings) return false
        if (hexDump != other.hexDump) return false

        return true
    }

    override fun hashCode(): Int {
        var result = timestamp.hashCode()
        result = 31 * result + sourceAddress.hashCode()
        result = 31 * result + sourcePort
        result = 31 * result + protocol.hashCode()
        result = 31 * result + rawBytes.contentHashCode()
        result = 31 * result + decodedStrings.hashCode()
        result = 31 * result + hexDump.hashCode()
        return result
    }
}
