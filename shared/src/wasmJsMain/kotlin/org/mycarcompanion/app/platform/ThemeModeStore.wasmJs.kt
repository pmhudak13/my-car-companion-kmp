package org.mycarcompanion.app.platform

// localStorage throws in private browsing; the choice then lasts only for the session.
private fun readThemeMode(): String? =
    js("(function(){try{return localStorage.getItem('mcc_theme_mode');}catch(e){return null;}})()")

private fun writeThemeMode(value: String): Unit =
    js("(function(){try{localStorage.setItem('mcc_theme_mode', value);}catch(e){}})()")

actual fun loadThemeMode(): String? = readThemeMode()

actual fun saveThemeMode(value: String) = writeThemeMode(value)
