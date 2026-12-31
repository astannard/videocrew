package com.uppergrades.videoprodpro

import android.animation.ValueAnimator
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearCommandResult
import com.uppergrades.videoprodpro.ui.scenes.AiScriptStudioScreen
import com.uppergrades.videoprodpro.ui.scenes.AssembledVideoScreen
import com.uppergrades.videoprodpro.ui.scenes.AssemblyStudioScreen
import com.uppergrades.videoprodpro.ui.scenes.SceneAssemblyOverlayHost
import com.uppergrades.videoprodpro.ui.scenes.SceneAssemblyUiState
import com.uppergrades.videoprodpro.ui.scenes.SceneListScreen
import com.uppergrades.videoprodpro.ui.scenes.SceneShotsScreen
import com.uppergrades.videoprodpro.ui.scenes.ScenesViewModel
import com.uppergrades.videoprodpro.ui.settings.SettingsScreen
import com.uppergrades.videoprodpro.ui.takes.SceneTakesScreen
import com.uppergrades.videoprodpro.ui.teleprompter.TeleprompterScreen
import com.uppergrades.videoprodpro.ui.theme.ProdProTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finishLogoClapBeforeReveal()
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

    override fun onStart() {
        super.onStart()
        (application as VideoProdProApp).container.phoneWearSyncManager.setAppVisible(true)
    }

    override fun onStop() {
        (application as VideoProdProApp).container.phoneWearSyncManager.setAppVisible(false)
        super.onStop()
    }

    /**
     * Lets the launch logo finish its short clap, then fades to the app. The app loads underneath
     * meanwhile, so a slow start adds no extra wait. Skipped when the user has animations turned off.
     */
    private fun finishLogoClapBeforeReveal() {
        splashScreen.setOnExitAnimationListener { splashView ->
            val startedAt = splashView.iconAnimationStart?.toEpochMilli()
            val lengthMs = splashView.iconAnimationDuration?.toMillis() ?: 0L
            val remainingMs = if (startedAt == null || !ValueAnimator.areAnimatorsEnabled()) {
                0L
            } else {
                (startedAt + lengthMs - System.currentTimeMillis()).coerceIn(0L, LOGO_CLAP_MS)
            }
            splashView.animate()
                .alpha(0f)
                .setStartDelay(remainingMs)
                .setDuration(120L)
                .withEndAction { splashView.remove() }
                .start()
        }
    }

    private companion object {
        /** Matches drawable/splash_logo_animated.xml. */
        const val LOGO_CLAP_MS = 600L
    }
}

private object Routes {
    const val SCENES = "scenes"
    const val SCENE_SHOTS = "scene_shots/{sceneId}"
    const val SETTINGS = "settings"
    const val TAKES = "takes/{sceneId}"
    const val TELEPROMPTER = "teleprompter/{sceneId}"
    const val ASSEMBLY_STUDIO = "assembly_studio"
    const val ASSEMBLED_VIDEO = "assembled_video"
    const val AI_SCRIPT_STUDIO = "ai_script_studio"

    fun sceneShots(sceneId: String) = "scene_shots/$sceneId"
    fun takes(sceneId: String) = "takes/$sceneId"
    fun teleprompter(sceneId: String) = "teleprompter/$sceneId"
}

private const val NAV_ANIM_MS = 240
private const val MODAL_ANIM_MS = 260

