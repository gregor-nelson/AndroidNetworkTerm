package com.example.testapp.utils

import com.example.testapp.data.models.NMEAMessageType
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object NMEAUtils {
    /**
     * Calculate NMEA checksum (XOR of all characters between $ and *)
     */
    fun calculateChecksum(sentence: String): String {
        var checksum = 0
        for (char in sentence) {
            checksum = checksum xor char.code
        }
        return checksum.toString(16).uppercase().padStart(2, '0')
    }

    /**
     * Validate NMEA sentence checksum
     */
    fun validateChecksum(nmea: String): Boolean {
        if (!nmea.startsWith("$") || !nmea.contains("*")) return false

        val parts = nmea.substring(1).split("*")
        if (parts.size != 2) return false

        val sentence = parts[0]
        val providedChecksum = parts[1].take(2).uppercase()
        val calculatedChecksum = calculateChecksum(sentence)

        return providedChecksum == calculatedChecksum
    }

    /**
     * Generate HDT (Heading True) NMEA sentence
     * Format: $HEHDT,heading,T*checksum
     */
    fun generateHDT(heading: Float): String {
        val sentence = "HEHDT,%.1f,T".format(heading)
        val checksum = calculateChecksum(sentence)
        return "$${sentence}*${checksum}\r\n"
    }

    /**
     * Generate GGA (GPS Fix Data) NMEA sentence
     * Format: $GPGGA,time,lat,N/S,lon,E/W,quality,numSV,hdop,alt,M,geoidSep,M,,*checksum
     */
    fun generateGGA(
        latitude: Double,
        longitude: Double,
        altitude: Double = 0.0,
        time: LocalDateTime = LocalDateTime.now()
    ): String {
        val timeStr = time.format(DateTimeFormatter.ofPattern("HHmmss.SSS"))
        val lat = formatLatitude(latitude)
        val lon = formatLongitude(longitude)

        val sentence = "GPGGA,$timeStr,$lat,${if (latitude >= 0) "N" else "S"}," +
                "$lon,${if (longitude >= 0) "E" else "W"},1,08,1.0,${altitude.toInt()}.0,M,0.0,M,,"
        val checksum = calculateChecksum(sentence)
        return "$${sentence}*${checksum}\r\n"
    }

    /**
     * Generate RMC (Recommended Minimum) NMEA sentence
     * Format: $GPRMC,time,status,lat,N/S,lon,E/W,speed,track,date,,,mode*checksum
     */
    fun generateRMC(
        latitude: Double,
        longitude: Double,
        speed: Float = 0.0f,
        track: Float = 0.0f,
        time: LocalDateTime = LocalDateTime.now()
    ): String {
        val timeStr = time.format(DateTimeFormatter.ofPattern("HHmmss.SSS"))
        val dateStr = time.format(DateTimeFormatter.ofPattern("ddMMyy"))
        val lat = formatLatitude(latitude)
        val lon = formatLongitude(longitude)

        val sentence = "GPRMC,$timeStr,A,$lat,${if (latitude >= 0) "N" else "S"}," +
                "$lon,${if (longitude >= 0) "E" else "W"},%.1f,%.1f,$dateStr,,,A".format(speed, track)
        val checksum = calculateChecksum(sentence)
        return "$${sentence}*${checksum}\r\n"
    }

    /**
     * Format latitude to NMEA format (ddmm.mmmm)
     */
    private fun formatLatitude(latitude: Double): String {
        val absLat = kotlin.math.abs(latitude)
        val degrees = absLat.toInt()
        val minutes = (absLat - degrees) * 60
        return "%02d%07.4f".format(degrees, minutes)
    }

    /**
     * Format longitude to NMEA format (dddmm.mmmm)
     */
    private fun formatLongitude(longitude: Double): String {
        val absLon = kotlin.math.abs(longitude)
        val degrees = absLon.toInt()
        val minutes = (absLon - degrees) * 60
        return "%03d%07.4f".format(degrees, minutes)
    }

    /**
     * Generate NMEA message based on type
     */
    fun generateMessage(
        type: NMEAMessageType,
        heading: Float = 0.0f,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        altitude: Double = 0.0,
        speed: Float = 0.0f,
        track: Float = 0.0f
    ): String {
        return when (type) {
            NMEAMessageType.HDT -> generateHDT(heading)
            NMEAMessageType.GGA -> generateGGA(latitude, longitude, altitude)
            NMEAMessageType.RMC -> generateRMC(latitude, longitude, speed, track)
        }
    }
}
