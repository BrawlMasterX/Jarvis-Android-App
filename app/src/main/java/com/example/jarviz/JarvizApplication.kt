package com.example.jarviz

import android.app.Activity
import android.app.Application
import android.os.Bundle
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class JarvizApplication : Application(), Application.ActivityLifecycleCallbacks {

    private var activityReferences = 0
    private var isActivityChangingConfigurations = false

    override fun onCreate() {
        super.onCreate()
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this)
        registerActivityLifecycleCallbacks(this)
        NotificationHelper.createNotificationChannel(this)
        // Nutzerdefinierte Tasker-Tools (Intent-Trigger) aus den Einstellungen laden —
        // danach stehen sie automatisch in Registry, Prompt und Parser.
        com.example.jarviz.tools.TaskerStore.registerAll(this)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityStarted(activity: Activity) {
        if (activityReferences == 0 && !isActivityChangingConfigurations) {
            AppState.isAppInForeground = true
        }
        activityReferences++
    }

    override fun onActivityResumed(activity: Activity) {
        AppState.isAppInForeground = true
    }

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityStopped(activity: Activity) {
        isActivityChangingConfigurations = activity.isChangingConfigurations
        activityReferences--
        if (activityReferences == 0 && !isActivityChangingConfigurations) {
            AppState.isAppInForeground = false
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {}
}
