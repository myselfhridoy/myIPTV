package com.streambd.iptv.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.WindowManager
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.streambd.iptv.ui.adaptive.FormFactor
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.adaptive.rememberDeviceProfile

/** Always true in PlayZ TV Midnight Glass dark mode. */
val LocalIsDarkTheme = staticCompositionLocalOf { true }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * StreamBD — PlayZ TV Midnight Navy Glass Theme:
 *  • Midnight Glass gradient (#1A1F2F → #131A2A → #0E1524) + Royal Electric Blue (#3A5BFE)
 *  • Floating capsule bottom bar (#1E2638) + bordered cards (#121A27 / #33FFFFFF)
 *  • Unified Jost typography via both MaterialTheme.typography and LocalTextStyle
 */
@Composable
fun StreamBDPlayerTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current

    val profile = rememberDeviceProfile()
    val darkTheme = true
    val colorScheme = ExpressiveDarkColorScheme

    val dimens = when (profile.formFactor) {
        FormFactor.Tv -> TvDimens
        FormFactor.Tablet -> TabletDimens
        FormFactor.Phone -> MobileDimens
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = context.findActivity()?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = Color.Transparent.toArgb()
                window.navigationBarColor = Color.Transparent.toArgb()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(
        LocalDeviceProfile provides profile,
        LocalDimens provides dimens,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides Typography.bodyMedium
            ) {
                content()
            }
        }
    }
}
