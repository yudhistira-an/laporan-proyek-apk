package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.data.local.AppDatabase
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportPeriodType
import com.example.data.network.NetworkMonitor
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.ProjectReportRepository
import com.example.ui.CloudSyncState
import com.example.ui.CloudSyncViewModel
import com.example.ui.MainViewModel
import com.example.ui.RemoteStreamState
import com.example.ui.components.ConnectivitySyncPill
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportDetailScreen
import com.example.ui.screens.ReportEditorScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SyncSettingsScreen
import com.example.ui.theme.LaporanProyekTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_REPORTS = "reports"
private const val ROUTE_PROJECTS = "projects"
private const val ROUTE_SYNC = "sync"
private const val ROUTE_REPORT_EDITOR = "report_editor"
private const val ROUTE_REPORT_DETAIL = "report_detail"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val mainTabs = listOf(
    NavTab(ROUTE_DASHBOARD, "Ringkasan", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavTab(ROUTE_REPORTS, "Laporan", Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_reports"),
    NavTab(ROUTE_PROJECTS, "Proyek", Icons.Filled.Folder, Icons.Outlined.Folder, "nav_projects"),
    NavTab(ROUTE_SYNC, "Sinkron", Icons.Filled.CloudSync, Icons.Outlined.CloudSync, "nav_sync"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LaporanProyekTheme {
                LaporanProyekApp()
            }
        }
    }
}

@Composable
fun LaporanProyekApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val mainViewModel: MainViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = AppDatabase.getInstance(app)
                val repo = ProjectReportRepository(db.projectDao(), db.reportDao())
                val networkMonitor = NetworkMonitor(app)
                MainViewModel(repo, networkMonitor)
            }
        },
    )

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    // Non-blocking silent sign-in attempt if user previously authorized Google Sign-In
    LaunchedEffect(Unit) {
        val credentialManager = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope,
        )
    }

    val user = currentUser
    if (user == null) {
        // Offline-first immediate workspace: works 100% locally without auth wall
        AppShell(
            mainViewModel = mainViewModel,
            currentUser = null,
            syncState = null,
            remoteStreamState = null,
            onSyncNow = {},
            onAuthRefresh = {},
        )
    } else {
        // Authenticated session: strictly key CloudSyncViewModel by uid
        val uid = user.uid
        key(uid) {
            val cloudSyncViewModel: CloudSyncViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val roomDb = AppDatabase.getInstance(app)
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        val syncRepo = CloudSyncRepository(
                            db = firestore,
                            projectDao = roomDb.projectDao(),
                            reportDao = roomDb.reportDao(),
                        )
                        CloudSyncViewModel(syncRepo, uid)
                    }
                },
            )
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val syncState by cloudSyncViewModel.syncState.collectAsStateWithLifecycle()
            val remoteStreamState by cloudSyncViewModel.remoteStreamState.collectAsStateWithLifecycle()

            // Automatic background sync when online and local edits exist
            LaunchedEffect(uiState.isOnline, uiState.unsyncedCount) {
                if (uiState.isOnline && uiState.unsyncedCount > 0) {
                    cloudSyncViewModel.syncNow()
                }
            }

            AppShell(
                mainViewModel = mainViewModel,
                currentUser = user,
                syncState = syncState,
                remoteStreamState = remoteStreamState,
                onSyncNow = { cloudSyncViewModel.syncNow() },
                onAuthRefresh = { cloudSyncViewModel.syncNow() },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppShell(
    mainViewModel: MainViewModel,
    currentUser: com.google.firebase.auth.FirebaseUser?,
    syncState: CloudSyncState?,
    remoteStreamState: RemoteStreamState?,
    onSyncNow: () -> Unit,
    onAuthRefresh: () -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val autoSummaryDraft by mainViewModel.autoSummaryDraft.collectAsStateWithLifecycle()
    val snackbarMessage by mainViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.consumeSnackbar()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isTopLevelTab = mainTabs.any { it.route == currentRoute }

    var showProjectModal by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openCreateReport(periodType: ReportPeriodType) {
        if (uiState.projects.isEmpty()) {
            mainViewModel.postMessage("Tambahkan proyek terlebih dahulu sebelum membuat laporan.")
            editingProject = null
            showProjectModal = true
            return
        }
        val projId = uiState.activeProject?.id.orEmpty()
        navController.navigate("$ROUTE_REPORT_EDITOR?period=${periodType.name}&projectId=$projId")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isTopLevelTab) {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Laporan Proyek",
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        actions = {
                            ConnectivitySyncPill(
                                isOnline = uiState.isOnline,
                                isSignedIn = currentUser != null,
                                unsyncedCount = uiState.unsyncedCount,
                                isSyncing = syncState is CloudSyncState.Syncing,
                                onClick = { navigateToTab(ROUTE_SYNC) },
                                modifier = Modifier.padding(end = 12.dp),
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }
            },
            bottomBar = {
                if (isTopLevelTab && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == ROUTE_DASHBOARD || currentRoute == ROUTE_REPORTS) {
                    FloatingActionButton(
                        onClick = {
                            openCreateReport(uiState.selectedPeriodFilter ?: ReportPeriodType.HARIAN)
                        },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("fab_create_report"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Buat laporan baru")
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevelTab && useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp),
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                onSelectProject = { mainViewModel.selectProjectFilter(it) },
                                onCreateProject = {
                                    editingProject = null
                                    showProjectModal = true
                                    navigateToTab(ROUTE_PROJECTS)
                                },
                                onCreateReport = { type -> openCreateReport(type) },
                                onOpenReport = { reportId ->
                                    navController.navigate("$ROUTE_REPORT_DETAIL/$reportId")
                                },
                                onOpenAllReports = { navigateToTab(ROUTE_REPORTS) },
                            )
                        }

                        composable(ROUTE_REPORTS) {
                            ReportsScreen(
                                uiState = uiState,
                                onSearchChange = { mainViewModel.updateSearchQuery(it) },
                                onSelectPeriodFilter = { mainViewModel.selectPeriodFilter(it) },
                                onSelectProjectFilter = { mainViewModel.selectProjectFilter(it) },
                                onOpenReport = { reportId ->
                                    navController.navigate("$ROUTE_REPORT_DETAIL/$reportId")
                                },
                                onCreateReport = { type -> openCreateReport(type) },
                            )
                        }

                        composable(ROUTE_PROJECTS) {
                            ProjectsScreen(
                                uiState = uiState,
                                showEditorModal = showProjectModal,
                                editingProject = editingProject,
                                onOpenCreateModal = {
                                    editingProject = null
                                    showProjectModal = true
                                },
                                onOpenEditModal = { proj ->
                                    editingProject = proj
                                    showProjectModal = true
                                },
                                onDismissModal = {
                                    showProjectModal = false
                                    editingProject = null
                                },
                                onSaveProject = { existingId, name, code, loc, client, mgr, cat, start, end, budget, status ->
                                    mainViewModel.saveProject(
                                        existingId = existingId,
                                        name = name,
                                        code = code,
                                        location = loc,
                                        clientOrOwner = client,
                                        managerName = mgr,
                                        category = cat,
                                        startDateMillis = start,
                                        targetEndDateMillis = end,
                                        budgetTotal = budget,
                                        status = status,
                                        onSaved = {
                                            showProjectModal = false
                                            editingProject = null
                                        },
                                    )
                                },
                                onDeleteProject = { mainViewModel.deleteProject(it) },
                                onSelectActiveProject = { mainViewModel.selectProjectFilter(it) },
                            )
                        }

                        composable(ROUTE_SYNC) {
                            SyncSettingsScreen(
                                uiState = uiState,
                                currentUser = currentUser,
                                syncState = syncState,
                                remoteStreamState = remoteStreamState,
                                onAuthSuccess = onAuthRefresh,
                                onSyncNow = onSyncNow,
                                onSignOutComplete = {},
                                onMessage = { mainViewModel.postMessage(it) },
                            )
                        }

                        composable(
                            route = "$ROUTE_REPORT_EDITOR?period={period}&projectId={projectId}&reportId={reportId}",
                            arguments = listOf(
                                navArgument("period") {
                                    type = NavType.StringType
                                    defaultValue = ReportPeriodType.HARIAN.name
                                },
                                navArgument("projectId") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                                navArgument("reportId") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                            ),
                        ) { entry ->
                            val periodArg = entry.arguments?.getString("period")
                            val projectIdArg = entry.arguments?.getString("projectId")?.takeIf { it.isNotBlank() }
                            val reportIdArg = entry.arguments?.getString("reportId")?.takeIf { it.isNotBlank() }
                            val existingReport = reportIdArg?.let { id ->
                                uiState.reports.firstOrNull { it.id == id }
                            }

                            ReportEditorScreen(
                                projects = uiState.projects,
                                initialProjectId = projectIdArg ?: uiState.activeProject?.id,
                                initialPeriodType = ReportPeriodType.fromString(periodArg),
                                existingReport = existingReport,
                                autoSummaryDraft = autoSummaryDraft,
                                onRequestAutoSummary = { projId, periodType, anchorMillis ->
                                    mainViewModel.generateAutoSummary(projId, periodType, anchorMillis)
                                },
                                onConsumeAutoSummary = { mainViewModel.clearAutoSummaryDraft() },
                                onSave = { existingId, projId, type, dateMillis, label, title, summary, prog, nextPlan, cond, workers, hours, mats, budget, blockers, safety, photos, reporter, status ->
                                    mainViewModel.saveReport(
                                        existingId = existingId,
                                        projectId = projId,
                                        periodType = type,
                                        reportDateMillis = dateMillis,
                                        periodLabel = label,
                                        title = title,
                                        summaryWork = summary,
                                        progressPercent = prog,
                                        targetNextPeriod = nextPlan,
                                        condition = cond,
                                        workerCount = workers,
                                        workHours = hours,
                                        materialNotes = mats,
                                        budgetSpentPeriod = budget,
                                        blockers = blockers,
                                        safetyNotes = safety,
                                        photoUris = photos,
                                        reporterName = reporter,
                                        status = status,
                                        onSaved = { navController.popBackStack() },
                                    )
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = "$ROUTE_REPORT_DETAIL/{reportId}",
                            arguments = listOf(
                                navArgument("reportId") { type = NavType.StringType },
                            ),
                        ) { entry ->
                            val reportId = entry.arguments?.getString("reportId").orEmpty()
                            val report = uiState.reports.firstOrNull { it.id == reportId }
                            val project = report?.let { r ->
                                uiState.projects.firstOrNull { it.id == r.projectId }
                            }

                            ReportDetailScreen(
                                report = report,
                                project = project,
                                onEdit = { id ->
                                    navController.navigate("$ROUTE_REPORT_EDITOR?reportId=$id")
                                },
                                onDelete = { id ->
                                    mainViewModel.deleteReport(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onMessage = { mainViewModel.postMessage(it) },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
