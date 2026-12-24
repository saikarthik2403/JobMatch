package com.jobmatch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.core.datastore.AppSettings
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.ui.navigation.JobMatchNavHost
import com.jobmatch.app.ui.navigation.Routes
import com.jobmatch.app.ui.theme.JobMatchTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialSettings = runBlocking { preferencesRepository.settingsFlow.first() }
        val startRoute = if (initialSettings.onboardingCompleted) Routes.TODAY else Routes.ONBOARDING

        setContent {
            val settings by preferencesRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = initialSettings
            )
            JobMatchTheme(themeMode = settings.themeMode) {
                JobMatchNavHost(startDestination = startRoute)
            }
        }
    }
}
