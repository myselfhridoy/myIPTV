package com.streambd.iptv.utils

import android.content.Context
import android.os.Build
import androidx.annotation.LayoutRes
import com.streambd.iptv.R

/**
 * Decides whether a playback surface is rendered with a [android.view.SurfaceView]
 * (`surface_view`) or a [android.view.TextureView] (`texture_view`).
 *
 * Why this exists
 * ---------------
 * The app used `texture_view` everywhere. A TextureView receives every decoded
 * frame as a GPU texture: the compositor copies each 1080p frame into app GPU
 * memory and then composites it through the normal view pipeline. On a weak
 * SoC (Amlogic S905W/Mali-450 class TV boxes, which is exactly what this app
 * runs on) that copy is a measurable per-frame cost, and it competes with the
 * Compose UI for the same GPU.
 *
 * A SurfaceView gets the decoder output composited directly by SurfaceFlinger —
 * no copy, no per-frame upload — which is the fastest path Android offers.
 *
 * The reason it was not used before is that SurfaceView historically breaks
 * under view alpha/rounded-corner clipping and is fragile in Picture-in-Picture
 * on old Android versions. Both are handled now:
 *
 *  - `PlayerRevealContainer` fades with a black scrim on top of the content
 *    instead of an alpha transform, so the fade is surface-independent.
 *  - Cinema mode only applies rounded clipping on the TextureView path.
 *  - TV devices (no PiP) and Android 10+ phones (PiP handled by the platform)
 *    use SurfaceView; Android 8–9 phones keep TextureView for PiP safety.
 *
 * If any specific device misbehaves on the field, flipping [mode] to
 * [MODE_TEXTURE_VIEW] restores the previous behaviour globally — no other code
 * needs to change.
 */
object PlayerSurfacePolicy {

    /** Automatic selection (default). */
    const val MODE_AUTO = 0

    /** Force the legacy TextureView path. */
    const val MODE_TEXTURE_VIEW = 1

    /** Force SurfaceView. */
    const val MODE_SURFACE_VIEW = 2

    @Volatile
    var mode: Int = MODE_AUTO

    @Volatile
    private var logged: Boolean = false

    fun useSurfaceView(context: Context): Boolean {
        val result = resolve(context)
        if (!logged) {
            logged = true
            // One line per process, so a field report ("video is behind the
            // controls" / "black flash on zap") can be matched to the surface
            // path that device actually took.
            android.util.Log.i(
                "PlayerSurfacePolicy",
                "surface=" + (if (result) "surface_view" else "texture_view") +
                    " mode=" + mode +
                    " sdk=" + Build.VERSION.SDK_INT +
                    " tv=" + DeviceType.isTv(context)
            )
        }
        return result
    }

    private fun resolve(context: Context): Boolean {
        when (mode) {
            MODE_SURFACE_VIEW -> return true
            MODE_TEXTURE_VIEW -> return false
        }
        // TV boxes never enter PiP and benefit the most from the zero-copy
        // path; Android 10+ handles SurfaceView inside PiP correctly.
        return DeviceType.isTv(context) || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }

    @LayoutRes
    fun playerLayoutRes(context: Context): Int =
        if (useSurfaceView(context)) R.layout.view_player_surface
        else R.layout.view_player_texture
}
