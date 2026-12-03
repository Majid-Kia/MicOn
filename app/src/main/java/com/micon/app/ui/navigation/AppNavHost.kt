package com.micon.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.micon.app.AppContainer
import com.micon.app.ui.home.HomeScreen
import com.micon.app.ui.lesson.LessonScreen
import com.micon.app.ui.settings.SettingsScreen

private const val HOME = "home"
private const val LESSON = "lesson/{courseId}/{lessonId}"
private const val SETTINGS = "settings"

/**
 * Navigation Compose: each screen has a route (a text address). The
 * NavController moves between routes and keeps the back stack, so the
 * phone's Back button returns from a lesson or the settings to the home
 * screen.
 */
@Composable
fun AppNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = HOME) {
        composable(HOME) {
            HomeScreen(
                container = container,
                onOpenLesson = { courseId, lessonId ->
                    navController.navigate("lesson/$courseId/$lessonId") { launchSingleTop = true }
                },
                onOpenSettings = { navController.navigate(SETTINGS) { launchSingleTop = true } },
            )
        }
        composable(LESSON) { entry ->
            LessonScreen(
                container = container,
                courseId = entry.arguments?.getString("courseId").orEmpty(),
                lessonId = entry.arguments?.getString("lessonId").orEmpty(),
                onClose = { navController.popBackStack(HOME, inclusive = false) },
            )
        }
        composable(SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = { navController.popBackStack(HOME, inclusive = false) },
            )
        }
    }
}