@Composable
private fun VideoProdProNavHost() {
    val navController = rememberNavController()
    val scenesViewModel: ScenesViewModel = viewModel()
    val assemblyUiState by scenesViewModel.assemblyUiState.collectAsStateWithLifecycle()
    val isAssemblyMinimized by scenesViewModel.isAssemblyMinimized.collectAsStateWithLifecycle()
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

    fun navigateToAiStudio() {
        navController.navigate(Routes.AI_SCRIPT_STUDIO) {
            launchSingleTop = true
        }
    }

    // Single source of truth synchronizing assembly state with dedicated full-screen NavHost routes.
    LaunchedEffect(assemblyUiState, isAssemblyMinimized) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        when {
            assemblyUiState is SceneAssemblyUiState.Configuring -> {
                if (currentRoute != Routes.ASSEMBLY_STUDIO) {
                    navController.navigate(Routes.ASSEMBLY_STUDIO) {
                        when (currentRoute) {
                            Routes.ASSEMBLED_VIDEO -> popUpTo(Routes.ASSEMBLED_VIDEO) { inclusive = true }
                            Routes.TELEPROMPTER -> popUpTo(Routes.TELEPROMPTER) { inclusive = true }
                        }
                        launchSingleTop = true
                    }
                }
            }
            assemblyUiState is SceneAssemblyUiState.Completed && !isAssemblyMinimized -> {
                if (currentRoute != Routes.ASSEMBLED_VIDEO) {
                    navController.navigate(Routes.ASSEMBLED_VIDEO) {
                        if (currentRoute == Routes.ASSEMBLY_STUDIO) {
                            popUpTo(Routes.ASSEMBLY_STUDIO) { inclusive = true }
                        }
                        launchSingleTop = true
                    }
                }
            }
            else -> {
                if (currentRoute == Routes.ASSEMBLY_STUDIO || currentRoute == Routes.ASSEMBLED_VIDEO) {
                    navController.popBackStack()
                }
            }
        }
    }

    // Auto-open or switch scenes in the phone Teleprompter when commanded from Wear OS
    LaunchedEffect(phoneWearSyncManager) {
        phoneWearSyncManager.wearCommands.collect { incoming ->
            val command = incoming.command
            val allScenes = scenesViewModel.scenes.value
            if (allScenes.isEmpty()) {
                incoming.reply(WearCommandResult.BUSY)
                return@collect
            }

            // Deleting names its own shot and take, so it works on any screen, even mid-take.
            if (command is WearCommand.DiscardTake) {
                val takeExists = allScenes.any { scene ->
                    scene.id == command.sceneId && scene.takes.any { it.id == command.takeId }
                }
                if (takeExists) scenesViewModel.deleteTake(command.sceneId, command.takeId)
                incoming.reply(WearCommandResult.DONE)
                return@collect
            }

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
                        incoming.reply(WearCommandResult.DONE)
                    } else {
                        incoming.reply(WearCommandResult.DIFFERENT_SHOT)
                    }
                }
                WearCommand.NextScene -> {
                    val idx = allScenes.indexOfFirst { it.id == currentSceneId }
                    val nextIdx = if (idx >= 0) (idx + 1).coerceAtMost(allScenes.lastIndex) else 0
                    navigateToTeleprompter(allScenes[nextIdx].id)
                    incoming.reply(WearCommandResult.DONE)
                }
                WearCommand.PrevScene -> {
                    val idx = allScenes.indexOfFirst { it.id == currentSceneId }
                    val prevIdx = if (idx > 0) idx - 1 else 0
                    navigateToTeleprompter(allScenes[prevIdx].id)
                    incoming.reply(WearCommandResult.DONE)
                }
                WearCommand.RecordToggle,
                WearCommand.StartPreview,
                WearCommand.FlipCamera,
                -> {
                    // Open the shot the watch is showing, not whichever one the phone had last
                    val targetId = listOf(incoming.watchSceneId, currentSceneId)
                        .firstOrNull { id -> id != null && allScenes.any { it.id == id } }
                        ?: allScenes.first().id
                    navigateToTeleprompter(targetId)
                    incoming.reply(
                        if (command == WearCommand.StartPreview) {
                            WearCommandResult.DONE
                        } else {
                            WearCommandResult.CAMERA_OPENING
                        },
                    )
                }
                // Nothing is being filmed or reviewed on the other screens, so there's nothing to do
                else -> incoming.reply(WearCommandResult.DONE)
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SCENES,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { (it * 0.14f).toInt() },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(NAV_ANIM_MS))
        },
        exitTransition = {
            fadeOut(tween(NAV_ANIM_MS / 2))
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -(it * 0.10f).toInt() },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(NAV_ANIM_MS))
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { (it * 0.14f).toInt() },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(NAV_ANIM_MS))
        },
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
                onOpenAiStudio = ::navigateToAiStudio,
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
                onOpenAiStudio = ::navigateToAiStudio,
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
            )
        }

        composable(
            route = Routes.TELEPROMPTER,
            arguments = listOf(navArgument("sceneId") { type = NavType.StringType }),
            enterTransition = {
                slideInVertically(
                    initialOffsetY = { (it * 0.08f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeIn(tween(MODAL_ANIM_MS))
            },
            exitTransition = { fadeOut(tween(MODAL_ANIM_MS / 2)) },
            popEnterTransition = { fadeIn(tween(MODAL_ANIM_MS)) },
            popExitTransition = {
                slideOutVertically(
                    targetOffsetY = { (it * 0.08f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(MODAL_ANIM_MS))
            },
        ) { backStackEntry ->
            val sceneId = backStackEntry.arguments?.getString("sceneId") ?: return@composable
            TeleprompterScreen(
                sceneId = sceneId,
                onBack = { navController.popBackStack() },
                onOpenTakes = ::navigateToTakes,
                onAssembleScene = { targetSceneId ->
                    scenesViewModel.openAssemblyOptionsForSceneId(targetSceneId)
                },
            )
        }

        composable(
            route = Routes.ASSEMBLY_STUDIO,
            enterTransition = {
                slideInVertically(
                    initialOffsetY = { (it * 0.10f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeIn(tween(MODAL_ANIM_MS))
            },
            exitTransition = { fadeOut(tween(MODAL_ANIM_MS / 2)) },
            popEnterTransition = { fadeIn(tween(MODAL_ANIM_MS)) },
            popExitTransition = {
                slideOutVertically(
                    targetOffsetY = { (it * 0.10f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(MODAL_ANIM_MS))
            },
        ) {
            AssemblyStudioScreen(viewModel = scenesViewModel)
        }

        composable(
            route = Routes.ASSEMBLED_VIDEO,
            enterTransition = {
                slideInVertically(
                    initialOffsetY = { (it * 0.08f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeIn(tween(MODAL_ANIM_MS))
            },
            exitTransition = { fadeOut(tween(MODAL_ANIM_MS / 2)) },
            popEnterTransition = { fadeIn(tween(MODAL_ANIM_MS)) },
            popExitTransition = {
                slideOutVertically(
                    targetOffsetY = { (it * 0.08f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(MODAL_ANIM_MS))
            },
        ) {
            AssembledVideoScreen(viewModel = scenesViewModel)
        }

        composable(
            route = Routes.AI_SCRIPT_STUDIO,
            enterTransition = {
                slideInVertically(
                    initialOffsetY = { (it * 0.10f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeIn(tween(MODAL_ANIM_MS))
            },
            exitTransition = { fadeOut(tween(MODAL_ANIM_MS / 2)) },
            popEnterTransition = { fadeIn(tween(MODAL_ANIM_MS)) },
            popExitTransition = {
                slideOutVertically(
                    targetOffsetY = { (it * 0.10f).toInt() },
                    animationSpec = tween(MODAL_ANIM_MS, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(MODAL_ANIM_MS))
            },
        ) {
            AiScriptStudioScreen(
                viewModel = scenesViewModel,
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        popUpTo(Routes.AI_SCRIPT_STUDIO) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onClose = { navController.popBackStack() },
            )
        }
    }

    SceneAssemblyOverlayHost(viewModel = scenesViewModel)
}
