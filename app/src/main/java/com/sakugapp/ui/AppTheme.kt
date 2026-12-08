// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sakugapp.data.AppTheme
import androidx.compose.ui.text.TextStyle

internal fun appColors(theme: AppTheme): ColorScheme = when (theme) {
    AppTheme.MIST -> themeColors(
        base = lightColorScheme(),
        background = 0xFFF7F8F6, surface = 0xFFFFFFFF, raised = 0xFFECEFEB,
        primary = 0xFF506358, onPrimary = 0xFFFFFFFF, selection = 0xFFDCE6DF, onSelection = 0xFF303633,
        text = 0xFF303633, muted = 0xFF606B63, divider = 0xFFD6DED7, outline = 0xFF74857A,
    )
    AppTheme.FRAME -> themeColors(
        base = darkColorScheme(),
        background = 0xFF111111, surface = 0xFF212121, raised = 0xFF2B2B2B,
        primary = 0xFFFFB900, onPrimary = 0xFF17130B, selection = 0xFFFFB900, onSelection = 0xFF17130B,
        text = 0xFFF3F3F3, muted = 0xFFA9A9A9, divider = 0xFF424242, outline = 0xFF8C8C8C,
    ).copy(inversePrimary = Color(0xFF684500))
    AppTheme.CUT -> themeColors(
        base = lightColorScheme(),
        background = 0xFFF4EFE5, surface = 0xFFFFFBF4, raised = 0xFFECE3D4,
        primary = 0xFFA83525, onPrimary = 0xFFFFFFFF, selection = 0xFFD6513B, onSelection = 0xFF14100C,
        text = 0xFF252623, muted = 0xFF625B51, divider = 0xFFCDBEAC, outline = 0xFF887965,
    ).copy(
        secondary = Color(0xFF3F60B6), onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDE6FC), onSecondaryContainer = Color(0xFF233B77),
        tertiary = Color(0xFF745807), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD7AE44), onTertiaryContainer = Color(0xFF252623),
        inversePrimary = Color(0xFFFFB5A5),
    )
}

private fun themeColors(
    base: ColorScheme, background: Long, surface: Long, raised: Long,
    primary: Long, onPrimary: Long, selection: Long, onSelection: Long,
    text: Long, muted: Long, divider: Long, outline: Long,
): ColorScheme = base.copy(
    primary = Color(primary), onPrimary = Color(onPrimary), primaryContainer = Color(selection), onPrimaryContainer = Color(onSelection),
    secondary = Color(primary), onSecondary = Color(onPrimary), secondaryContainer = Color(selection), onSecondaryContainer = Color(onSelection),
    tertiary = Color(primary), onTertiary = Color(onPrimary), tertiaryContainer = Color(raised), onTertiaryContainer = Color(text),
    background = Color(background), onBackground = Color(text), surface = Color(surface), onSurface = Color(text),
    surfaceVariant = Color(raised), onSurfaceVariant = Color(muted),
    surfaceContainerLowest = Color(background), surfaceContainerLow = Color(surface), surfaceContainer = Color(surface),
    surfaceContainerHigh = Color(raised), surfaceContainerHighest = Color(raised),
    surfaceBright = Color(raised), surfaceDim = Color(background), surfaceTint = Color(primary),
    outline = Color(outline), outlineVariant = Color(divider),
    inverseSurface = Color(text), inverseOnSurface = Color(background), inversePrimary = Color(selection),
)

internal fun appShapes(theme: AppTheme): Shapes {
    val radius = when (theme) {
        AppTheme.FRAME -> 6.dp
        AppTheme.MIST -> 16.dp
        AppTheme.CUT -> 4.dp
    }
    return Shapes(
        extraSmall = RoundedCornerShape(if (theme == AppTheme.MIST) 6.dp else radius),
        small = RoundedCornerShape(if (theme == AppTheme.MIST) 10.dp else radius),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape(if (theme == AppTheme.FRAME) 8.dp else radius),
        extraLarge = RoundedCornerShape(if (theme == AppTheme.MIST) 22.dp else radius),
    )
}

