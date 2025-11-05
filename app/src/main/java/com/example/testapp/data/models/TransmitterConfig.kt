package com.example.testapp.data.models

data class TransmitterConfig(
    val targetIp: String = "192.168.1.255",
    val targetPort: Int = 9002,
    val protocol: Protocol = Protocol.UDP,
    val interval: Float = 1.0f, // seconds
    val isActive: Boolean = false,

    // Individual message type enables - user can enable any combination
    val enableHDT: Boolean = true,
    val enableGGA: Boolean = false,
    val enableRMC: Boolean = false

    // All NMEA messages now use device GPS data automatically (including HDT bearing)
)
