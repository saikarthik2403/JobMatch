package com.jobmatch.app.ui.navigation

object Routes {
    const val ONBOARDING = "onboarding"
    const val TODAY = "today"
    const val ALL_JOBS = "jobs"
    const val ACTION_CENTER = "action"
    const val TRACKER = "tracker"
    const val INSIGHTS = "insights"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val JOB_DETAIL = "job/{jobId}"

    fun jobDetail(jobId: String): String = "job/${android.net.Uri.encode(jobId)}"
}
