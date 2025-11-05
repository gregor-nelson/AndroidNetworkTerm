package com.example.testapp.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class TransmitterViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TransmitterViewModel::class.java)) {
            return TransmitterViewModel(context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
