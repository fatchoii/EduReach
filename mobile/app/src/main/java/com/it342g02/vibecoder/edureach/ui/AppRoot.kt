package com.it342g02.vibecoder.edureach.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private val AUTH_ROUTES = setOf("login", "register")

@Composable
fun AppRoot() {
    val container = rememberContainer()
    val nav = rememberNavController()
    val session by container.session.state.collectAsStateWithLifecycle()
    val start = remember { if (container.session.state.value != null) "home" else "login" }

    // Signing in, signing out, or an expired token (401) all just change the session; the screen follows.
    LaunchedEffect(session) {
        val route = nav.currentBackStackEntry?.destination?.route
        if (session != null && route in AUTH_ROUTES) {
            nav.navigate("home") { popUpTo(0) }
        } else if (session == null && route != null && route !in AUTH_ROUTES) {
            nav.navigate("login") { popUpTo(0) }
        }
    }

    NavHost(navController = nav, startDestination = start) {
        composable("login") { LoginScreen(onRegister = { nav.navigate("register") }) }
        composable("register") { RegisterScreen(onLogin = { nav.popBackStack() }) }
        composable("home") {
            HomeScreen(
                onOpenCourse = { nav.navigate("course/$it") },
                onSync = { nav.navigate("sync") },
                onNotifications = { nav.navigate("notifications") },
            )
        }
        composable("course/{courseId}", listOf(navArgument("courseId") { type = NavType.LongType })) { entry ->
            val courseId = entry.arguments!!.getLong("courseId")
            CourseScreen(
                courseId = courseId,
                onBack = { nav.popBackStack() },
                onLesson = { nav.navigate("lesson/$courseId/$it") },
                onQuiz = { nav.navigate("quiz/$courseId/$it") },
            )
        }
        composable(
            "lesson/{courseId}/{lessonId}",
            listOf(navArgument("courseId") { type = NavType.LongType }, navArgument("lessonId") { type = NavType.LongType }),
        ) { entry ->
            LessonScreen(
                courseId = entry.arguments!!.getLong("courseId"),
                lessonId = entry.arguments!!.getLong("lessonId"),
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            "quiz/{courseId}/{assessmentId}",
            listOf(navArgument("courseId") { type = NavType.LongType }, navArgument("assessmentId") { type = NavType.LongType }),
        ) { entry ->
            QuizScreen(
                courseId = entry.arguments!!.getLong("courseId"),
                assessmentId = entry.arguments!!.getLong("assessmentId"),
                onBack = { nav.popBackStack() },
            )
        }
        composable("sync") { SyncScreen(onBack = { nav.popBackStack() }) }
        composable("notifications") { NotificationsScreen(onBack = { nav.popBackStack() }) }
    }
}
