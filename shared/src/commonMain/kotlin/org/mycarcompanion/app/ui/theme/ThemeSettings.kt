package org.mycarcompanion.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mycarcompanion.app.platform.loadThemeMode
import org.mycarcompanion.app.platform.saveThemeMode

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** The user's Light / Dark / System choice from Settings, kept on the device. */
object ThemeSettings {
    var mode by mutableStateOf(ThemeMode.entries.find { it.name == loadThemeMode() } ?: ThemeMode.SYSTEM)
        private set

    fun select(newMode: ThemeMode) {
        mode = newMode
        saveThemeMode(newMode.name)
    }

    fun isDark(systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}
