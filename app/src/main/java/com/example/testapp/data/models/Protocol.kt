package com.example.testapp.data.models

enum class Protocol {
    UDP,
    TCP,
    SERIAL;

    override fun toString(): String = name
}
