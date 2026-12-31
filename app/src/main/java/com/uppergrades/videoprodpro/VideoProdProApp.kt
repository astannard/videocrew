package com.uppergrades.videoprodpro

import android.app.Application
import com.uppergrades.videoprodpro.analytics.FirebaseProTrialAnalytics
import com.uppergrades.videoprodpro.analytics.ProTrialAnalytics
import com.uppergrades.videoprodpro.billing.EntitlementRepository
import com.uppergrades.videoprodpro.billing.HttpPurchaseServerVerifier
import com.uppergrades.videoprodpro.billing.PlayBillingManager
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.camera.SceneVideoAssembler
import com.uppergrades.videoprodpro.camera.VideoAssemblyCoordinator
import com.uppergrades.videoprodpro.data.IntroRepository
import com.uppergrades.videoprodpro.data.MusicRepository
import com.uppergrades.videoprodpro.data.OutroRepository
import com.uppergrades.videoprodpro.data.PreferencesRepository
import com.uppergrades.videoprodpro.data.ProjectRepository
import com.uppergrades.videoprodpro.data.SceneRepository
import com.uppergrades.videoprodpro.data.TakeStorageManager
import com.uppergrades.videoprodpro.data.TransitionCatalog
import com.uppergrades.videoprodpro.data.VideoProject
import com.uppergrades.videoprodpro.data.VoiceRepository
import com.uppergrades.videoprodpro.domain.FirebaseManagedAiAuthProvider
import com.uppergrades.videoprodpro.domain.GoogleDriveAuthProvider
import com.uppergrades.videoprodpro.domain.GoogleDriveClient
import com.uppergrades.videoprodpro.domain.GoogleDriveScriptImporter
import com.uppergrades.videoprodpro.domain.HttpGoogleDriveClient
import com.uppergrades.videoprodpro.domain.HttpManagedAiTransport
import com.uppergrades.videoprodpro.domain.ManagedAiTransport
import com.uppergrades.videoprodpro.domain.PlayServicesGoogleDriveAuthManager
import com.uppergrades.videoprodpro.wear.PhoneWearSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val projectRepository = ProjectRepository(application)
    val sceneRepository = SceneRepository(application)
    val introRepository = IntroRepository(application)
    val outroRepository = OutroRepository(application)
    val musicRepository = MusicRepository(application)
    val voiceRepository = VoiceRepository(application)
    val preferencesRepository = PreferencesRepository(application)
    val proTrialAnalytics: ProTrialAnalytics = FirebaseProTrialAnalytics(application)
    val entitlementRepository = EntitlementRepository(application)
    val managedAiAuthProvider = FirebaseManagedAiAuthProvider(application)
    val playBillingManager = PlayBillingManager(
        application,
        entitlementRepository,
        proTrialAnalytics,
        serverVerifier = HttpPurchaseServerVerifier(managedAiAuthProvider) {
            HttpManagedAiTransport.resolveEndpointUrl(
                preferencesRepository.settings.first().managedAiEndpointUrl,
            )
        },
    )
    val managedAiTransport: ManagedAiTransport = HttpManagedAiTransport(managedAiAuthProvider)
    val takeStorageManager = TakeStorageManager(application)
    val sceneVideoAssembler = SceneVideoAssembler(application)
    val videoAssemblyCoordinator = VideoAssemblyCoordinator(
        application = application,
        sceneVideoAssembler = sceneVideoAssembler,
        sceneRepository = sceneRepository,
        preferencesRepository = preferencesRepository,
    )
    val phoneWearSyncManager = PhoneWearSyncManager(application)
    val transitionCatalog: TransitionCatalog by lazy {
        TransitionCatalog.loadFromAssets(application)
    }
    val googleDriveAuthProvider: GoogleDriveAuthProvider =
        PlayServicesGoogleDriveAuthManager(application)
    val googleDriveClient: GoogleDriveClient = HttpGoogleDriveClient()
    val googleDriveScriptImporter: GoogleDriveScriptImporter by lazy {
        GoogleDriveScriptImporter(googleDriveClient, transitionCatalog)
    }
}

class VideoProdProApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        com.uppergrades.videoprodpro.domain.HookTitleFontAssets.init(this)
        container = AppContainer(this)
        container.phoneWearSyncManager.start()
        container.playBillingManager.start()
        appScope.launch {
            container.entitlementRepository.ensureInstallId()
        }
        appScope.launch {
            container.projectRepository.load()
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
            combine(
                container.sceneRepository.scenes,
                container.preferencesRepository.settings,
                container.playBillingManager.uiState,
            ) { scenes, settings, billing ->
                val canUseProjects = ProTrialPolicy.canAccessProjects(
                    entitlement = billing.entitlement,
                    settings = settings,
                    isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
                )
                val targetProjectId = if (canUseProjects) {
                    settings.activeProjectId
                } else {
                    VideoProject.DEFAULT_PROJECT_ID
                }
                // Same list as the phone's home screen, which hides archived scenes
                scenes.filter { it.resolvedProjectId == targetProjectId && it.archivedAtEpochMs == null }
            }.collect { activeProjectScenes ->
                container.phoneWearSyncManager.syncScenes(activeProjectScenes)
            }
        }
    }
}
