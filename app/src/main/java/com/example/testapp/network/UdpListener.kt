package com.example.testapp.network

import com.example.testapp.data.models.NMEAPacket
import com.example.testapp.data.models.NetworkStats
import com.example.testapp.data.models.Protocol
import com.example.testapp.utils.HexDumper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class UdpListener(
    private val port: Int,
    private val bindAddress: String = "0.0.0.0"
) {
    private var socket: DatagramSocket? = null
    private var isRunning = false

    private val _packets = MutableSharedFlow<NMEAPacket>(replay = 0)
    val packets: SharedFlow<NMEAPacket> = _packets.asSharedFlow()

    private val _stats = MutableStateFlow(NetworkStats())
    val stats: StateFlow<NetworkStats> = _stats.asStateFlow()

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private var lastPacketTime: LocalDateTime? = null
    private var packetCount = 0L
    private var bytesReceived = 0L
    private var currentSource: String? = null

    suspend fun start() = withContext(Dispatchers.IO) {
        try {
            socket = DatagramSocket(port, InetAddress.getByName(bindAddress)).apply {
                soTimeout = 500 // 500ms timeout to allow checking isRunning
                reuseAddress = true
            }
            isRunning = true

            val buffer = ByteArray(4096)
            val packet = DatagramPacket(buffer, buffer.size)

            while (isRunning) {
                try {
                    socket?.receive(packet)

                    val receivedData = packet.data.copyOfRange(0, packet.length)
                    val sourceAddress = packet.address.hostAddress ?: "unknown"
                    val sourcePort = packet.port
                    val source = "$sourceAddress:$sourcePort"

                    // Check for source change
                    if (currentSource != null && currentSource != source) {
                        _errors.emit("Warning: Source changed from $currentSource to $source")
                    }
                    currentSource = source

                    // Calculate timing
                    val now = LocalDateTime.now()
                    val interval = lastPacketTime?.let { last ->
                        ChronoUnit.MILLIS.between(last, now).toFloat()
                    }
                    lastPacketTime = now

                    // Update statistics
                    packetCount++
                    bytesReceived += receivedData.size

                    // Calculate rates (simple moving average)
                    val packetsPerSec = if (interval != null && interval > 0) {
                        1000f / interval
                    } else 0f

                    val bytesPerSec = if (interval != null && interval > 0) {
                        receivedData.size * (1000f / interval)
                    } else 0f

                    _stats.value = NetworkStats(
                        packetCount = packetCount,
                        bytesReceived = bytesReceived,
                        packetsPerSecond = packetsPerSec,
                        bytesPerSecond = bytesPerSec,
                        lastPacketTimestamp = now,
                        lastPacketInterval = interval,
                        currentSource = source
                    )

                    // Decode and create packet
                    val decodedStrings = HexDumper.decodeToAscii(receivedData)
                    val hexDump = HexDumper.generate(receivedData)

                    val nmeaPacket = NMEAPacket(
                        timestamp = now,
                        sourceAddress = sourceAddress,
                        sourcePort = sourcePort,
                        protocol = Protocol.UDP,
                        rawBytes = receivedData,
                        decodedStrings = decodedStrings,
                        hexDump = hexDump
                    )

                    _packets.emit(nmeaPacket)

                } catch (e: SocketTimeoutException) {
                    // Timeout is expected, just continue
                    continue
                } catch (e: Exception) {
                    if (isRunning) {
                        _errors.emit("Error receiving packet: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            _errors.emit("Failed to start UDP listener: ${e.message}")
        } finally {
            stop()
        }
    }

    fun stop() {
        isRunning = false
        socket?.close()
        socket = null
    }

    fun reset() {
        packetCount = 0
        bytesReceived = 0
        lastPacketTime = null
        currentSource = null
        _stats.value = NetworkStats()
    }
}
