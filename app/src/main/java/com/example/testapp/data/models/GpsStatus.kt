package com.example.testapp.data.models

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class GpsStatus(
    val hasFix: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val accuracy: Float = 0f, // meters
    val speed: Float = 0f, // m/s
    val bearing: Float = 0f, // degrees (0-360)
    val provider: String = "Unknown",
    val lastUpdateTime: LocalDateTime? = null
) {
    val speedKnots: Float
        get() = speed * 1.94384f // m/s to knots

    val formattedAccuracy: String
        get() = if (accuracy > 0) "±%.1fm".format(accuracy) else "Unknown"

    val formattedBearing: String
        get() = if (bearing > 0 || speed > 0.5f) "%.1f°".format(bearing) else "N/A"

    val timeSinceUpdate: String
        get() = lastUpdateTime?.let { last ->
            val seconds = ChronoUnit.SECONDS.between(last, LocalDateTime.now())
            when {
                seconds < 5 -> "Just now"
                seconds < 60 -> "${seconds}s ago"
                seconds < 3600 -> "${seconds / 60}m ago"
                else -> "${seconds / 3600}h ago"
            }
        } ?: "Never"

    val fixQuality: FixQuality
        get() = when {
            !hasFix -> FixQuality.NO_FIX
            accuracy > 50 -> FixQuality.POOR
            accuracy > 20 -> FixQuality.FAIR
            accuracy > 10 -> FixQuality.GOOD
            else -> FixQuality.EXCELLENT
        }
}

enum class FixQuality(val description: String) {
    NO_FIX("No Fix"),
    POOR("Poor"),
    FAIR("Fair"),
    GOOD("Good"),
    EXCELLENT("Excellent")
}
