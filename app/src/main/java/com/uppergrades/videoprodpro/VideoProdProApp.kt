package com.uppergrades.videoprodpro

import android.app.Application
import com.uppergrades.videoprodpro.analytics.FirebaseProTrialAnalytics
import com.uppergrades.videoprodpro.analytics.ProTrialAnalytics
import com.uppergrades.videoprodpro.billing.EntitlementRepository
import com.uppergrades.videoprodpro.billing.PlayBillingManager
import com.uppergrades.videoprodpro.camera.SceneVideoAssembler
import com.uppergrades.videoprodpro.data.IntroRepository
import com.uppergrades.videoprodpro.data.MusicRepository
import com.uppergrades.videoprodpro.data.OutroRepository
import com.uppergrades.videoprodpro.data.PreferencesRepository
import com.uppergrades.videoprodpro.data.SceneRepository
import com.uppergrades.videoprodpro.data.TakeStorageManager
import com.uppergrades.videoprodpro.data.TransitionCatalog
import com.uppergrades.videoprodpro.data.VoiceRepository
import com.uppergrades.videoprodpro.domain.FirebaseManagedAiAuthProvider
import com.uppergrades.videoprodpro.domain.HttpManagedAiTransport
import com.uppergrades.videoprodpro.domain.ManagedAiTransport
import com.uppergrades.videoprodpro.wear.PhoneWearSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val sceneRepository = SceneRepository(application)
    val introRepository = IntroRepository(application)
    val outroRepository = OutroRepository(application)
    val musicRepository = MusicRepository(application)
    val voiceRepository = VoiceRepository(application)
    val preferencesRepository = PreferencesRepository(application)
    val proTrialAnalytics: ProTrialAnalytics = FirebaseProTrialAnalytics(application)
    val entitlementRepository = EntitlementRepository(application)
    val playBillingManager = PlayBillingManager(application, entitlementRepository, proTrialAnalytics)
    val managedAiAuthProvider = FirebaseManagedAiAuthProvider(application)
    val managedAiTransport: ManagedAiTransport = HttpManagedAiTransport(managedAiAuthProvider)
    val takeStorageManager = TakeStorageManager(application)
    val sceneVideoAssembler = SceneVideoAssembler(application)
    val phoneWearSyncManager = PhoneWearSyncManager(application)
    val transitionCatalog: TransitionCatalog by lazy {
        TransitionCatalog.loadFromAssets(application)
    }
}

class VideoProdProApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.phoneWearSyncManager.start()
        container.playBillingManager.start()
        appScope.launch {
            container.entitlementRepository.ensureInstallId()
        }
        appScope.launch {
            container.sceneRepository.load()
        }
        appScope.launch {
            container.introRepository.load()
        }
        appScope.launch {
            container.outroRepository.load()
        }
        appScope.launch {
            container.musicRepository.load()
        }
        appScope.launch {
            container.voiceRepository.load()
        }
        appScope.launch {
            container.sceneRepository.scenes.collect { scenes ->
                container.phoneWearSyncManager.syncScenes(scenes)
            }
        }
    }
}
