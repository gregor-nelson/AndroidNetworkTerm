package com.example.testapp.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class ListenerViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ListenerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ListenerViewModel(context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
