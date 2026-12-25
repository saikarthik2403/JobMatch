package com.jobmatch.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.jobmatch.app.data.local.dao.ActionTaskDao
import com.jobmatch.app.data.local.dao.AiScoreCacheDao
import com.jobmatch.app.data.local.dao.AnswerBankDao
import com.jobmatch.app.data.local.dao.JobDao
import com.jobmatch.app.data.local.dao.ProfileDao
import com.jobmatch.app.data.local.dao.RunLogDao
import com.jobmatch.app.data.local.dao.TailoredApplicationDao
import com.jobmatch.app.data.local.dao.TrackerDao
import com.jobmatch.app.data.local.entity.ActionTaskEntity
import com.jobmatch.app.data.local.entity.AiScoreCacheEntity
import com.jobmatch.app.data.local.entity.AnswerBankEntity
import com.jobmatch.app.data.local.entity.JobEntity
import com.jobmatch.app.data.local.entity.ProfileEntity
import com.jobmatch.app.data.local.entity.RunLogEntity
import com.jobmatch.app.data.local.entity.TailoredApplicationEntity
import com.jobmatch.app.data.local.entity.TrackerEntity

@Database(
    entities = [
        ProfileEntity::class,
        JobEntity::class,
        TrackerEntity::class,
        AnswerBankEntity::class,
        ActionTaskEntity::class,
        RunLogEntity::class,
        AiScoreCacheEntity::class,
        TailoredApplicationEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class JobMatchDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun jobDao(): JobDao
    abstract fun trackerDao(): TrackerDao
    abstract fun answerBankDao(): AnswerBankDao
    abstract fun actionTaskDao(): ActionTaskDao
    abstract fun runLogDao(): RunLogDao
    abstract fun aiScoreCacheDao(): AiScoreCacheDao
    abstract fun tailoredApplicationDao(): TailoredApplicationDao
}
