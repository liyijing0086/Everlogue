package com.everlogue.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = lightColorScheme(
    primary = Color(0xFF315E50),
    onPrimary = Color.White,
    secondary = Color(0xFF87694B),
    background = Color(0xFFF7F5EF),
    surface = Color(0xFFFFFCF6)
)

@Composable
fun EverlogueTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
