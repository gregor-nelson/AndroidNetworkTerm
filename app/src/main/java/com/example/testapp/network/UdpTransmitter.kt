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
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class UdpTransmitter {
    private var socket: DatagramSocket? = null
    private var isRunning = false

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _transmittedData = MutableSharedFlow<String>(replay = 0)
    val transmittedData: SharedFlow<String> = _transmittedData.asSharedFlow()

    private val _packetCount = MutableStateFlow(0L)
    val packetCount: StateFlow<Long> = _packetCount.asStateFlow()

    suspend fun start(
        config: TransmitterConfig,
        gpsProvider: () -> GpsStatus
    ) = withContext(Dispatchers.IO) {
        try {
            socket = DatagramSocket()
            isRunning = true

            val targetAddress = InetAddress.getByName(config.targetIp)
            var count = 0L

            while (isRunning) {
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
                        val data = message.toByteArray()
                        val packet = DatagramPacket(
                            data,
                            data.size,
                            targetAddress,
                            config.targetPort
                        )

                        socket?.send(packet)
                        count++
                        _transmittedData.emit(message.trim())
                    }

                    _packetCount.value = count

                    // Wait for the interval
                    delay((config.interval * 1000).toLong())

                } catch (e: Exception) {
                    if (isRunning) {
                        _errors.emit("Transmission error: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            _errors.emit("Failed to start UDP transmitter: ${e.message}")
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
        _packetCount.value = 0L
    }
}
