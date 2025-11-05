package com.example.testapp.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.testapp.data.models.ListenerConfig
import com.example.testapp.data.models.NMEAPacket
import com.example.testapp.data.models.NetworkStats
import com.example.testapp.data.models.Protocol
import com.example.testapp.data.models.SerialConfig
import com.example.testapp.data.models.SerialStats
import com.example.testapp.data.models.UsbDeviceInfo
import com.example.testapp.network.SerialListener
import com.example.testapp.network.TcpListener
import com.example.testapp.network.UdpListener
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ListenerViewModel(private val context: Context) : ViewModel() {
    private val _config = MutableStateFlow(ListenerConfig())
    val config: StateFlow<ListenerConfig> = _config.asStateFlow()

    private val _packets = MutableSharedFlow<NMEAPacket>(replay = 100)
    val packets: SharedFlow<NMEAPacket> = _packets.asSharedFlow()

    private val _stats = MutableStateFlow(NetworkStats())
    val stats: StateFlow<NetworkStats> = _stats.asStateFlow()

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _connectionEvents = MutableSharedFlow<String>(replay = 0)
    val connectionEvents: SharedFlow<String> = _connectionEvents.asSharedFlow()

    private val _availableDevices = MutableStateFlow<List<UsbDeviceInfo>>(emptyList())
    val availableDevices: StateFlow<List<UsbDeviceInfo>> = _availableDevices.asStateFlow()

    private val _serialStats = MutableStateFlow(SerialStats())
    val serialStats: StateFlow<SerialStats> = _serialStats.asStateFlow()

    private var udpListener: UdpListener? = null
    private var tcpListener: TcpListener? = null
    private var serialListener: SerialListener? = null
    private var listenerJob: Job? = null

    fun updatePort(port: Int) {
        _config.value = _config.value.copy(port = port)
    }

    fun updateProtocol(protocol: Protocol) {
        _config.value = _config.value.copy(protocol = protocol)
    }

    fun updateBindAddress(address: String) {
        _config.value = _config.value.copy(bindAddress = address)
    }

    fun updateSerialConfig(serialConfig: SerialConfig) {
        _config.value = _config.value.copy(serialConfig = serialConfig)
    }

    fun updateSerialDevice(deviceInfo: UsbDeviceInfo?) {
        val updatedSerialConfig = _config.value.serialConfig.copy(
            deviceId = deviceInfo?.deviceId,
            deviceName = deviceInfo?.displayName
        )
        _config.value = _config.value.copy(serialConfig = updatedSerialConfig)
    }

    fun updateSerialBaudRate(baudRate: Int) {
        val updatedSerialConfig = _config.value.serialConfig.copy(baudRate = baudRate)
        _config.value = _config.value.copy(serialConfig = updatedSerialConfig)
    }

    fun scanSerialDevices() {
        serialListener = SerialListener(context)
        serialListener?.scanDevices()
        viewModelScope.launch {
            serialListener?.availableDevices?.collect { devices ->
                _availableDevices.value = devices
            }
        }
    }

    fun requestSerialPermission(deviceInfo: UsbDeviceInfo) {
        viewModelScope.launch {
            serialListener?.requestPermission(deviceInfo)
        }
    }

    fun startListening() {
        if (_config.value.isActive) return

        _config.value = _config.value.copy(isActive = true)

        when (_config.value.protocol) {
            Protocol.UDP -> startUdpListener()
            Protocol.TCP -> startTcpListener()
            Protocol.SERIAL -> startSerialListener()
        }
    }

    private fun startUdpListener() {
        udpListener = UdpListener(_config.value.port, _config.value.bindAddress)

        listenerJob = viewModelScope.launch {
            // Collect packets
            launch {
                udpListener?.packets?.collect { packet ->
                    _packets.emit(packet)
                }
            }

            // Collect stats
            launch {
                udpListener?.stats?.collect { stats ->
                    _stats.value = stats
                }
            }

            // Collect errors
            launch {
                udpListener?.errors?.collect { error ->
                    _errors.emit(error)
                }
            }

            // Start listening
            udpListener?.start()
        }
    }

    private fun startTcpListener() {
        tcpListener = TcpListener(_config.value.port, _config.value.bindAddress)

        listenerJob = viewModelScope.launch {
            // Collect packets
            launch {
                tcpListener?.packets?.collect { packet ->
                    _packets.emit(packet)
                }
            }

            // Collect stats
            launch {
                tcpListener?.stats?.collect { stats ->
                    _stats.value = stats
                }
            }

            // Collect errors
            launch {
                tcpListener?.errors?.collect { error ->
                    _errors.emit(error)
                }
            }

            // Collect connection events
            launch {
                tcpListener?.connectionEvents?.collect { event ->
                    _connectionEvents.emit(event)
                }
            }

            // Start listening
            tcpListener?.start()
        }
    }

    private fun startSerialListener() {
        val serialConfig = _config.value.serialConfig

        // Validate that a device is selected
        if (serialConfig.deviceId == null) {
            viewModelScope.launch {
                _errors.emit("No serial device selected")
            }
            _config.value = _config.value.copy(isActive = false)
            return
        }

        serialListener = SerialListener(context)

        listenerJob = viewModelScope.launch {
            // Collect packets
            launch {
                serialListener?.packets?.collect { packet ->
                    _packets.emit(packet)
                }
            }

            // Collect serial stats
            launch {
                serialListener?.stats?.collect { stats ->
                    _serialStats.value = stats
                }
            }

            // Collect errors
            launch {
                serialListener?.errors?.collect { error ->
                    _errors.emit(error)
                }
            }

            // Collect connection events
            launch {
                serialListener?.connectionEvents?.collect { event ->
                    _connectionEvents.emit(event)
                }
            }

            // Find the device info from available devices
            val deviceInfo = _availableDevices.value.firstOrNull {
                it.deviceId == serialConfig.deviceId
            }

            if (deviceInfo == null) {
                _errors.emit("Device not found")
                _config.value = _config.value.copy(isActive = false)
                return@launch
            }

            // Start listening with configured parameters
            serialListener?.start(
                deviceInfo = deviceInfo,
                baudRate = serialConfig.baudRate,
                dataBits = serialConfig.dataBits,
                stopBits = serialConfig.stopBits,
                parity = serialConfig.parity
            )
        }
    }

    fun stopListening() {
        _config.value = _config.value.copy(isActive = false)

        udpListener?.stop()
        tcpListener?.stop()
        serialListener?.stop()
        listenerJob?.cancel()

        udpListener = null
        tcpListener = null
        serialListener = null
        listenerJob = null
    }

    fun clearStats() {
        udpListener?.reset()
        tcpListener?.reset()
        serialListener?.reset()
        _stats.value = NetworkStats()
        _serialStats.value = SerialStats()
    }

    override fun onCleared() {
        super.onCleared()
        stopListening()
    }
}
