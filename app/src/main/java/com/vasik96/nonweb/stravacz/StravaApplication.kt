package com.vasik96.nonweb.stravacz

import android.app.Application
import android.content.Context
import com.vasik96.nonweb.stravacz.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds the app-wide singletons. */
class StravaApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings by lazy { SettingsRepository(this, appScope) }

    override fun onCreate() {
        super.onCreate()
        settings // start reading the settings right away, so the first frame has the theme
    }
}

val Context.app: StravaApplication get() = applicationContext as StravaApplication
