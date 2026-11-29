package com.streambd.iptv.ui.components

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Configures the host Activity for immersive playback while preserving
 * app-wide edge-to-edge rendering (`decorFitsSystemWindows = false`) on exit
 * and in portrait player mode.
 */
@Composable
fun PlayerWindowEffect(
    flexible: Boolean = false,
    onPipChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    DisposableEffect(Unit) {
        val activity = context as? ComponentActivity

        val pipObserver = Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { info ->
            onPipChanged(info.isInPicturePipModeSafe())
        }
        activity?.addOnPictureInPictureModeChangedListener(pipObserver)

        val originalOrientation: Int? = activity?.requestedOrientation
        val window = activity?.window
        val originalBackground = window?.decorView?.background

        if (window != null) {
            window.setBackgroundDrawable(ColorDrawable(AndroidColor.BLACK))
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!flexible) applyImmersive(window, immersive = true)
        }

        if (flexible) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        onDispose {
            activity?.removeOnPictureInPictureModeChangedListener(pipObserver)

            if (activity != null) {
                activity.requestedOrientation = originalOrientation
                    ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }

            if (window != null) {
                // Keep edge-to-edge active so main screens never jump on return.
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setBackgroundDrawable(originalBackground)

                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false

                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
        }
    }

    if (flexible) {
        DisposableEffect(isLandscape) {
            val window = (context as? ComponentActivity)?.window
            if (window != null) applyImmersive(window, immersive = isLandscape)
            onDispose { }
        }
    }
}

fun setPipSourceRectHint(activity: ComponentActivity, view: View?) {
    if (view == null) return
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

    val location = IntArray(2)
    view.getLocationOnScreen(location)
    val rect = Rect(
        location[0],
        location[1],
        location[0] + view.width,
        location[1] + view.height
    )

    val params = activity.pictureInPictureParamsBuilder()
        .setSourceRectHint(rect)
        .setAspectRatio(android.util.Rational(16, 9))
        .build()
    activity.setPictureInPictureParams(params)
}

fun ComponentActivity.pictureInPictureParamsBuilder():
    android.app.PictureInPictureParams.Builder =
    android.app.PictureInPictureParams.Builder()

private fun applyImmersive(window: android.view.Window, immersive: Boolean) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    WindowCompat.setDecorFitsSystemWindows(window, false)
    if (immersive) {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
}

private fun androidx.core.app.PictureInPictureModeChangedInfo.isInPicturePipModeSafe(): Boolean =
    try {
        isInPictureInPictureMode
    } catch (_: Throwable) {
        false
    }
