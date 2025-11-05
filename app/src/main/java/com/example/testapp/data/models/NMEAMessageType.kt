package com.example.testapp.data.models

enum class NMEAMessageType(val description: String) {
    HDT("Heading - True"),
    GGA("GPS Fix Data"),
    RMC("Recommended Minimum");

    override fun toString(): String = "$name - $description"
}
