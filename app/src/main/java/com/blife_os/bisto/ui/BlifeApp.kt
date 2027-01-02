package com.blife_os.bisto.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.blife_os.bisto.ui.blocks.BlocksScreen
import com.blife_os.bisto.ui.home.HomeScreen
import com.blife_os.bisto.ui.ideas.IdeaEditorScreen
import com.blife_os.bisto.ui.notes.NoteEditorScreen
import com.blife_os.bisto.ui.people.PeopleScreen
import com.blife_os.bisto.ui.people.PersonScreen
import com.blife_os.bisto.ui.profile.ProfileScreen
import com.blife_os.bisto.ui.debts.DebtsScreen
import com.blife_os.bisto.ui.important.ImportantScreen
import com.blife_os.bisto.ui.memory.MemorizationScreen
import com.blife_os.bisto.ui.memory.MemGroupScreen
import com.blife_os.bisto.ui.ranking.RankingScreen
import com.blife_os.bisto.ui.ranking.RankGroupScreen
import com.blife_os.bisto.ui.roadmap.RoadmapBlockScreen
import com.blife_os.bisto.ui.roadmap.RoadmapMapScreen
import com.blife_os.bisto.ui.roadmap.RoadmapScreen
import com.blife_os.bisto.ui.sheets.SheetEditorScreen
import com.blife_os.bisto.ui.habits.HabitsScreen
import com.blife_os.bisto.ui.review.ReviewScreen
import com.blife_os.bisto.ui.search.SearchScreen
import com.blife_os.bisto.ui.settings.SettingsScreen
import com.blife_os.bisto.ui.task.TaskEditorScreen
import com.blife_os.bisto.ui.today.TodayScreen
import com.blife_os.bisto.ui.achievements.AchievementsScreen
import com.blife_os.bisto.ui.expenses.ExpensesScreen
import com.blife_os.bisto.ui.ideas.GoalsScreen
import com.blife_os.bisto.ui.ideas.IdeasTabScreen
import com.blife_os.bisto.ui.insights.InsightsScreen
import com.blife_os.bisto.ui.pomodoro.PomodoroScreen
import com.blife_os.bisto.ui.sleep.SleepScreen
import com.blife_os.bisto.ui.notes.InboxScreen
import com.blife_os.bisto.ui.time.TimeScreen
import com.blife_os.bisto.ui.projects.ProjectDetailScreen
import com.blife_os.bisto.ui.projects.ProjectsScreen
import com.blife_os.bisto.ui.vault.VaultScreen

object Routes {
    const val HOME = "home"
    const val TODAY = "today"
    const val BLOCKS = "blocks"
    const val SEARCH = "search"
    const val SHEETS = "sheets"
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
    const val GOALS = "goals"
    const val POMODORO = "pomodoro"
    const val CLOCK = "clock"
    const val INSIGHTS = "insights"
    const val TASK_EDITOR = "task/{taskId}"
    const val SETTINGS = "settings"
    const val NAV_SETTINGS = "settings/navigation"
    const val SHEET_EDITOR = "sheet/{sheetId}"
    const val IDEA_EDITOR = "idea/{ideaId}"
    const val NOTE_EDITOR = "note/{noteId}"
    const val PEOPLE = "people"
    const val PROFILE = "profile"
    const val PERSON = "person/{personId}"
    const val MEMORIZATION = "memorization"
    const val MEM_GROUP = "mem/{groupId}"
    const val RANKING = "ranking"
    const val RANK_GROUP = "rank/{groupId}"
    const val IMPORTANT = "important"
    const val DEBTS = "debts"
    const val ROADMAP = "roadmap"
    const val CONNECT = "connect"
    const val ROADMAP_MAP = "roadmap/{roadmapId}"
    const val ROADMAP_BLOCK = "roadmapBlock/{blockId}"

    fun taskEditor(taskId: Long): String = "task/$taskId"

    fun project(projectId: Long): String = "project/$projectId"

    fun person(personId: Long): String = "person/$personId"

    fun sheet(sheetId: Long): String = "sheet/$sheetId"

    fun idea(ideaId: Long): String = "idea/$ideaId"

    fun note(noteId: Long): String = "note/$noteId"

    fun memGroup(groupId: Long): String = "mem/$groupId"

    fun rankGroup(groupId: Long): String = "rank/$groupId"

