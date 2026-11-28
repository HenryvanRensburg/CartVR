package com.cartvr.app.widget

import androidx.compose.runtime.Composable
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import com.cartvr.app.ui.theme.DarkColors
import com.cartvr.app.ui.theme.LightColors

private val CartVrWidgetColors = ColorProviders(
    light = LightColors,
    dark = DarkColors
)

@Composable
fun CartVrGlanceTheme(content: @Composable () -> Unit) {
    GlanceTheme(colors = CartVrWidgetColors, content = content)
}
