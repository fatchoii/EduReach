package com.it342g02.vibecoder.edureach

import android.app.Application

class EduReachApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.startBackgroundSync()
    }
}
