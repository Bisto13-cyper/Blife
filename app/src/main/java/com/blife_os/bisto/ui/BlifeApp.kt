package com.blife_os.bisto.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.blife_os.bisto.ui.blocks.BlocksScreen
import com.blife_os.bisto.ui.habits.HabitsScreen
import com.blife_os.bisto.ui.review.ReviewScreen
import com.blife_os.bisto.ui.search.SearchScreen
import com.blife_os.bisto.ui.settings.SettingsScreen
import com.blife_os.bisto.ui.task.TaskEditorScreen
import com.blife_os.bisto.ui.today.TodayScreen
import com.blife_os.bisto.ui.achievements.AchievementsScreen
import com.blife_os.bisto.ui.expenses.ExpensesScreen
import com.blife_os.bisto.ui.ideas.IdeasScreen
import com.blife_os.bisto.ui.insights.InsightsScreen
import com.blife_os.bisto.ui.pomodoro.PomodoroScreen
import com.blife_os.bisto.ui.sleep.SleepScreen
import com.blife_os.bisto.ui.notes.InboxScreen
import com.blife_os.bisto.ui.time.TimeScreen
import com.blife_os.bisto.ui.projects.ProjectDetailScreen
import com.blife_os.bisto.ui.projects.ProjectsScreen
import com.blife_os.bisto.ui.vault.VaultScreen

object Routes {
    const val TODAY = "today"
    const val BLOCKS = "blocks"
    const val SEARCH = "search"
    const val HABITS = "habits"
    const val REVIEW = "review"
    const val VAULT = "vault"
    const val NOTES = "notes"
    const val PROJECTS = "projects"
    const val PROJECT_DETAIL = "project/{projectId}"
    const val TIME = "time"
    const val ACHIEVEMENTS = "achievements"
    const val SLEEP = "sleep"
    const val EXPENSES = "expenses"
    const val IDEAS = "ideas"
    const val POMODORO = "pomodoro"
    const val INSIGHTS = "insights"
    const val TASK_EDITOR = "task/{taskId}"
    const val SETTINGS = "settings"

    fun taskEditor(taskId: Long): String = "task/$taskId"

    fun project(projectId: Long): String = "project/$projectId"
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
                onOpenBlocks = { navController.navigate(Routes.BLOCKS) },
                onOpenReview = { navController.navigate(Routes.REVIEW) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.BLOCKS) {
            BlocksScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenPlanner = { navController.navigate(Routes.HABITS) },
                onOpenVault = { navController.navigate(Routes.VAULT) },
                onOpenNotes = { navController.navigate(Routes.NOTES) },
                onOpenProjects = { navController.navigate(Routes.PROJECTS) },
                onOpenTime = { navController.navigate(Routes.TIME) },
                onOpenAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
                onOpenSleep = { navController.navigate(Routes.SLEEP) },
                onOpenExpenses = { navController.navigate(Routes.EXPENSES) },
                onOpenIdeas = { navController.navigate(Routes.IDEAS) },
                onOpenInsights = { navController.navigate(Routes.INSIGHTS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.HABITS) {
            HabitsScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.REVIEW) {
            ReviewScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.VAULT) {
            VaultScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.IDEAS) {
            IdeasScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.POMODORO) {
            PomodoroScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.INSIGHTS) {
            InsightsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SLEEP) {
            SleepScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.EXPENSES) {
            ExpensesScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.TIME) {
            TimeScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenPomodoro = { navController.navigate(Routes.POMODORO) }
            )
        }
        composable(Routes.ACHIEVEMENTS) {
            AchievementsScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.NOTES) {
            InboxScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenProjects = { navController.navigate(Routes.PROJECTS) }
            )
        }
        composable(Routes.PROJECTS) {
            ProjectsScreen(
                onBack = { navController.popBackStack() },
                onOpenProject = { id -> navController.navigate(Routes.project(id)) }
            )
        }
        composable(
            route = Routes.PROJECT_DETAIL,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { entry ->
            ProjectDetailScreen(
                projectId = entry.arguments?.getLong("projectId") ?: 0L,
                onBack = { navController.popBackStack() }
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
