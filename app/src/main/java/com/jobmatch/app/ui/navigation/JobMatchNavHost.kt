package com.jobmatch.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jobmatch.app.ui.components.JobMatchLogo
import com.jobmatch.app.ui.screens.action.ActionCenterScreen
import com.jobmatch.app.ui.screens.detail.JobDetailScreen
import com.jobmatch.app.ui.screens.insights.InsightsScreen
import com.jobmatch.app.ui.screens.jobs.AllJobsScreen
import com.jobmatch.app.ui.screens.onboarding.OnboardingScreen
import com.jobmatch.app.ui.screens.profile.ProfileScreen
import com.jobmatch.app.ui.screens.settings.SettingsScreen
import com.jobmatch.app.ui.screens.today.TodayScreen
import com.jobmatch.app.ui.screens.tracker.TrackerScreen

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.TODAY, "Home", Icons.Outlined.Home),
    BottomTab(Routes.ALL_JOBS, "Jobs", Icons.Outlined.WorkOutline),
    BottomTab(Routes.TRACKER, "Tracker", Icons.Outlined.ViewKanban),
    BottomTab(Routes.ACTION_CENTER, "Actions", Icons.Outlined.Bolt)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobMatchNavHost(
    startDestination: String
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val showChrome = currentRoute in bottomTabs.map { it.route }

    Scaffold(
        contentWindowInsets = if (showChrome) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
        topBar = {
            if (showChrome) {
                val title = bottomTabs.firstOrNull { it.route == currentRoute }?.label ?: "JobMatch"
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            JobMatchLogo(size = 28.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (currentRoute == Routes.TODAY) "JobMatch" else title,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { navController.navigate(Routes.PROFILE) }) {
                            Icon(Icons.Outlined.Person, contentDescription = "Profile")
                        }
                        IconButton(onClick = { navController.navigate(Routes.SETTINGS) }) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (showChrome) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = if (showChrome) Modifier.padding(padding) else Modifier,
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(150)) }
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(Routes.TODAY) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.TODAY) {
                TodayScreen(
                    onJobClick = { jobId -> navController.navigate(Routes.jobDetail(jobId)) },
                    onOpenActionCenter = {
                        navController.navigate(Routes.ACTION_CENTER) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenProfile = { navController.navigate(Routes.PROFILE) },
                    onOpenAllJobs = {
                        navController.navigate(Routes.ALL_JOBS) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(Routes.ALL_JOBS) {
                AllJobsScreen(
                    onJobClick = { jobId -> navController.navigate(Routes.jobDetail(jobId)) }
                )
            }
            composable(Routes.ACTION_CENTER) {
                ActionCenterScreen(
                    onJobClick = { jobId -> navController.navigate(Routes.jobDetail(jobId)) }
                )
            }
            composable(Routes.TRACKER) {
                TrackerScreen(
                    onJobClick = { jobId -> navController.navigate(Routes.jobDetail(jobId)) }
                )
            }
            composable(Routes.INSIGHTS) {
                InsightsScreen()
            }
            composable(Routes.PROFILE) {
                ProfileScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onDataDeleted = {
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
            composable(
                route = Routes.JOB_DETAIL,
                arguments = listOf(navArgument("jobId") { type = NavType.StringType })
            ) {
                JobDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenActionCenter = { navController.navigate(Routes.ACTION_CENTER) }
                )
            }
        }
    }
}
