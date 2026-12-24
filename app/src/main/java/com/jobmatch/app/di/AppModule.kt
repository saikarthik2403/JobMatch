package com.jobmatch.app.di

import android.content.Context
import androidx.room.Room
import com.jobmatch.app.core.security.KeystoreCrypto
import com.jobmatch.app.core.security.SecretCipher
import com.jobmatch.app.data.local.JobMatchDatabase
import com.jobmatch.app.data.local.dao.ActionTaskDao
import com.jobmatch.app.data.local.dao.AiScoreCacheDao
import com.jobmatch.app.data.local.dao.AnswerBankDao
import com.jobmatch.app.data.local.dao.JobDao
import com.jobmatch.app.data.local.dao.ProfileDao
import com.jobmatch.app.data.local.dao.RunLogDao
import com.jobmatch.app.data.local.dao.TailoredApplicationDao
import com.jobmatch.app.data.local.dao.TrackerDao
import com.jobmatch.app.data.remote.JobSource
import com.jobmatch.app.data.remote.adzuna.AdzunaApi
import com.jobmatch.app.data.remote.adzuna.AdzunaSource
import com.jobmatch.app.data.remote.arbeitnow.ArbeitnowApi
import com.jobmatch.app.data.remote.arbeitnow.ArbeitnowSource
import com.jobmatch.app.data.remote.ashby.AshbyApi
import com.jobmatch.app.data.remote.ashby.AshbySource
import com.jobmatch.app.data.remote.gemini.GeminiApi
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.data.remote.greenhouse.GreenhouseApi
import com.jobmatch.app.data.remote.greenhouse.GreenhouseSource
import com.jobmatch.app.data.remote.jsearch.JSearchApi
import com.jobmatch.app.data.remote.jsearch.JSearchSource
import com.jobmatch.app.data.remote.lever.LeverApi
import com.jobmatch.app.data.remote.lever.LeverSource
import com.jobmatch.app.data.remote.remotive.RemotiveApi
import com.jobmatch.app.data.remote.remotive.RemotiveSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            redactHeader("x-goog-api-key")
            redactHeader("X-RapidAPI-Key")
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides @Singleton
    fun provideAdzunaApi(client: OkHttpClient, json: Json): AdzunaApi =
        buildRetrofit(AdzunaSource.BASE_URL, client, json).create(AdzunaApi::class.java)

    @Provides @Singleton
    fun provideRemotiveApi(client: OkHttpClient, json: Json): RemotiveApi =
        buildRetrofit(RemotiveSource.BASE_URL, client, json).create(RemotiveApi::class.java)

    @Provides @Singleton
    fun provideGreenhouseApi(client: OkHttpClient, json: Json): GreenhouseApi =
        buildRetrofit(GreenhouseSource.BASE_URL, client, json).create(GreenhouseApi::class.java)

    @Provides @Singleton
    fun provideLeverApi(client: OkHttpClient, json: Json): LeverApi =
        buildRetrofit(LeverSource.BASE_URL, client, json).create(LeverApi::class.java)

    @Provides @Singleton
    fun provideAshbyApi(client: OkHttpClient, json: Json): AshbyApi =
        buildRetrofit(AshbySource.BASE_URL, client, json).create(AshbyApi::class.java)

    @Provides @Singleton
    fun provideArbeitnowApi(client: OkHttpClient, json: Json): ArbeitnowApi =
        buildRetrofit(ArbeitnowSource.BASE_URL, client, json).create(ArbeitnowApi::class.java)

    @Provides @Singleton
    fun provideJSearchApi(client: OkHttpClient, json: Json): JSearchApi =
        buildRetrofit(JSearchSource.BASE_URL, client, json).create(JSearchApi::class.java)

    @Provides @Singleton
    fun provideGeminiApi(client: OkHttpClient, json: Json): GeminiApi =
        buildRetrofit(GeminiService.BASE_URL, client, json).create(GeminiApi::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): JobMatchDatabase =
        Room.databaseBuilder(
            context,
            JobMatchDatabase::class.java,
            "jobmatch.db"
        ).fallbackToDestructiveMigration(false).build()

    @Provides fun provideProfileDao(db: JobMatchDatabase): ProfileDao = db.profileDao()
    @Provides fun provideJobDao(db: JobMatchDatabase): JobDao = db.jobDao()
    @Provides fun provideTrackerDao(db: JobMatchDatabase): TrackerDao = db.trackerDao()
    @Provides fun provideAnswerBankDao(db: JobMatchDatabase): AnswerBankDao = db.answerBankDao()
    @Provides fun provideActionTaskDao(db: JobMatchDatabase): ActionTaskDao = db.actionTaskDao()
    @Provides fun provideRunLogDao(db: JobMatchDatabase): RunLogDao = db.runLogDao()
    @Provides fun provideAiScoreCacheDao(db: JobMatchDatabase): AiScoreCacheDao = db.aiScoreCacheDao()
    @Provides fun provideTailoredApplicationDao(db: JobMatchDatabase): TailoredApplicationDao = db.tailoredApplicationDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds @Singleton abstract fun bindSecretCipher(impl: KeystoreCrypto): SecretCipher

    @Binds @IntoSet abstract fun bindAdzunaSource(impl: AdzunaSource): JobSource
    @Binds @IntoSet abstract fun bindRemotiveSource(impl: RemotiveSource): JobSource
    @Binds @IntoSet abstract fun bindGreenhouseSource(impl: GreenhouseSource): JobSource
    @Binds @IntoSet abstract fun bindLeverSource(impl: LeverSource): JobSource
    @Binds @IntoSet abstract fun bindAshbySource(impl: AshbySource): JobSource
    @Binds @IntoSet abstract fun bindArbeitnowSource(impl: ArbeitnowSource): JobSource
    @Binds @IntoSet abstract fun bindJSearchSource(impl: JSearchSource): JobSource
}
