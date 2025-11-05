package com.example.testapp.network

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.example.testapp.data.models.NMEAPacket
import com.example.testapp.data.models.Protocol
import com.example.testapp.data.models.SerialStats
import com.example.testapp.data.models.UsbDeviceInfo
import com.example.testapp.utils.HexDumper
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class SerialListener(
    private val context: Context
) {
    private var serialPort: UsbSerialPort? = null
    private var isRunning = false
    private var selectedDevice: UsbDevice? = null

    private val _packets = MutableSharedFlow<NMEAPacket>(replay = 0)
    val packets: SharedFlow<NMEAPacket> = _packets.asSharedFlow()

    private val _stats = MutableStateFlow(SerialStats())
    val stats: StateFlow<SerialStats> = _stats.asStateFlow()

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _connectionEvents = MutableSharedFlow<String>(replay = 0)
    val connectionEvents: SharedFlow<String> = _connectionEvents.asSharedFlow()

    private val _availableDevices = MutableStateFlow<List<UsbDeviceInfo>>(emptyList())
    val availableDevices: StateFlow<List<UsbDeviceInfo>> = _availableDevices.asStateFlow()

    private var lastPacketTime: LocalDateTime? = null
    private var packetCount = 0L
    private var bytesReceived = 0L
    private var errorCount = 0L

    companion object {
        private const val ACTION_USB_PERMISSION = "com.example.testapp.USB_PERMISSION"
    }

    /**
     * Scans for available USB serial devices
     */
    fun scanDevices() {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)

        val deviceList = availableDrivers.map { driver ->
            val device = driver.device
            UsbDeviceInfo(
                deviceId = device.deviceName,
                deviceName = device.deviceName,
                vendorId = device.vendorId,
                productId = device.productId,
                manufacturerName = device.manufacturerName,
                productName = device.productName,
                hasPermission = usbManager.hasPermission(device)
            )
        }

        _availableDevices.value = deviceList
    }

    /**
     * Requests permission for a specific USB device
     */
    suspend fun requestPermission(deviceInfo: UsbDeviceInfo): Boolean = withContext(Dispatchers.IO) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val device = usbManager.deviceList.values.firstOrNull {
            it.deviceName == deviceInfo.deviceId
        }

        if (device == null) {
            _errors.emit("Device not found")
            return@withContext false
        }

        if (usbManager.hasPermission(device)) {
            return@withContext true
        }

        val permissionIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_USB_PERMISSION),
            PendingIntent.FLAG_IMMUTABLE
        )

        usbManager.requestPermission(device, permissionIntent)

        // Note: Actual permission result will be received via broadcast receiver
        // This should be handled in the MainActivity or ViewModel
        return@withContext false
    }

    /**
     * Starts the serial listener with the specified configuration
     */
    suspend fun start(
        deviceInfo: UsbDeviceInfo,
        baudRate: Int = 115200,
        dataBits: Int = 8,
        stopBits: Int = UsbSerialPort.STOPBITS_1,
        parity: Int = UsbSerialPort.PARITY_NONE
    ) = withContext(Dispatchers.IO) {
        try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
            val device = usbManager.deviceList.values.firstOrNull {
                it.deviceName == deviceInfo.deviceId
            }

            if (device == null) {
                _errors.emit("Device not found")
                return@withContext
            }

            if (!usbManager.hasPermission(device)) {
                _errors.emit("No permission to access device")
                return@withContext
            }

            selectedDevice = device

            // Find driver for the device
            val driver = UsbSerialProber.getDefaultProber().probeDevice(device)
            if (driver == null) {
                _errors.emit("No driver found for device")
                return@withContext
            }

            val connection = usbManager.openDevice(device)
            if (connection == null) {
                _errors.emit("Failed to open device connection")
                return@withContext
            }

            // Open first port
            val port = driver.ports.firstOrNull()
            if (port == null) {
                _errors.emit("No ports available on device")
                connection.close()
                return@withContext
            }

            serialPort = port
            port.open(connection)
            port.setParameters(baudRate, dataBits, stopBits, parity)

            isRunning = true

            val connectionInfo = buildConnectionInfo(baudRate, dataBits, stopBits, parity)
            _connectionEvents.emit("Connected to ${deviceInfo.displayName} at $connectionInfo")

            // Start reading loop
            readLoop(port, deviceInfo, connectionInfo)

        } catch (e: Exception) {
            _errors.emit("Failed to start serial listener: ${e.message}")
            stop()
        }
    }

    /**
     * Continuous read loop for serial data
     */
    private suspend fun readLoop(
        port: UsbSerialPort,
        deviceInfo: UsbDeviceInfo,
        connectionInfo: String
    ) {
        val buffer = ByteArray(4096)

        while (isRunning) {
            try {
                // Read with timeout
                val len = port.read(buffer, 500)

                if (len > 0) {
                    val receivedData = buffer.copyOfRange(0, len)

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

                    _stats.value = SerialStats(
                        packetCount = packetCount,
                        bytesReceived = bytesReceived,
                        packetsPerSecond = packetsPerSec,
                        bytesPerSecond = bytesPerSec,
                        lastPacketTimestamp = now,
                        lastPacketInterval = interval,
                        deviceName = deviceInfo.displayName,
                        connectionInfo = connectionInfo,
                        errorCount = errorCount
                    )

                    // Decode and create packet
                    val decodedStrings = HexDumper.decodeToAscii(receivedData)
                    val hexDump = HexDumper.generate(receivedData)

                    val nmeaPacket = NMEAPacket(
                        timestamp = now,
                        sourceAddress = deviceInfo.deviceId,
                        sourcePort = 0, // Serial doesn't use ports
                        protocol = Protocol.SERIAL,
                        rawBytes = receivedData,
                        decodedStrings = decodedStrings,
                        hexDump = hexDump
                    )

                    _packets.emit(nmeaPacket)
                }

            } catch (e: Exception) {
                if (isRunning) {
                    errorCount++

                    // Check if device was disconnected
                    if (e.message?.contains("device", ignoreCase = true) == true ||
                        e.message?.contains("disconnected", ignoreCase = true) == true) {
                        _errors.emit("Device disconnected")
                        _connectionEvents.emit("Device disconnected")
                        stop()
                        break
                    } else {
                        _errors.emit("Error reading serial data: ${e.message}")
                    }
                }
            }
        }
    }

    /**
     * Stops the serial listener
     */
    fun stop() {
        isRunning = false
        try {
            serialPort?.close()
        } catch (e: Exception) {
            // Ignore close errors
        }
        serialPort = null
        selectedDevice = null
    }

    /**
     * Resets statistics
     */
    fun reset() {
        packetCount = 0
        bytesReceived = 0
        errorCount = 0
        lastPacketTime = null
        _stats.value = SerialStats()
    }

    /**
     * Builds connection info string (e.g., "115200 8N1")
     */
    private fun buildConnectionInfo(
        baudRate: Int,
        dataBits: Int,
        stopBits: Int,
        parity: Int
    ): String {
        val parityChar = when (parity) {
            UsbSerialPort.PARITY_NONE -> 'N'
            UsbSerialPort.PARITY_ODD -> 'O'
            UsbSerialPort.PARITY_EVEN -> 'E'
            UsbSerialPort.PARITY_MARK -> 'M'
            UsbSerialPort.PARITY_SPACE -> 'S'
            else -> 'N'
        }

        val stopBitsValue = when (stopBits) {
            UsbSerialPort.STOPBITS_1 -> "1"
            UsbSerialPort.STOPBITS_1_5 -> "1.5"
            UsbSerialPort.STOPBITS_2 -> "2"
            else -> "1"
        }

        return "$baudRate $dataBits$parityChar$stopBitsValue"
    }
}
