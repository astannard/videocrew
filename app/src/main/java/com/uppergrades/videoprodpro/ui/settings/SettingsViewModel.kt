package com.uppergrades.videoprodpro.ui.settings

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer
import com.uppergrades.videoprodpro.billing.ReviewCodeResult
import com.uppergrades.videoprodpro.data.BuiltInScriptVoices
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiScriptService
import com.uppergrades.videoprodpro.domain.NanoDownloadState
import com.uppergrades.videoprodpro.domain.NanoModelAvailability
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as VideoProdProApp).container
    private val preferencesRepository = container.preferencesRepository
    private val voiceRepository = container.voiceRepository
    private val playBillingManager = container.playBillingManager
    private val analytics = container.proTrialAnalytics
    private val aiScriptService = AiScriptService(container.managedAiTransport)

    val billingState: StateFlow<BillingUiState> = playBillingManager.uiState
    val scriptVoices: StateFlow<List<ScriptVoice>> = voiceRepository.voices

    val settings: StateFlow<TeleprompterSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeleprompterSettings(),
    )

    private val _nanoAvailability = MutableStateFlow(NanoModelAvailability.UNKNOWN)
    val nanoAvailability: StateFlow<NanoModelAvailability> = _nanoAvailability.asStateFlow()

    private val _nanoDownloadState = MutableStateFlow<NanoDownloadState>(NanoDownloadState.Idle)
    val nanoDownloadState: StateFlow<NanoDownloadState> = _nanoDownloadState.asStateFlow()

    private var nanoDownloadJob: Job? = null

    init {
        refreshNanoStatus()
    }

    fun logPaywallShown(source: PaywallSource = PaywallSource.SETTINGS) {
        playBillingManager.setLastPaywallSource(source)
        analytics.logPaywallShown(source)
    }

    fun launchPurchase(activity: Activity, offer: PlanOffer) {
        playBillingManager.setLastPaywallSource(PaywallSource.SETTINGS)
        analytics.logUpgradeStarted(offer.productId, PaywallSource.SETTINGS)
        playBillingManager.launchPurchase(activity, offer)
    }

    fun restorePurchases() {
        playBillingManager.restorePurchases()
    }

    fun redeemReviewCode(code: String, onResult: (ReviewCodeResult) -> Unit) {
        viewModelScope.launch {
            onResult(playBillingManager.redeemReviewCode(code))
        }
    }

    fun clearBillingMessages() {
        playBillingManager.clearTransientMessages()
    }

    fun refreshNanoStatus() {
        viewModelScope.launch {
            _nanoAvailability.value = NanoModelAvailability.UNKNOWN
            _nanoAvailability.value = aiScriptService.checkNanoAvailability()
        }
    }

    fun downloadNanoModel() {
        if (nanoDownloadJob?.isActive == true) return
        nanoDownloadJob = viewModelScope.launch {
            _nanoAvailability.value = NanoModelAvailability.DOWNLOADING
            aiScriptService.downloadNanoModel().collect { state ->
                _nanoDownloadState.value = state
                when (state) {
                    is NanoDownloadState.Completed -> {
                        _nanoAvailability.value = aiScriptService.checkNanoAvailability()
                    }
                    is NanoDownloadState.Error -> {
                        _nanoAvailability.value = aiScriptService.checkNanoAvailability()
                    }
                    else -> Unit
                }
            }
        }
    }

    fun updateAiEngineMode(mode: String) {
        viewModelScope.launch {
            preferencesRepository.updateAiEngineMode(mode)
        }
    }

    fun updateGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.updateGeminiApiKey(apiKey)
            if (apiKey.trim().isNotBlank() &&
                settings.value.aiEngineMode == TeleprompterSettings.AI_ENGINE_ON_DEVICE &&
                _nanoAvailability.value == NanoModelAvailability.UNAVAILABLE
            ) {
                preferencesRepository.updateAiEngineMode(TeleprompterSettings.AI_ENGINE_AUTO)
            }
        }
    }

    fun updateGeminiModelName(modelName: String) {
        viewModelScope.launch {
            preferencesRepository.updateGeminiModelName(modelName)
        }
    }

    fun updateManagedAiEndpointUrl(url: String) {
        viewModelScope.launch {
            preferencesRepository.updateManagedAiEndpointUrl(url)
        }
    }

    fun updateDefaultScriptVoiceId(voiceId: String) {
        viewModelScope.launch {
            preferencesRepository.updateDefaultScriptVoiceId(voiceId)
        }
    }

    fun saveScriptVoice(voice: ScriptVoice, setAsDefault: Boolean = false) {
        viewModelScope.launch {
            val saved = voiceRepository.saveVoice(voice)
            if (setAsDefault) {
                preferencesRepository.updateDefaultScriptVoiceId(saved.id)
            }
        }
    }

    fun resetBuiltInScriptVoice(voiceId: String) {
        viewModelScope.launch {
            voiceRepository.resetBuiltInVoice(voiceId)
        }
    }

    fun deleteCustomScriptVoice(voiceId: String) {
        viewModelScope.launch {
            voiceRepository.deleteCustomVoice(voiceId)
            if (settings.value.defaultScriptVoiceId == voiceId) {
                preferencesRepository.updateDefaultScriptVoiceId(BuiltInScriptVoices.DEFAULT_ID)
            }
        }
    }

    fun duplicateScriptVoice(voiceId: String) {
        viewModelScope.launch {
            voiceRepository.duplicateVoice(voiceId)
        }
    }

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

    fun updateDriveFolderName(folderName: String) {
        viewModelScope.launch {
            preferencesRepository.updateDriveFolderName(folderName)
        }
    }

    fun disconnectGoogleDrive() {
        viewModelScope.launch {
            preferencesRepository.clearDriveConnection()
        }
    }

    fun updateDebugProPreviewEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateDebugProPreviewEnabled(enabled)
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            preferencesRepository.resetToDefaults()
        }
    }

    override fun onCleared() {
        nanoDownloadJob?.cancel()
        aiScriptService.close()
        super.onCleared()
    }
}
