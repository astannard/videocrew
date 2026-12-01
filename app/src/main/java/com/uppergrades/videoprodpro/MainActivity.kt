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
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uppergrades.videoprodpro.ui.scenes.SceneListScreen
import com.uppergrades.videoprodpro.ui.scenes.ScenesViewModel
import com.uppergrades.videoprodpro.ui.takes.SceneTakesScreen
import com.uppergrades.videoprodpro.ui.teleprompter.TeleprompterScreen
import com.uppergrades.videoprodpro.ui.theme.VideoProdProTheme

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
            VideoProdProTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VideoProdProNavHost()
                }
            }
        }
    }
}

private object Routes {
    const val SCENES = "scenes"
    const val TAKES = "takes/{sceneId}"
    const val TELEPROMPTER = "teleprompter/{sceneId}"

    fun takes(sceneId: String) = "takes/$sceneId"
    fun teleprompter(sceneId: String) = "teleprompter/$sceneId"
}

@Composable
private fun VideoProdProNavHost() {
    val navController = rememberNavController()
    val scenesViewModel: ScenesViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Routes.SCENES,
    ) {
        composable(Routes.SCENES) {
            SceneListScreen(
                viewModel = scenesViewModel,
                onFilmScene = { sceneId ->
                    navController.navigate(Routes.teleprompter(sceneId))
                },
                onOpenSceneTakes = { sceneId ->
                    navController.navigate(Routes.takes(sceneId))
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
                onFilmScene = { id ->
                    navController.navigate(Routes.teleprompter(id))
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
                onOpenTakes = { id ->
                    navController.navigate(Routes.takes(id)) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
