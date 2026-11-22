package com.it342g02.vibecoder.edureach

import android.content.Context
import androidx.room.Room
import com.it342g02.vibecoder.edureach.data.Repository
import com.it342g02.vibecoder.edureach.data.local.AppDb
import com.it342g02.vibecoder.edureach.data.local.SessionStore
import com.it342g02.vibecoder.edureach.data.remote.AuthInterceptor
import com.it342g02.vibecoder.edureach.data.remote.EduReachApi
import com.it342g02.vibecoder.edureach.sync.SyncScheduler
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Hand-wired dependencies (no DI framework, to keep the project easy to read). */
class AppContainer(private val context: Context) {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    val session = SessionStore(context)

    private val db = Room.databaseBuilder(context, AppDb::class.java, "edureach.db").build()

    private val client = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(session))
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                // BASIC: method, URL, status only. Never log bodies (they contain passwords and tokens).
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            },
        )
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val api: EduReachApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(EduReachApi::class.java)

    val repo = Repository(api, db, session, json) {
        SyncScheduler.enqueueNow(context, session.wifiOnly)
    }

    fun startBackgroundSync() = SyncScheduler.schedulePeriodic(context, session.wifiOnly)
}
