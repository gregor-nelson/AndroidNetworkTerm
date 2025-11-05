package com.example.testapp.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.testapp.data.models.GpsStatus
import com.example.testapp.data.models.Protocol
import com.example.testapp.data.models.TransmitterConfig
import com.example.testapp.network.LocationProvider
import com.example.testapp.network.TcpTransmitter
import com.example.testapp.network.UdpTransmitter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TransmitterViewModel(context: Context) : ViewModel() {
    private val locationProvider = LocationProvider(context)

    private val _config = MutableStateFlow(TransmitterConfig())
    val config: StateFlow<TransmitterConfig> = _config.asStateFlow()

    private val _transmittedData = MutableSharedFlow<String>(replay = 50)
    val transmittedData: SharedFlow<String> = _transmittedData.asSharedFlow()

    private val _errors = MutableSharedFlow<String>(replay = 0)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _connectionStatus = MutableSharedFlow<String>(replay = 1)
    val connectionStatus: SharedFlow<String> = _connectionStatus.asSharedFlow()

    private val _packetCount = MutableStateFlow(0L)
    val packetCount: StateFlow<Long> = _packetCount.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private val _currentLocation = MutableStateFlow<Triple<Double, Double, Double>?>(null)
    val currentLocation: StateFlow<Triple<Double, Double, Double>?> = _currentLocation.asStateFlow()

    private val _gpsStatus = MutableStateFlow(GpsStatus())
    val gpsStatus: StateFlow<GpsStatus> = _gpsStatus.asStateFlow()

    private var udpTransmitter: UdpTransmitter? = null
    private var tcpTransmitter: TcpTransmitter? = null
    private var transmitterJob: Job? = null

    init {
        checkLocationPermission()
        // Start GPS updates immediately if permission is available
        if (locationProvider.checkPermissions()) {
            locationProvider.startLocationUpdates()
        }
        viewModelScope.launch {
            locationProvider.location.collect { location ->
                _currentLocation.value = location
            }
        }
        viewModelScope.launch {
            locationProvider.gpsStatus.collect { status ->
                _gpsStatus.value = status
            }
        }
    }

    fun checkLocationPermission() {
        _hasLocationPermission.value = locationProvider.checkPermissions()
    }

    fun startLocationUpdates() {
        locationProvider.startLocationUpdates()
    }

    fun stopLocationUpdates() {
        locationProvider.stopLocationUpdates()
    }

    fun updateTargetIp(ip: String) {
        _config.value = _config.value.copy(targetIp = ip)
    }

    fun updateTargetPort(port: Int) {
        _config.value = _config.value.copy(targetPort = port)
    }

    fun updateProtocol(protocol: Protocol) {
        _config.value = _config.value.copy(protocol = protocol)
    }

    fun updateInterval(interval: Float) {
        _config.value = _config.value.copy(interval = interval)
    }

    fun updateEnableHDT(enabled: Boolean) {
        _config.value = _config.value.copy(enableHDT = enabled)
    }

    fun updateEnableGGA(enabled: Boolean) {
        _config.value = _config.value.copy(enableGGA = enabled)
    }

    fun updateEnableRMC(enabled: Boolean) {
        _config.value = _config.value.copy(enableRMC = enabled)
    }

    fun startTransmitting() {
        if (_config.value.isActive) return

        _config.value = _config.value.copy(isActive = true)

        when (_config.value.protocol) {
            Protocol.UDP -> startUdpTransmitter()
            Protocol.TCP -> startTcpTransmitter()
            Protocol.SERIAL -> {} // Serial transmission not supported in transmitter
        }
    }

    private fun startUdpTransmitter() {
        udpTransmitter = UdpTransmitter()

        transmitterJob = viewModelScope.launch {
            // Collect transmitted data
            launch {
                udpTransmitter?.transmittedData?.collect { data ->
                    _transmittedData.emit(data)
                }
            }

            // Collect errors
            launch {
                udpTransmitter?.errors?.collect { error ->
                    _errors.emit(error)
                }
            }

            // Collect packet count
            launch {
                udpTransmitter?.packetCount?.collect { count ->
                    _packetCount.value = count
                }
            }

            // Start transmitting - always provide GPS data
            udpTransmitter?.start(_config.value) {
                _gpsStatus.value
            }
        }
    }

    private fun startTcpTransmitter() {
        tcpTransmitter = TcpTransmitter()

        transmitterJob = viewModelScope.launch {
            // Collect transmitted data
            launch {
                tcpTransmitter?.transmittedData?.collect { data ->
                    _transmittedData.emit(data)
                }
            }

            // Collect errors
            launch {
                tcpTransmitter?.errors?.collect { error ->
                    _errors.emit(error)
                }
            }

            // Collect connection status
            launch {
                tcpTransmitter?.connectionStatus?.collect { status ->
                    _connectionStatus.emit(status)
                }
            }

            // Collect packet count
            launch {
                tcpTransmitter?.packetCount?.collect { count ->
                    _packetCount.value = count
                }
            }

            // Start transmitting - always provide GPS data
            tcpTransmitter?.start(_config.value) {
                _gpsStatus.value
            }
        }
    }

    fun stopTransmitting() {
        _config.value = _config.value.copy(isActive = false)

        udpTransmitter?.stop()
        tcpTransmitter?.stop()
        transmitterJob?.cancel()

        udpTransmitter = null
        tcpTransmitter = null
        transmitterJob = null
    }

    fun clearStats() {
        udpTransmitter?.reset()
        tcpTransmitter?.reset()
        _packetCount.value = 0L
    }

    override fun onCleared() {
        super.onCleared()
        stopTransmitting()
        stopLocationUpdates()
    }
}
