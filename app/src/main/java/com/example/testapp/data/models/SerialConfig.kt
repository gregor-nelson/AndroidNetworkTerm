package com.example.testapp.data.models

data class SerialConfig(
    val deviceId: String? = null,
    val deviceName: String? = null,
    val baudRate: Int = 115200,
    val dataBits: Int = 8,
    val stopBits: Int = 1,
    val parity: Int = 0, // 0=NONE, 1=ODD, 2=EVEN, 3=MARK, 4=SPACE
    val isActive: Boolean = false
)
