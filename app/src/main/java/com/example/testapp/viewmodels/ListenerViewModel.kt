package com.example.testapp.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.testapp.data.models.ListenerConfig
import com.example.testapp.data.models.NMEAPacket
import com.example.testapp.data.models.NetworkStats
import com.example.testapp.data.models.Protocol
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

class ListenerViewModel : ViewModel() {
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

    private var udpListener: UdpListener? = null
    private var tcpListener: TcpListener? = null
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

    fun startListening() {
        if (_config.value.isActive) return

        _config.value = _config.value.copy(isActive = true)

        when (_config.value.protocol) {
            Protocol.UDP -> startUdpListener()
            Protocol.TCP -> startTcpListener()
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

    fun stopListening() {
        _config.value = _config.value.copy(isActive = false)

        udpListener?.stop()
        tcpListener?.stop()
        listenerJob?.cancel()

        udpListener = null
        tcpListener = null
        listenerJob = null
    }

    fun clearStats() {
        udpListener?.reset()
        tcpListener?.reset()
        _stats.value = NetworkStats()
    }

    override fun onCleared() {
        super.onCleared()
        stopListening()
    }
}
