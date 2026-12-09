package com.uppergrades.videoprodpro

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.ui.scenes.SceneListScreen
import com.uppergrades.videoprodpro.ui.scenes.SceneShotsScreen
import com.uppergrades.videoprodpro.ui.scenes.ScenesViewModel
import com.uppergrades.videoprodpro.ui.script.SceneScriptScreen
import com.uppergrades.videoprodpro.ui.settings.SettingsScreen
import com.uppergrades.videoprodpro.ui.takes.SceneTakesScreen
import com.uppergrades.videoprodpro.ui.teleprompter.TeleprompterScreen
import com.uppergrades.videoprodpro.ui.theme.ProdProTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Default to vertical (portrait); TeleprompterScreen enables landscape switching too
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ProdProTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VideoProdProNavHost()
                }
            }
        }
    }
}

private object Routes {
    const val SCENES = "scenes"
    const val SCENE_SHOTS = "scene_shots/{sceneId}"
    const val SETTINGS = "settings"
    const val TAKES = "takes/{sceneId}"
    const val TELEPROMPTER = "teleprompter/{sceneId}"
    const val SCRIPT_SCENE = "script/{sceneId}"
    const val SCRIPT_ALL = "script_all"

    fun sceneShots(sceneId: String) = "scene_shots/$sceneId"
    fun takes(sceneId: String) = "takes/$sceneId"
    fun teleprompter(sceneId: String) = "teleprompter/$sceneId"
    fun script(sceneId: String) = "script/$sceneId"
}

