package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ProjectType
import com.example.ui.screens.BatchPhotoScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.AjmeriEditorTheme
import com.example.ui.viewmodel.BatchPhotoViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.PhotoEditorViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.VideoEditorViewModel

object AppRoutes {
    const val HOME = "home"
    const val VIDEO_EDITOR = "video_editor?projectId={projectId}&presetId={presetId}"
    const val PHOTO_EDITOR = "photo_editor?projectId={projectId}"
    const val BATCH_PHOTO = "batch_photo"
    const val SETTINGS = "settings"

    fun videoEditor(projectId: Long = 0L, presetId: String? = null): String {
        val presetQuery = presetId?.let { "&presetId=$it" } ?: ""
        return "video_editor?projectId=$projectId$presetQuery"
    }

    fun photoEditor(projectId: Long = 0L): String = "photo_editor?projectId=$projectId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AjmeriEditorTheme(darkTheme = false) {
                AjmeriEditorApp()
            }
        }
    }
}

@Composable
fun AjmeriEditorApp() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME,
    ) {
        composable(AppRoutes.HOME) {
            val vm: HomeViewModel = viewModel()
            HomeScreen(
                viewModel = vm,
                onNewVideo = { presetId ->
                    navController.navigate(AppRoutes.videoEditor(projectId = 0L, presetId = presetId))
                },
                onOpenPhotoEditor = {
                    navController.navigate(AppRoutes.photoEditor(projectId = 0L))
                },
                onOpenBatchPhoto = {
                    navController.navigate(AppRoutes.BATCH_PHOTO)
                },
                onOpenProject = { id, type ->
                    when (type) {
                        ProjectType.VIDEO -> navController.navigate(AppRoutes.videoEditor(projectId = id))
                        ProjectType.PHOTO -> navController.navigate(AppRoutes.photoEditor(projectId = id))
                    }
                },
                onOpenSettings = {
                    navController.navigate(AppRoutes.SETTINGS)
                },
            )
        }

        composable(
            route = AppRoutes.VIDEO_EDITOR,
            arguments = listOf(
                navArgument("projectId") {
                    type = NavType.LongType
                    defaultValue = 0L
                },
                navArgument("presetId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val vm: VideoEditorViewModel = viewModel()
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
            val presetId = backStackEntry.arguments?.getString("presetId")
            VideoEditorScreen(
                viewModel = vm,
                projectId = projectId,
                initialPresetId = presetId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = AppRoutes.PHOTO_EDITOR,
            arguments = listOf(
                navArgument("projectId") {
                    type = NavType.LongType
                    defaultValue = 0L
                },
            ),
        ) { backStackEntry ->
            val vm: PhotoEditorViewModel = viewModel()
            val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
            PhotoEditorScreen(
                viewModel = vm,
                projectId = projectId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(AppRoutes.BATCH_PHOTO) {
            val vm: BatchPhotoViewModel = viewModel()
            BatchPhotoScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
            )
        }

        composable(AppRoutes.SETTINGS) {
            val vm: SettingsViewModel = viewModel()
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