internal fun copyrightColor(light:Boolean)=if(light)Color(0xFF926000)else Color(0xFFFFD166)
internal fun artistColor(light:Boolean)=if(light)Color(0xFF7542B8)else Color(0xFFC59BFF)
internal fun scoreColor(light:Boolean)=if(light)Color(0xFFB52222)else Color(0xFFFF6868)
internal object Motion { const val navigation=200;const val chrome=200;const val search=340;const val controls=320;const val history=300;const val folder=280;const val press=150 }
internal object GridPolicy {
    fun options(smallestWidthDp:Int)=if(smallestWidthDp>=600)com.sakugapp.data.PreferenceRules.columnOptions else listOf(1,2,3,4,6)
    fun effective(requested:Int,smallestWidthDp:Int)=if(requested in options(smallestWidthDp))requested else if(requested in listOf(8,12))4 else 2
}
internal fun mediaTime(milliseconds:Long):String { val seconds=milliseconds.coerceAtLeast(0)/1000;return if(seconds>=3600)"%d:%02d:%02d".format(seconds/3600,seconds/60%60,seconds%60)else"%d:%02d".format(seconds/60,seconds%60) }

internal val LocalAppFontScale=staticCompositionLocalOf{1f}
internal val LocalAppTheme = compositionLocalOf { AppTheme.MIST }
// Only text-container insets shrink; media, icons and touch targets keep their dp sizes.
@Composable internal fun textInset(value:Dp)=value*LocalAppFontScale.current.coerceIn(0.75f,1f)
@Composable internal fun textButtonPadding(horizontal:Dp=12.dp)=PaddingValues(horizontal=textInset(horizontal),vertical=textInset(8.dp))
@Composable internal fun appTextSize(value:TextUnit)=value*LocalAppFontScale.current

private fun appTypography(scale:Float):Typography {
    fun TextStyle.resized()=copy(fontSize=fontSize*scale,lineHeight=lineHeight*scale)
    val t=Typography()
    return t.copy(displayLarge=t.displayLarge.resized(),displayMedium=t.displayMedium.resized(),displaySmall=t.displaySmall.resized(),
        headlineLarge=t.headlineLarge.resized(),headlineMedium=t.headlineMedium.resized(),headlineSmall=t.headlineSmall.resized(),
        titleLarge=t.titleLarge.resized(),titleMedium=t.titleMedium.resized(),titleSmall=t.titleSmall.resized(),
        bodyLarge=t.bodyLarge.resized(),bodyMedium=t.bodyMedium.resized(),bodySmall=t.bodySmall.resized(),
        labelLarge=t.labelLarge.resized(),labelMedium=t.labelMedium.resized(),labelSmall=t.labelSmall.resized())
}

@Composable fun SakugappTheme(theme: AppTheme, fontScale: Float = 1f, content: @Composable () -> Unit) {
    val activity=LocalActivity.current as? ComponentActivity
    val scale=fontScale.takeIf{it.isFinite()}?.coerceIn(0.75f,1.25f) ?: 1f
    val typography=remember(scale){appTypography(scale)}
    val colors = remember(theme) { appColors(theme) }
    val shapes = remember(theme) { appShapes(theme) }
    val light = theme.isLight
    DisposableEffect(activity,light,colors.background) {
        val style=if(light)SystemBarStyle.light(colors.background.toArgb(),colors.background.toArgb())else SystemBarStyle.dark(colors.background.toArgb())
        activity?.enableEdgeToEdge(statusBarStyle=style,navigationBarStyle=style)
        onDispose { }
    }
    CompositionLocalProvider(LocalAppFontScale provides scale,LocalAppTheme provides theme,LocalMinimumInteractiveComponentSize provides 48.dp){
        MaterialTheme(colorScheme=colors,typography=typography,shapes=shapes,content=content)
    }
}