@Composable
private fun VideoProdProNavHost() {
    val navController = rememberNavController()
    val scenesViewModel: ScenesViewModel = viewModel()
    val context = LocalContext.current
    val phoneWearSyncManager = remember(context) {
        (context.applicationContext as VideoProdProApp).container.phoneWearSyncManager
    }

    // Keep at most ONE active filming/review leaf (Teleprompter OR Takes) above the
    // scene/shots/script hub so retakes and Next Shot hops never pile up on the back stack.
    fun activeSessionPopTargetId(): Int? {
        val teleprompterEntry = runCatching {
            navController.getBackStackEntry(Routes.TELEPROMPTER)
        }.getOrNull()
        if (teleprompterEntry != null) return teleprompterEntry.destination.id

        val takesEntry = runCatching {
            navController.getBackStackEntry(Routes.TAKES)
        }.getOrNull()
        return takesEntry?.destination?.id
    }

    fun navigateToTeleprompter(targetId: String) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        val currentSceneId = navController.currentBackStackEntry?.arguments?.getString("sceneId")
        if (currentRoute == Routes.TELEPROMPTER && currentSceneId == targetId) return

        val popTargetId = activeSessionPopTargetId()
        navController.navigate(Routes.teleprompter(targetId)) {
            if (popTargetId != null) {
                popUpTo(popTargetId) { inclusive = true }
            }
            launchSingleTop = true
        }
    }

    fun navigateToTakes(targetId: String) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        val currentSceneId = navController.currentBackStackEntry?.arguments?.getString("sceneId")
        if (currentRoute == Routes.TAKES && currentSceneId == targetId) return

        val popTargetId = activeSessionPopTargetId()
        navController.navigate(Routes.takes(targetId)) {
            if (popTargetId != null) {
                popUpTo(popTargetId) { inclusive = true }
            }
            launchSingleTop = true
        }
    }

    // Auto-open or switch scenes in the phone Teleprompter when commanded from Wear OS
    LaunchedEffect(phoneWearSyncManager) {
        phoneWearSyncManager.wearCommands.collect { command ->
            val allScenes = scenesViewModel.scenes.value
            if (allScenes.isEmpty()) return@collect

            val currentRoute = navController.currentBackStackEntry?.destination?.route
            val currentSceneId = navController.currentBackStackEntry
                ?.arguments
                ?.getString("sceneId")
                ?: phoneWearSyncManager.currentActiveSceneId()

            // When already inside TeleprompterScreen, TeleprompterScreen handles SelectScene /
            // NextScene / PrevScene in-place so the CameraX viewfinder never restarts or freezes.
            if (currentRoute == Routes.TELEPROMPTER) return@collect

            when (command) {
                is WearCommand.SelectScene -> {
                    if (allScenes.any { it.id == command.sceneId }) {
                        navigateToTeleprompter(command.sceneId)
                    }
                }
                WearCommand.NextScene -> {
                    val idx = allScenes.indexOfFirst { it.id == currentSceneId }
                    val nextIdx = if (idx >= 0) (idx + 1).coerceAtMost(allScenes.lastIndex) else 0
                    navigateToTeleprompter(allScenes[nextIdx].id)
                }
                WearCommand.PrevScene -> {
                    val idx = allScenes.indexOfFirst { it.id == currentSceneId }
                    val prevIdx = if (idx > 0) idx - 1 else 0
                    navigateToTeleprompter(allScenes[prevIdx].id)
                }
                WearCommand.RecordToggle,
                WearCommand.StartPreview,
                WearCommand.FlipCamera,
                -> {
                    val targetId = currentSceneId?.takeIf { id -> allScenes.any { it.id == id } }
                        ?: allScenes.first().id
                    navigateToTeleprompter(targetId)
                }
                else -> Unit
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SCENES,
    ) {
        composable(Routes.SCENES) {
            SceneListScreen(
                viewModel = scenesViewModel,
                onFilmScene = ::navigateToTeleprompter,
                onOpenSceneTakes = ::navigateToTakes,
                onOpenMultiShotScene = { firstShotId ->
                    navController.navigate(Routes.sceneShots(firstShotId)) {
                        launchSingleTop = true
                    }
                },
                onOpenSceneScript = { sceneId ->
                    navController.navigate(Routes.script(sceneId)) {
                        launchSingleTop = true
                    }
                },
                onOpenAllScripts = {
                    navController.navigate(Routes.SCRIPT_ALL) {
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Routes.SCENE_SHOTS,
            arguments = listOf(navArgument("sceneId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val firstShotId = backStackEntry.arguments?.getString("sceneId") ?: return@composable
            SceneShotsScreen(
                firstShotId = firstShotId,
                viewModel = scenesViewModel,
                onBack = { navController.popBackStack() },
                onFilmScene = ::navigateToTeleprompter,
                onOpenSceneTakes = ::navigateToTakes,
                onOpenSceneScript = { id ->
                    navController.navigate(Routes.script(id)) {
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SCRIPT_ALL) {
            SceneScriptScreen(
                focusSceneId = null,
                viewModel = scenesViewModel,
                onBack = { navController.popBackStack() },
                onFilmScene = ::navigateToTeleprompter,
                onOpenSceneTakes = ::navigateToTakes,
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Routes.SCRIPT_SCENE,
            arguments = listOf(navArgument("sceneId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val sceneId = backStackEntry.arguments?.getString("sceneId") ?: return@composable
            SceneScriptScreen(
                focusSceneId = sceneId,
                viewModel = scenesViewModel,
                onBack = { navController.popBackStack() },
                onFilmScene = ::navigateToTeleprompter,
                onOpenSceneTakes = ::navigateToTakes,
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Routes.TAKES,
            arguments = listOf(navArgument("sceneId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val sceneId = backStackEntry.arguments?.getString("sceneId") ?: return@composable
            SceneTakesScreen(
                sceneId = sceneId,
                viewModel = scenesViewModel,
                onBack = { navController.popBackStack() },
                onFilmScene = ::navigateToTeleprompter,
                onFilmNextScene = ::navigateToTeleprompter,
                onOpenSceneScript = { id ->
                    navController.navigate(Routes.script(id)) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = Routes.TELEPROMPTER,
            arguments = listOf(navArgument("sceneId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val sceneId = backStackEntry.arguments?.getString("sceneId") ?: return@composable
            TeleprompterScreen(
                sceneId = sceneId,
                onBack = { navController.popBackStack() },
                onOpenTakes = ::navigateToTakes,
            )
        }
    }
}
