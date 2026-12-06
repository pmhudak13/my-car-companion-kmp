package org.mycarcompanion.app.platform

/** Device-local storage for the theme choice; null when nothing has been saved. */
expect fun loadThemeMode(): String?

expect fun saveThemeMode(value: String)
