package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ConnectivityMonitor
import com.example.core.configureAppCheck
import com.example.data.local.AppDatabase
import com.example.data.remote.AiArchitectRepository
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.SipilRepository
import com.example.notifications.DeadlineReminderScheduler
import com.example.ui.AuthScreen
import com.example.ui.FloatingAccountLoginDialog
import com.example.ui.MainViewModel
import com.example.ui.components.SyncStatusBadge
import com.example.ui.screens.Architect7DScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MaterialsFinanceScreen
import com.example.ui.screens.StructuralScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.SipilNusaTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before setContent, ViewModels, or Firebase ops
        runCatching { configureAppCheck(this, intent) }
        runCatching { DeadlineReminderScheduler.ensureChannel(this) }

        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(AppThemeMode.SYSTEM) }
            SipilNusaTheme(themeMode = themeMode) {
                SipilNusaRoot(
                    themeMode = themeMode,
                    onToggleTheme = {
                        themeMode = when (themeMode) {
                            AppThemeMode.SYSTEM -> AppThemeMode.DARK
                            AppThemeMode.DARK -> AppThemeMode.LIGHT
                            AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun SipilNusaRoot(
    themeMode: AppThemeMode,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    var recoveredCrashInfo by remember(context) {
        mutableStateOf(SipilNusaApplication.consumeLastCrashMessage(context))
    }

    if (recoveredCrashInfo != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { recoveredCrashInfo = null },
            title = { Text("Pemulihan Sesi SipilNusa") },
            text = {
                Text(
                    "Sesi sebelumnya berhenti mendadak dan aplikasi telah dipulihkan otomatis ke mode aman.\n\nDetail: ${recoveredCrashInfo.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { recoveredCrashInfo = null }) {
                    Text("Lanjutkan")
                }
            }
        )
    }

    val firebaseAuth = remember(context) {
        val hasApp = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (hasApp) runCatching { Firebase.auth }.getOrNull() else null
    }

    if (firebaseAuth == null) {
        SipilNusaMainShell(
            currentUser = null,
            themeMode = themeMode,
            onToggleTheme = onToggleTheme,
            onAuthChanged = {}
        )
        return
    }

    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth.currentUser) }
    var allowOfflineEntry by remember { mutableStateOf(false) }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !allowOfflineEntry) {
        AuthScreen(
            onAuthSuccess = { currentUser = firebaseAuth.currentUser },
            onContinueOffline = { allowOfflineEntry = true }
        )
    } else {
        key(user?.uid ?: "local_offline_engineer") {
            SipilNusaMainShell(
                currentUser = user,
                themeMode = themeMode,
                onToggleTheme = onToggleTheme,
                onAuthChanged = {
                    currentUser = firebaseAuth.currentUser
                    if (firebaseAuth.currentUser == null) {
                        allowOfflineEntry = false
                    }
                }
            )
        }
    }
}

private data class NavTab(
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SipilNusaMainShell(
    currentUser: FirebaseUser?,
    themeMode: AppThemeMode,
    onToggleTheme: () -> Unit,
    onAuthChanged: () -> Unit
) {
    val currentUserId = currentUser?.uid ?: "local_offline_engineer"
    val context = LocalContext.current
    var showFloatingLoginDialog by remember { mutableStateOf(false) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = AppDatabase.getInstance(app)
                val connectivity = ConnectivityMonitor(app)
                val cloud = CloudSyncRepository(app)
                val repo = SipilRepository(db.appDao(), cloud, connectivity)
                val aiRepo = AiArchitectRepository()
                MainViewModel(repo, aiRepo, currentUserId)
            }
        }
    )

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val manualOffline by viewModel.manualOfflineMode.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val calculations by viewModel.calculations.collectAsStateWithLifecycle()
    val materials by viewModel.materials.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val floorDesigns by viewModel.floorDesigns.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(syncMessage) {
        val msg = syncMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncMessage()
        }
    }

    var currentTabIndex by remember { mutableIntStateOf(0) }
    var architectSubTab by remember { mutableIntStateOf(0) }
    if (currentTabIndex != 0) {
        BackHandler { currentTabIndex = 0 }
    }

    val navTabs = listOf(
        NavTab("Beranda", Icons.Default.Home, "nav_home"),
        NavTab("Desain & 3D", Icons.Default.ViewInAr, "nav_bim7d"),
        NavTab("Struktur & SNI", Icons.Default.Calculate, "nav_structure"),
        NavTab("Material & RAB", Icons.Default.AccountBalanceWallet, "nav_materials")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.75f)),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "SN",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ChampagneGold
                                        )
                                    }
                                }
                                Column {
                                    Text("SipilNusa", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "ENGINEERING SUITE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        actions = {
                            SyncStatusBadge(isOnline = isOnline, manualOffline = manualOffline)
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (themeMode == AppThemeMode.DARK) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Ganti Tema (${themeMode.label})",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(
                                onClick = { showFloatingLoginDialog = true },
                                modifier = Modifier.testTag("open_floating_login_window_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = "Jendela Login & Akun",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            navTabs.forEachIndexed { idx, tab ->
                                NavigationBarItem(
                                    selected = currentTabIndex == idx,
                                    onClick = { currentTabIndex = idx },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        navTabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = currentTabIndex == idx,
                                onClick = { currentTabIndex = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                when (currentTabIndex) {
                    0 -> DashboardScreen(
                        viewModel = viewModel,
                        projects = projects,
                        activeProject = activeProject,
                        calculationsCount = calculations.size,
                        materialsCount = materials.size,
                        isOnline = isOnline,
                        manualOffline = manualOffline,
                        onNavigateToTab = { currentTabIndex = it },
                        onOpenArchitectSubTab = { sub ->
                            architectSubTab = sub
                            currentTabIndex = 1
                        }
                    )
                    1 -> Architect7DScreen(
                        viewModel = viewModel,
                        activeProject = activeProject,
                        floorDesigns = floorDesigns,
                        selectedTab = architectSubTab,
                        onSelectTab = { architectSubTab = it }
                    )
                    2 -> StructuralScreen(
                        viewModel = viewModel,
                        calculations = calculations
                    )
                    else -> MaterialsFinanceScreen(
                        viewModel = viewModel,
                        activeProject = activeProject,
                        materials = materials,
                        transactions = transactions,
                        calculations = calculations
                    )
                }
            }
        }
    }

    if (showFloatingLoginDialog) {
        FloatingAccountLoginDialog(
            currentUser = currentUser,
            isOnline = isOnline && !manualOffline,
            onDismiss = { showFloatingLoginDialog = false },
            onSyncNow = { viewModel.syncNow() },
            onAccountSwitched = onAuthChanged,
            onSignedOut = onAuthChanged
        )
    }
}
