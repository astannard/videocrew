package com.uppergrades.videoprodpro

import android.app.Application
import com.uppergrades.videoprodpro.data.PreferencesRepository
import com.uppergrades.videoprodpro.data.SceneRepository
import com.uppergrades.videoprodpro.data.TakeStorageManager
import com.uppergrades.videoprodpro.wear.PhoneWearSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val sceneRepository = SceneRepository(application)
    val preferencesRepository = PreferencesRepository(application)
    val takeStorageManager = TakeStorageManager(application)
    val phoneWearSyncManager = PhoneWearSyncManager(application)
}

class VideoProdProApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.phoneWearSyncManager.start()
        appScope.launch {
            container.sceneRepository.load()
        }
        appScope.launch {
            container.sceneRepository.scenes.collect { scenes ->
                container.phoneWearSyncManager.syncScenes(scenes)
            }
        }
    }
}
