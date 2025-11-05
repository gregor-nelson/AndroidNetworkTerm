package com.example.testapp.utils

object HexDumper {
    /**
     * Generate a hex dump of byte array
     * Format similar to `hexdump -C` output:
     * 00000000  24 48 45 48 44 54 2c 32  34 35 2e 33 2c 54 2a 33  |$HEHDT,245.3,T*3|
     */
    fun generate(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""

        val sb = StringBuilder()
        var offset = 0

        while (offset < bytes.size) {
            // Offset column
            sb.append("%08x  ".format(offset))

            // Hex bytes (16 per line, split into two groups of 8)
            val lineBytes = bytes.drop(offset).take(16)

            lineBytes.forEachIndexed { index, byte ->
                sb.append("%02x ".format(byte.toInt() and 0xFF))
                if (index == 7) sb.append(" ")
            }

            // Pad if less than 16 bytes
            val padding = 16 - lineBytes.size
            repeat(padding) {
                sb.append("   ")
                if (it == 7) sb.append(" ")
            }

            // ASCII representation
            sb.append(" |")
            lineBytes.forEach { byte ->
                val char = byte.toInt().toChar()
                sb.append(if (char.isLetterOrDigit() || char in " !\"#\$%&'()*+,-./:;<=>?@[\\]^_`{|}~") char else '.')
            }
            sb.append("|\n")

            offset += 16
        }

        return sb.toString()
    }

    /**
     * Decode bytes to ASCII string, replacing non-printable characters
     */
    fun decodeToAscii(bytes: ByteArray): List<String> {
        val decoded = bytes.toString(Charsets.UTF_8)
        return decoded.split("\r\n", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
