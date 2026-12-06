package org.mycarcompanion.app.platform

import android.content.Context
import android.content.SharedPreferences

private var prefs: SharedPreferences? = null

fun initThemeModeStore(context: Context) {
    prefs = context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
}

actual fun loadThemeMode(): String? = prefs?.getString("theme_mode", null)

actual fun saveThemeMode(value: String) {
    prefs?.edit()?.putString("theme_mode", value)?.apply()
}
