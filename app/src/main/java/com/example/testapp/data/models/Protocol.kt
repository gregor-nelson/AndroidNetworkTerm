package com.example.testapp.data.models

enum class Protocol {
    UDP,
    TCP;

    override fun toString(): String = name
}
