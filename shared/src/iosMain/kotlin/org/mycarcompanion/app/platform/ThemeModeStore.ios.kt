package org.mycarcompanion.app.platform

import platform.Foundation.NSUserDefaults

actual fun loadThemeMode(): String? = NSUserDefaults.standardUserDefaults.stringForKey("theme_mode")

actual fun saveThemeMode(value: String) {
    NSUserDefaults.standardUserDefaults.setObject(value, forKey = "theme_mode")
}