    fun roadmapMap(id: Long): String = "roadmap/$id"

    fun roadmapBlock(id: Long): String = "roadmapBlock/$id"
}

@Composable
fun BlifeApp(
    routeRequest: androidx.compose.runtime.State<String?>? = null,
    onRouteConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    // Query from the shell top bar's expanding search field.
    var pendingSearchQuery by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("")
    }
    // Alarm dismiss / notification deep links (G11): MainActivity
    // hands the requested route here; navigate once, then consume.
    val requestedRoute = routeRequest?.value
    androidx.compose.runtime.LaunchedEffect(requestedRoute) {
        if (!requestedRoute.isNullOrBlank()) {
            navController.navigate(requestedRoute)
            onRouteConsumed()
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Related Items tap-to-open (Phase 9): relations carry stable ids, routes
    // carry Long ids, so resolve kind + stable id to the row, then navigate.
    // Unknown/reserved kinds and missing rows are a no-op, never a crash.
    val openRelated: (com.blife_os.bisto.core.EntityRef) -> Unit = { ref ->
        scope.launch {
            val db = com.blife_os.bisto.data.BlifeDatabase.get(context)
            val route = when (ref.kind) {
                com.blife_os.bisto.core.EntityKind.NOTE ->
                    db.noteDao().byStableId(ref.stableId)?.let { Routes.note(it.id) }
                com.blife_os.bisto.core.EntityKind.IDEA ->
                    db.ideaDao().byStableId(ref.stableId)?.let { Routes.idea(it.id) }
                com.blife_os.bisto.core.EntityKind.SHEET ->
                    db.sheetDao().byStableId(ref.stableId)?.let { Routes.sheet(it.id) }
                com.blife_os.bisto.core.EntityKind.PERSON ->
                    db.personDao().byStableId(ref.stableId)?.let { Routes.person(it.id) }
                com.blife_os.bisto.core.EntityKind.PROJECT ->
                    db.projectDao().byStableId(ref.stableId)?.let { Routes.project(it.id) }
                com.blife_os.bisto.core.EntityKind.ROADMAP ->
                    db.roadmapDao().byStableId(ref.stableId)
                        ?.let { Routes.roadmapMap(it.id) }
                com.blife_os.bisto.core.EntityKind.SHEET_ROW ->
                    db.sheetRowDao().byStableId(ref.stableId)?.let { Routes.sheet(it.sheetId) }
                com.blife_os.bisto.core.EntityKind.NOTE_PAGE ->
                    db.notePageDao().byStableId(ref.stableId)?.let { page ->
                        if (page.ownerKind == "idea") Routes.idea(page.ownerId)
                        else Routes.note(page.ownerId)
                    }
                else -> null
            }
            if (route != null) navController.navigate(route)
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onAddTask = { navController.navigate(Routes.taskEditor(0L)) },
                onOpenTask = { id -> navController.navigate(Routes.taskEditor(id)) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenSearchWithQuery = { query ->
                    pendingSearchQuery = query
                    navController.navigate(Routes.SEARCH)
                },
                onOpenMore = { navController.navigate(Routes.BLOCKS) },
                onOpenReview = { navController.navigate(Routes.REVIEW) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenIdea = { id -> navController.navigate(Routes.idea(id)) },
                onOpenSheet = { id -> navController.navigate(Routes.sheet(id)) },
                onOpenNote = { id -> navController.navigate(Routes.note(id)) },
                onOpenProject = { id -> navController.navigate(Routes.project(id)) },
                onOpenPeople = { navController.navigate(Routes.PEOPLE) },
                onOpenProfile = { navController.navigate(Routes.PROFILE) },
                onOpenMemorization = { navController.navigate(Routes.MEMORIZATION) },
                onOpenRanking = { navController.navigate(Routes.RANKING) },
                onOpenImportant = { navController.navigate(Routes.IMPORTANT) },
                onOpenDebts = { navController.navigate(Routes.DEBTS) },
                onOpenRoadmap = { navController.navigate(Routes.ROADMAP) },
                onOpenConnect = { navController.navigate(Routes.CONNECT) },
                onOpenSection = { route -> navController.navigate(route) },
                onOpenNavSettings = { navController.navigate(Routes.NAV_SETTINGS) },
                onOpenRelated = openRelated
            )
        }
        composable(
            route = Routes.SHEET_EDITOR,
            arguments = listOf(navArgument("sheetId") { type = NavType.LongType })
        ) { entry ->
            SheetEditorScreen(
                sheetId = entry.arguments?.getLong("sheetId") ?: 0L,
                onBack = { navController.popBackStack() },
                onOpenRelated = openRelated
            )
        }
        composable(
            route = Routes.NOTE_EDITOR,
            arguments = listOf(navArgument("noteId") { type = NavType.LongType })
        ) { entry ->
            NoteEditorScreen(
                noteId = entry.arguments?.getLong("noteId") ?: 0L,
                onBack = { navController.popBackStack() },
                onOpenRelated = openRelated
            )
        }
        composable(
            route = Routes.IDEA_EDITOR,
            arguments = listOf(navArgument("ideaId") { type = NavType.LongType })
        ) { entry ->
            IdeaEditorScreen(
                ideaId = entry.arguments?.getLong("ideaId") ?: 0L,
                onBack = { navController.popBackStack() },
                onOpenRelated = openRelated
            )
        }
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
        composable(Routes.NAV_SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                startAtNavigation = true
            )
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
            // The legacy ideas list retired into the Ideas tab (Phase 3): same rows,
            // shared document engine. Goals, which shared that screen, keep their
            // own route below so they stay reachable.
            androidx.compose.foundation.layout.Column {
                com.blife_os.bisto.ui.components.BlifeTopBar(
                    title = androidx.compose.ui.res.stringResource(
                        com.blife_os.bisto.R.string.ideas_title
                    ),
                    subtitle = androidx.compose.ui.res.stringResource(
                        com.blife_os.bisto.R.string.ideas_subtitle
                    ),
                    onBack = { navController.popBackStack() },
                    onSearch = { navController.navigate(Routes.SEARCH) },
                    extraActions = {
                        androidx.compose.material3.TextButton(
                            onClick = { navController.navigate(Routes.GOALS) }
                        ) {
                            androidx.compose.material3.Text(
                                androidx.compose.ui.res.stringResource(
                                    com.blife_os.bisto.R.string.ideas_goals
                                )
                            )
                        }
                    }
                )
                IdeasTabScreen(
                    onOpenIdea = { id -> navController.navigate(Routes.idea(id)) },
                    onOpenRelated = openRelated
                )
            }
        }
        composable(Routes.GOALS) {
            GoalsScreen(
                onBack = { navController.popBackStack() },
                onOpenSearch = { navController.navigate(Routes.SEARCH) }
            )
        }
        composable(Routes.POMODORO) {
            PomodoroScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.CLOCK) {
            com.blife_os.bisto.ui.clock.ClockScreen(
                onBack = { navController.popBackStack() },
                onOpenFocus = { navController.navigate(Routes.POMODORO) }
            )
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
                onOpenProject = { id -> navController.navigate(Routes.project(id)) },
                onOpenPeople = { navController.navigate(Routes.PEOPLE) }
            )
        }
        composable(
            route = Routes.PROJECT_DETAIL,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) { entry ->
            ProjectDetailScreen(
                projectId = entry.arguments?.getLong("projectId") ?: 0L,
                onBack = { navController.popBackStack() },
                onOpenRelated = openRelated
            )
        }
        composable(Routes.MEMORIZATION) {
            MemorizationScreen(
                onBack = { navController.popBackStack() },
                onOpenGroup = { id -> navController.navigate(Routes.memGroup(id)) }
            )
        }
        composable(
            route = Routes.MEM_GROUP,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType })
        ) { entry ->
            MemGroupScreen(
                groupId = entry.arguments?.getLong("groupId") ?: 0L,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.RANKING) {
            RankingScreen(
                onBack = { navController.popBackStack() },
                onOpenGroup = { id -> navController.navigate(Routes.rankGroup(id)) }
            )
        }
        composable(
            route = Routes.RANK_GROUP,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType })
        ) { entry ->
            RankGroupScreen(
                groupId = entry.arguments?.getLong("groupId") ?: 0L,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.IMPORTANT) {
            ImportantScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DEBTS) {
            DebtsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.CONNECT) {
            com.blife_os.bisto.ui.connect.ConnectScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ROADMAP) {
            RoadmapScreen(
                onBack = { navController.popBackStack() },
                onOpenRoadmap = { id -> navController.navigate(Routes.roadmapMap(id)) }
            )
        }
        composable(
            route = Routes.ROADMAP_MAP,
            arguments = listOf(navArgument("roadmapId") { type = NavType.LongType })
        ) { entry ->
            RoadmapMapScreen(
                roadmapId = entry.arguments?.getLong("roadmapId") ?: 0L,
                onBack = { navController.popBackStack() },
                onOpenBlock = { id -> navController.navigate(Routes.roadmapBlock(id)) }
            )
        }
        composable(
            route = Routes.ROADMAP_BLOCK,
            arguments = listOf(navArgument("blockId") { type = NavType.LongType })
        ) { entry ->
            RoadmapBlockScreen(
                blockId = entry.arguments?.getLong("blockId") ?: 0L,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.PEOPLE) {
            PeopleScreen(
                onBack = { navController.popBackStack() },
                onOpenPerson = { id -> navController.navigate(Routes.person(id)) }
            )
        }
        composable(Routes.PROFILE) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(
            route = Routes.PERSON,
            arguments = listOf(navArgument("personId") { type = NavType.LongType })
        ) { entry ->
            PersonScreen(
                personId = entry.arguments?.getLong("personId") ?: 0L,
                onBack = { navController.popBackStack() },
                onOpenRelated = openRelated
            )
        }
        composable(Routes.SHEETS) {
            androidx.compose.foundation.layout.Column {
                com.blife_os.bisto.ui.components.BlifeTopBar(
                    title = androidx.compose.ui.res.stringResource(
                        com.blife_os.bisto.R.string.nav_sheets
                    ),
                    onBack = { navController.popBackStack() },
                    onSearch = { navController.navigate(Routes.SEARCH) }
                )
                com.blife_os.bisto.ui.sheets.SheetsScreen(
                    onOpenSheet = { id -> navController.navigate(Routes.sheet(id)) }
                )
            }
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                initialQuery = pendingSearchQuery,
                onInitialQueryConsumed = { pendingSearchQuery = "" },
                onBack = { navController.popBackStack() },
                onOpenTask = { id -> navController.navigate(Routes.taskEditor(id)) },
                onOpenHit = { hit ->
                    val route = when (hit.kind) {
                        com.blife_os.bisto.data.repository.SearchKind.TASK ->
                            Routes.taskEditor(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.NOTE,
                        com.blife_os.bisto.data.repository.SearchKind.QUICK_NOTE ->
                            Routes.note(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.IDEA ->
                            Routes.idea(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.SHEET ->
                            Routes.sheet(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.PERSON ->
                            Routes.person(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.PROJECT ->
                            Routes.project(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.ROADMAP ->
                            Routes.roadmapMap(hit.id)
                        com.blife_os.bisto.data.repository.SearchKind.GROUP ->
                            if (hit.sectionId == "ideas") Routes.IDEAS else Routes.NOTES
                        com.blife_os.bisto.data.repository.SearchKind.ACHIEVEMENT ->
                            Routes.ACHIEVEMENTS
                        com.blife_os.bisto.data.repository.SearchKind.SECTION ->
                            hit.route.ifBlank { Routes.HOME }
                    }
                    navController.navigate(route)
                },
                onRunCommand = { command, argument ->
                    val route = when (command.id) {
                        "note" -> Routes.note(0L)
                        "idea" -> Routes.idea(0L)
                        "task", "remind" -> Routes.taskEditor(0L)
                        "sheet" -> Routes.sheet(0L)
                        "person" -> Routes.PEOPLE
                        "roadmap" -> Routes.ROADMAP
                        "project" -> Routes.PROJECTS
                        "focus" -> Routes.POMODORO
                        "alarm", "timer", "stopwatch" -> Routes.CLOCK
                        "settings" -> Routes.SETTINGS
                        "open" -> com.blife_os.bisto.ui.shell.BlifeSectionRegistry
                            .all().firstOrNull { def ->
                                argument.isNotBlank() && (
                                    def.titleEn.contains(argument, ignoreCase = true) ||
                                        def.titleAr.contains(argument) ||
                                        def.id.equals(argument, ignoreCase = true)
                                    )
                            }?.route ?: Routes.BLOCKS
                        else -> Routes.HOME
                    }
                    navController.navigate(route)
                },
                onOpenSection = { route -> navController.navigate(route) }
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
