package com.example.jarvis.audio

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SpeechToTextViewModel(application: Application) : AndroidViewModel(application) {
    private val sttManager = SpeechToTextManager(application)

    val sttState: StateFlow<SttState> = sttManager.state
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SttState.Idle
        )

    fun startListening() {
        sttManager.startListening()
    }

    fun stopListening() {
        sttManager.stopListening()
    }

    override fun onCleared() {
        super.onCleared()
        sttManager.destroy()
    }
}
