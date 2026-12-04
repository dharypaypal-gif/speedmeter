package com.example

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppLanguage
import com.example.data.model.LiveSpeedState
import com.example.data.model.NetworkType
import com.example.data.model.SpeedUnit
import com.example.data.monitor.SpeedFormatter
import com.example.data.preferences.LocaleHelper
import com.example.ui.SpeedMeterViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveMeterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeedTestScreen
import com.example.ui.theme.SpeedMeterTheme
import com.example.ui.theme.TelemetryMonoFontFamily
import kotlinx.serialization.Serializable

@Serializable
data object LiveRoute

@Serializable
data object TestRoute

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

private data class NavTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: SpeedMeterViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            val lifecycleOwner = LocalLifecycleOwner.current
            val app = application as SpeedMeterApp

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> {
                            app.container.speedMonitorRepository.onUiStarted()
                            viewModel.startServiceIfPermitted()
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            viewModel.refreshTopApps()
                        }
                        Lifecycle.Event.ON_STOP -> {
                            app.container.speedMonitorRepository.onUiStopped()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(preferences.liveNotificationEnabled) {
                if (preferences.liveNotificationEnabled) {
                    viewModel.startServiceIfPermitted()
                }
            }

            val layoutDirection = if (preferences.appLanguage == AppLanguage.ENGLISH) {
                LayoutDirection.Ltr
            } else {
                LayoutDirection.Rtl
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                SpeedMeterTheme(themeMode = preferences.themeMode) {
                    SpeedMeterRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun SpeedMeterRoot(viewModel: SpeedMeterViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
    val dailyUsageList by viewModel.dailyUsageList.collectAsStateWithLifecycle()
    val monthlySummaryList by viewModel.monthlySummaryList.collectAsStateWithLifecycle()
    val recentSpeedTests by viewModel.recentSpeedTests.collectAsStateWithLifecycle()
    val topAppsState by viewModel.topAppsState.collectAsStateWithLifecycle()

    val tabs = remember {
        listOf(
            NavTab(
                route = LiveRoute,
                labelRes = R.string.nav_live,
                selectedIcon = Icons.Filled.Speed,
                unselectedIcon = Icons.Outlined.Speed,
                testTag = "nav_tab_live",
            ),
            NavTab(
                route = TestRoute,
                labelRes = R.string.nav_test,
                selectedIcon = Icons.Filled.NetworkCheck,
                unselectedIcon = Icons.Outlined.NetworkCheck,
                testTag = "nav_tab_test",
            ),
            NavTab(
                route = HistoryRoute,
                labelRes = R.string.nav_history,
                selectedIcon = Icons.Filled.BarChart,
                unselectedIcon = Icons.Outlined.BarChart,
                testTag = "nav_tab_history",
            ),
            NavTab(
                route = SettingsRoute,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_tab_settings",
            ),
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateToTab: (Any) -> Unit = { targetRoute ->
        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    PersistentTopSpeedBar(
                        liveState = liveState,
                        speedUnit = preferences.speedUnit,
                    )

                    NavHost(
                        navController = navController,
                        startDestination = LiveRoute,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable<LiveRoute> {
                            LiveMeterScreen(
                                liveState = liveState,
                                preferences = preferences,
                                onToggleNotification = viewModel::setLiveNotificationEnabled,
                                onUpdateDataLimit = viewModel::updateDataLimitConfig,
                                onPermissionGranted = viewModel::startServiceIfPermitted,
                            )
                        }
                        composable<TestRoute> {
                            SpeedTestScreen(
                                testState = speedTestState,
                                speedUnit = preferences.speedUnit,
                                recentTests = recentSpeedTests,
                                onStartTest = viewModel::startSpeedTest,
                                onStopTest = viewModel::stopSpeedTest,
                                onClearTests = viewModel::clearSpeedTests,
                            )
                        }
                        composable<HistoryRoute> {
                            HistoryScreen(
                                liveState = liveState,
                                preferences = preferences,
                                dailyUsageList = dailyUsageList,
                                monthlySummaryList = monthlySummaryList,
                                topAppsState = topAppsState,
                                onSelectTopAppsPeriod = viewModel::setTopAppsPeriod,
                                onRefreshTopApps = viewModel::refreshTopApps,
                                onGrantUsagePermission = viewModel::openUsageAccessSettings,
                                onUpdateDataLimit = viewModel::updateDataLimitConfig,
                                onClearHistory = viewModel::clearUsageHistory,
                            )
                        }
                        composable<SettingsRoute> {
                            val context = androidx.compose.ui.platform.LocalContext.current
                            SettingsScreen(
                                preferences = preferences,
                                quotaStatus = liveState.quotaStatus,
                                snackbarHostState = snackbarHostState,
                                onSetSpeedUnit = viewModel::setSpeedUnit,
                                onSetLiveNotification = viewModel::setLiveNotificationEnabled,
                                onSetShowUsageInNotif = viewModel::setShowUsageInNotification,
                                onSetQuietWhenOffline = viewModel::setQuietWhenOffline,
                                onSetStatusBarSpeedMode = viewModel::setStatusBarSpeedMode,
                                onSetAutoStartOnBoot = viewModel::setAutoStartOnBoot,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetAppLanguage = { language ->
                                    viewModel.setAppLanguage(language)
                                    LocaleHelper.applyLanguage(context, language)
                                },
                                onSetDataLimitEnabled = viewModel::setDataLimitEnabled,
                                onUpdateDataLimitConfig = viewModel::updateDataLimitConfig,
                                onResetAlertCycle = viewModel::resetAlertCycle,
                                onResetSessionPeaks = viewModel::resetSessionPeaks,
                                onExitApp = {
                                    viewModel.exitAppCompletely {
                                        (context as? Activity)?.finishAndRemoveTask()
                                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                                            { kotlin.system.exitProcess(0) },
                                            250L,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersistentTopSpeedBar(
    liveState: LiveSpeedState,
    speedUnit: SpeedUnit,
) {
    val dotColor = when (liveState.networkType) {
        NetworkType.WIFI -> MaterialTheme.colorScheme.primary
        NetworkType.CELLULAR -> MaterialTheme.colorScheme.tertiary
        NetworkType.ETHERNET -> MaterialTheme.colorScheme.secondary
        NetworkType.VPN -> MaterialTheme.colorScheme.primary
        NetworkType.OFFLINE -> MaterialTheme.colorScheme.error
    }
    val downText = SpeedFormatter.formatSpeed(liveState.downloadBytesPerSec, speedUnit)
    val upText = SpeedFormatter.formatSpeed(liveState.uploadBytesPerSec, speedUnit)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(dotColor, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "↓ $downText",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = TelemetryMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "↑ $upText",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = TelemetryMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                ),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}
