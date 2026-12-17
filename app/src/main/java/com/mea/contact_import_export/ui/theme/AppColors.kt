package com.mea.contact_import_export.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalDarkTheme = staticCompositionLocalOf { false }

/** Picks the light or dark variant of a color depending on the active theme. */
object AppColors {
    val surface: Color
        @Composable get() = if (LocalDarkTheme.current) Color(0xFF1B222C) else Color.White

    @Composable
    fun themed(light: Long, dark: Long): Color = Color(if (LocalDarkTheme.current) dark else light)
}
