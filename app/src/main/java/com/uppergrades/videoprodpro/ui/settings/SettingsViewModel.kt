package com.uppergrades.videoprodpro.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = (application as VideoProdProApp).container.preferencesRepository

    val settings: StateFlow<TeleprompterSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeleprompterSettings(),
    )

    fun updateTargetWordsPerMinute(wpm: Int) {
        viewModelScope.launch {
            preferencesRepository.updateTargetWordsPerMinute(wpm)
        }
    }

    fun updateTargetSecondsPerCut(seconds: Float) {
        viewModelScope.launch {
            preferencesRepository.updateTargetSecondsPerCut(seconds)
        }
    }

    fun updateSyncScrollToWpm(sync: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateSyncScrollToWpm(sync)
        }
    }

    fun updateAutoStopOnSilence(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAutoStopOnSilence(enabled)
        }
    }

    fun updateSilenceStopSeconds(seconds: Float) {
        viewModelScope.launch {
            preferencesRepository.updateSilenceStopSeconds(seconds)
        }
    }

    fun updateCountdownSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.updateCountdownSeconds(seconds)
        }
    }

    fun updateDirectionDisplaySeconds(seconds: Float) {
        viewModelScope.launch {
            preferencesRepository.updateDirectionDisplaySeconds(seconds)
        }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch {
            preferencesRepository.updateFontSize(sizeSp)
        }
    }

    fun updateOverlayOpacity(opacity: Float) {
        viewModelScope.launch {
            preferencesRepository.updateOverlayOpacity(opacity)
        }
    }

    fun updateMirrorFrontRecording(mirror: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateMirrorFrontRecording(mirror)
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            preferencesRepository.resetToDefaults()
        }
    }
}
