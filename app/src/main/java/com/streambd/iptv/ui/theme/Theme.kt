package com.streambd.iptv.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.streambd.iptv.ui.adaptive.FormFactor
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.adaptive.rememberDeviceProfile

private val AppColorScheme = darkColorScheme(
    primary                = GraphiteAccent,
    onPrimary              = GraphiteOnAccent,
    primaryContainer       = GraphiteAccentContainer,
    onPrimaryContainer     = TextPrimary,

    secondary              = GraphiteSecondary,
    onSecondary            = GraphiteOnAccent,
    secondaryContainer     = GraphiteSurfaceHighest,
    onSecondaryContainer   = TextPrimary,

    tertiary               = SemanticRating,
    onTertiary             = GraphiteOnAccent,

    background             = GraphiteBackground,
    onBackground           = TextPrimary,

    surface                = GraphiteSurface,
    onSurface              = TextPrimary,
    surfaceVariant         = GraphiteSurfaceHigh,
    onSurfaceVariant       = TextSecondary,
    surfaceTint            = GraphiteAccent,

    outline                = GraphiteOutline,
    outlineVariant         = GraphiteSurfaceHighest,

    error                  = SemanticError,
    onError                = TextPrimary,

    inverseSurface         = TextPrimary,
    inverseOnSurface       = GraphiteBackground,
    scrim                  = GraphiteBackground
)

/** Finds the hosting Activity even when the Context is wrapped. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun StreamBDPlayerTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current

    val profile = rememberDeviceProfile()
    val dimens = when (profile.formFactor) {
        FormFactor.Tv -> TvDimens
        FormFactor.Tablet -> TabletDimens
        FormFactor.Phone -> MobileDimens
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = context.findActivity()?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = AppColorScheme.background.toArgb()
                window.navigationBarColor = GraphiteRail.toArgb()
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(
        LocalDeviceProfile provides profile,
        LocalDimens provides dimens
    ) {
        MaterialTheme(
            colorScheme = AppColorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
