package com.jobmatch.app.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jobmatch.app.core.datastore.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var workScheduler: WorkScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val settings = preferencesRepository.settingsFlow.first()
                    workScheduler.scheduleDailySync(settings.dailyRunHour, settings.dailyRunMinute)
                }
                pendingResult.finish()
            }
        }
    }
}
