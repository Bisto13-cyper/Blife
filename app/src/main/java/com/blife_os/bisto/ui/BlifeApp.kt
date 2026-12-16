package com.blife_os.bisto.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.blife_os.bisto.ui.blocks.BlocksScreen
import com.blife_os.bisto.ui.search.SearchScreen
import com.blife_os.bisto.ui.task.TaskEditorScreen
import com.blife_os.bisto.ui.today.TodayScreen

object Routes {
    const val TODAY = "today"
    const val BLOCKS = "blocks"
    const val SEARCH = "search"
    const val TASK_EDITOR = "task/{taskId}"

    fun taskEditor(taskId: Long): String = "task/$taskId"
}

@Composable
fun BlifeApp() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.TODAY) {
        composable(Routes.TODAY) {
            TodayScreen(
                onAddTask = { navController.navigate(Routes.taskEditor(0L)) },
                onOpenTask = { id -> navController.navigate(Routes.taskEditor(id)) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenBlocks = { navController.navigate(Routes.BLOCKS) }
            )
        }
        composable(Routes.BLOCKS) {
            BlocksScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenTask = { id -> navController.navigate(Routes.taskEditor(id)) }
            )
        }
        composable(
            route = Routes.TASK_EDITOR,
            arguments = listOf(navArgument("taskId") { type = NavType.LongType })
        ) { entry ->
            TaskEditorScreen(
                taskId = entry.arguments?.getLong("taskId") ?: 0L,
                onDone = { navController.popBackStack() }
            )
        }
    }
}
