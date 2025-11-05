package com.example.testapp.data.models

data class ListenerConfig(
    val port: Int = 9001,
    val protocol: Protocol = Protocol.UDP,
    val bindAddress: String = "0.0.0.0",
    val isActive: Boolean = false,
    // Serial-specific configuration
    val serialConfig: SerialConfig = SerialConfig()
)
