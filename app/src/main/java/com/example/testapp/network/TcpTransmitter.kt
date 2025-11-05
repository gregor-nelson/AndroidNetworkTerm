package com.example.testapp.network

import com.example.testapp.data.models.GpsStatus
import com.example.testapp.data.models.TransmitterConfig
import com.example.testapp.utils.NMEAUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket

class TcpTransmitter {
    private var socket: Socket? = null
    private var writer: PrintWriter? = null
    private var isRunning = false

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _transmittedData = MutableSharedFlow<String>(replay = 0)
    val transmittedData: SharedFlow<String> = _transmittedData.asSharedFlow()

    private val _connectionStatus = MutableSharedFlow<String>(replay = 1)
    val connectionStatus: SharedFlow<String> = _connectionStatus.asSharedFlow()

    private val _packetCount = MutableStateFlow(0L)
    val packetCount: StateFlow<Long> = _packetCount.asStateFlow()

    suspend fun start(
        config: TransmitterConfig,
        gpsProvider: () -> GpsStatus
    ) = withContext(Dispatchers.IO) {
        try {
            // Connect to target
            socket = Socket().apply {
                soTimeout = 5000 // 5 second connection timeout
                connect(InetSocketAddress(config.targetIp, config.targetPort), 5000)
            }

            writer = PrintWriter(socket?.getOutputStream(), true)
            isRunning = true

            _connectionStatus.emit("Connected to ${config.targetIp}:${config.targetPort}")

            var count = 0L

            while (isRunning && socket?.isConnected == true) {
                try {
                    // Get current GPS data
                    val gpsStatus = gpsProvider()

                    // Generate all enabled NMEA messages
                    val messages = mutableListOf<String>()

                    if (config.enableHDT) {
                        messages.add(NMEAUtils.generateHDT(gpsStatus.bearing))
                    }

                    if (config.enableGGA) {
                        messages.add(
                            NMEAUtils.generateGGA(
                                latitude = gpsStatus.latitude,
                                longitude = gpsStatus.longitude,
                                altitude = gpsStatus.altitude
                            )
                        )
                    }

                    if (config.enableRMC) {
                        messages.add(
                            NMEAUtils.generateRMC(
                                latitude = gpsStatus.latitude,
                                longitude = gpsStatus.longitude,
                                speed = gpsStatus.speedKnots,
                                track = gpsStatus.bearing
                            )
                        )
                    }

                    // Send all enabled messages
                    messages.forEach { message ->
                        writer?.print(message)
                        writer?.flush()

                        if (writer?.checkError() == true) {
                            _errors.emit("Connection lost")
                            return@withContext
                        }

                        count++
                        _transmittedData.emit(message.trim())
                    }

                    _packetCount.value = count

                    // Wait for the interval
                    delay((config.interval * 1000).toLong())

                } catch (e: Exception) {
                    if (isRunning) {
                        _errors.emit("Transmission error: ${e.message}")
                        break
                    }
                }
            }
        } catch (e: Exception) {
            _errors.emit("Failed to connect: ${e.message}")
            _connectionStatus.emit("Disconnected")
        } finally {
            stop()
        }
    }

    fun stop() {
        isRunning = false
        writer?.close()
        writer = null
        socket?.close()
        socket = null
    }

    fun reset() {
        _packetCount.value = 0L
    }
}
