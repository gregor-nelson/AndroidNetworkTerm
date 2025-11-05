package com.example.testapp.data.models

data class UsbDeviceInfo(
    val deviceId: String,
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val manufacturerName: String?,
    val productName: String?,
    val hasPermission: Boolean = false
) {
    val displayName: String
        get() = buildString {
            if (!manufacturerName.isNullOrBlank() || !productName.isNullOrBlank()) {
                append(manufacturerName ?: "Unknown")
                append(" ")
                append(productName ?: "Device")
            } else {
                append("USB Device")
            }
            append(" (")
            append(String.format("%04X:%04X", vendorId, productId))
            append(")")
        }
}
