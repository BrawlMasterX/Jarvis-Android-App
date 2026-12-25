package com.example.jarvis

import android.content.Context

object FolderSettings {
    private const val PREFS_NAME = "jarvis_folder_settings"

    fun isAlwaysExpanded(context: Context, folderName: String): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("expanded_$folderName", false)
    }

    fun setAlwaysExpanded(context: Context, folderName: String, expanded: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("expanded_$folderName", expanded)
            .apply()
    }
}
