package com.streambd.iptv.ui.adaptive

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.streambd.iptv.utils.DeviceType

/** Material window-width buckets (same breakpoints as the M3 guidelines). */
enum class WindowWidthClass {
    Compact,   // < 600dp   — phones (portrait)
    Medium,    // 600–839dp — tablets, phones (landscape)
    Expanded;  // ≥ 840dp   — large tablets, TVs

    companion object {
        fun fromDp(widthDp: Int): WindowWidthClass = when {
            widthDp < 600 -> Compact
            widthDp < 840 -> Medium
            else -> Expanded
        }
    }
}

/** What kind of device we are on. Decided once per process (see DeviceType). */
enum class FormFactor { Phone, Tablet, Tv }

/** Which top-level navigation pattern fits the device. */
enum class NavigationStyle {
    BottomBar,  // phones
    Rail,       // tablets
    Drawer      // TV / D-pad devices (collapsible left side rail)
}

/**
 * Single source of truth for "what device, window & performance tier is this?".
 *
 * [isLowEndDevice] detects constrained Android TV boxes (TX3 Mini, MXQ, H96,
 * 1–2 GB RAM Amlogic/Rockchip SoCs) and budget phones so the UI automatically
 * disables expensive animations, shimmers and bitmap crossfades for 60fps
 * butter-smooth D-pad and touch navigation.
 */
@Immutable
data class DeviceProfile(
    val formFactor: FormFactor,
    val widthClass: WindowWidthClass,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val isLandscape: Boolean,
    val isLowEndDevice: Boolean = false
) {
    val isTv: Boolean get() = formFactor == FormFactor.Tv
    val isTablet: Boolean get() = formFactor == FormFactor.Tablet
    val isPhone: Boolean get() = formFactor == FormFactor.Phone

    /** True when navigation is driven by a remote / D-pad (focus matters). */
    val usesDpad: Boolean get() = isTv

    /** True when animations and visual effects should stay lean & immediate. */
    val reduceMotion: Boolean get() = isLowEndDevice

    val navigationStyle: NavigationStyle
        get() = when (formFactor) {
            FormFactor.Phone -> NavigationStyle.BottomBar
            FormFactor.Tablet -> NavigationStyle.Rail
            FormFactor.Tv -> NavigationStyle.Drawer
        }

    companion object {
        /** Used by previews / when no provider is installed. */
        val Default = DeviceProfile(
            formFactor = FormFactor.Phone,
            widthClass = WindowWidthClass.Compact,
            screenWidthDp = 360,
            screenHeightDp = 800,
            isLandscape = false,
            isLowEndDevice = false
        )
    }
}

val LocalDeviceProfile = compositionLocalOf { DeviceProfile.Default }

/** Process-lifetime cache for the RAM/hardware tier probe. */
@Volatile
private var cachedLowEndDevice: Boolean? = null

fun isLowEndHardware(context: Context): Boolean {
    cachedLowEndDevice?.let { return it }
    val appCtx = context.applicationContext
    val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val lowRamFlag = am?.isLowRamDevice == true
    val memoryClassMb = am?.memoryClass ?: 256
    val totalRamMb = try {
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        info.totalMem / (1024L * 1024L)
    } catch (_: Throwable) {
        4096L
    }
    val cores = Runtime.getRuntime().availableProcessors()
    val isTv = DeviceType.isTv(appCtx)

    // Cheap TV boxes (TX3 Mini, MXQ, H96, S905W/S905X, Stick) typically have
    // 1–2 GB RAM, 4 low-clock Cortex-A53 cores and Mali-450/G31 GPUs.
    val result = lowRamFlag ||
        memoryClassMb <= 192 ||
        totalRamMb <= 2300L ||
        (isTv && (totalRamMb <= 3200L || cores <= 4))

    cachedLowEndDevice = result
    return result
}

/**
 * Builds the profile from DeviceType + ActivityManager + current Configuration.
 * Installed once, in StreamBDPlayerTheme.
 */
@Composable
fun rememberDeviceProfile(): DeviceProfile {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isTv = remember(context) { DeviceType.isTv(context) }
    val lowEnd = remember(context) { isLowEndHardware(context) }

    val width = config.screenWidthDp
    val height = config.screenHeightDp
    val smallest = config.smallestScreenWidthDp
    val landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    return remember(isTv, lowEnd, width, height, smallest, landscape) {
        DeviceProfile(
            formFactor = when {
                isTv -> FormFactor.Tv
                smallest >= 600 -> FormFactor.Tablet
                else -> FormFactor.Phone
            },
            widthClass = WindowWidthClass.fromDp(width),
            screenWidthDp = width,
            screenHeightDp = height,
            isLandscape = landscape,
            isLowEndDevice = lowEnd
        )
    }
}
