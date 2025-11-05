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
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class TcpListener(
    private val port: Int,
    private val bindAddress: String = "0.0.0.0"
) {
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var isRunning = false

    private val _packets = MutableSharedFlow<NMEAPacket>(replay = 0)
    val packets: SharedFlow<NMEAPacket> = _packets.asSharedFlow()

    private val _stats = MutableStateFlow(NetworkStats())
    val stats: StateFlow<NetworkStats> = _stats.asStateFlow()

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _connectionEvents = MutableSharedFlow<String>(replay = 0)
    val connectionEvents: SharedFlow<String> = _connectionEvents.asSharedFlow()

    private var lastPacketTime: LocalDateTime? = null
    private var packetCount = 0L
    private var bytesReceived = 0L
    private var currentSource: String? = null

    suspend fun start() = withContext(Dispatchers.IO) {
        try {
            serverSocket = ServerSocket(port, 1, InetAddress.getByName(bindAddress)).apply {
                soTimeout = 500 // 500ms timeout for accept
                reuseAddress = true
            }
            isRunning = true

            _connectionEvents.emit("TCP Server listening on $bindAddress:$port")

            while (isRunning) {
                try {
                    // Wait for client connection
                    clientSocket = serverSocket?.accept()
                    val client = clientSocket ?: break

                    val sourceAddress = client.inetAddress.hostAddress ?: "unknown"
                    val sourcePort = client.port
                    val source = "$sourceAddress:$sourcePort"

                    _connectionEvents.emit("Client CONNECTED: $source")
                    currentSource = source

                    // Handle client connection
                    handleClient(client, sourceAddress, sourcePort)

                    _connectionEvents.emit("Client DISCONNECTED: $source")

                } catch (e: SocketTimeoutException) {
                    // Timeout is expected, just continue
                    continue
                } catch (e: Exception) {
                    if (isRunning) {
                        _errors.emit("Accept error: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            _errors.emit("Failed to start TCP listener: ${e.message}")
        } finally {
            stop()
        }
    }

    private suspend fun handleClient(client: Socket, sourceAddress: String, sourcePort: Int) {
        try {
            client.soTimeout = 500 // 500ms read timeout
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val buffer = CharArray(4096)

            while (isRunning && client.isConnected) {
                try {
                    val charsRead = reader.read(buffer)
                    if (charsRead == -1) {
                        // Connection closed by client
                        break
                    }

                    val receivedData = String(buffer, 0, charsRead).toByteArray()
                    val source = "$sourceAddress:$sourcePort"

                    // Calculate timing
                    val now = LocalDateTime.now()
                    val interval = lastPacketTime?.let { last ->
                        ChronoUnit.MILLIS.between(last, now).toFloat()
                    }
                    lastPacketTime = now

                    // Update statistics
                    packetCount++
                    bytesReceived += receivedData.size

                    // Calculate rates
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
                        protocol = Protocol.TCP,
                        rawBytes = receivedData,
                        decodedStrings = decodedStrings,
                        hexDump = hexDump
                    )

                    _packets.emit(nmeaPacket)

                } catch (e: SocketTimeoutException) {
                    // Timeout is expected, continue
                    continue
                } catch (e: Exception) {
                    if (isRunning) {
                        _errors.emit("Error reading from client: ${e.message}")
                    }
                    break
                }
            }
        } catch (e: Exception) {
            _errors.emit("Client handler error: ${e.message}")
        } finally {
            clientSocket?.close()
            clientSocket = null
        }
    }

    fun stop() {
        isRunning = false
        clientSocket?.close()
        clientSocket = null
        serverSocket?.close()
        serverSocket = null
    }

    fun reset() {
        packetCount = 0
        bytesReceived = 0
        lastPacketTime = null
        currentSource = null
        _stats.value = NetworkStats()
    }
}
