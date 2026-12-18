package com.streambd.iptv

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.messaging.FirebaseMessaging
import com.streambd.iptv.ui.adaptive.isLowEndHardware
import com.streambd.iptv.ui.components.UpdateDialog
import com.streambd.iptv.ui.navigation.AppNavigation
import com.streambd.iptv.ui.theme.StreamBDPlayerTheme
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.PlaylistChannelsViewModel
import com.streambd.iptv.ui.viewmodels.PlaylistViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import com.streambd.iptv.utils.DeviceType
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()
    private val tmdbViewModel: TmdbViewModel by viewModels()
    private val playlistChannelsViewModel: PlaylistChannelsViewModel by viewModels()

    // Created through the ViewModelStore (not remember {}) so onCleared()
    // runs and viewModelScope is cancelled with the Activity. A remember {}
    // instance leaks its coroutines and loses state on recreation.
    private val playlistViewModel: PlaylistViewModel by viewModels {
        viewModelFactory {
            initializer { PlaylistViewModel(applicationContext) }
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.d("MainActivity", "POST_NOTIFICATIONS granted: $granted")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Status bar stays visible on every screen; only the player
        // hides system bars (see PlayerWindowEffect), restoring on exit.
        // Explicitly show it here: merely removing the old hide call
        // left the bar hidden/black-on-black on device, because the
        // immersive transient-bars behaviour and light-bar appearance
        // persisted. Force default behaviour + white icons on dark.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        // INSTALL CONSCRYPT FIRST — before any network client is created.
        try {
            val conscryptProvider = org.conscrypt.Conscrypt.newProvider()
            java.security.Security.insertProviderAt(conscryptProvider, 1)
            Log.d(
                "MainActivity",
                "Conscrypt installed as top TLS provider — " +
                    "top provider is now " +
                    java.security.Security.getProviders().firstOrNull()?.name
            )
        } catch (t: Throwable) {
            Log.e("MainActivity", "Conscrypt install failed", t)
        }

        com.streambd.iptv.utils.RemoteConfigManager.init()
        mainViewModel.initTvMode(applicationContext)
        mainViewModel.fetchAddons(applicationContext)

        // Ask for POST_NOTIFICATIONS on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: Exception) {}
        }

        // ─────────────────────────────────────────────────────────────────────
        // High-performance Coil ImageLoader (tuned for mobile & weak TV boxes)
        //  • Strict TLS validation (UnsafeOkHttpClient.safe) + browser UA fallback
        //  • Bounded memory cache (14% on low-RAM / TV boxes, 22% on phones)
        //  • 64 MB disk cache + ignore missing CDN Cache-Control headers
        //  • RGB_565 for opaque bitmaps (halves RAM usage on 1–2 GB TV boxes)
        //  • Crossfade disabled on TV / low-end boxes for instant D-pad scrolling
        // ─────────────────────────────────────────────────────────────────────
        val lowEnd = isLowEndHardware(applicationContext)
        val isTv = DeviceType.isTv(applicationContext)
        val imageLoader = ImageLoader.Builder(applicationContext)
            .okHttpClient {
                com.streambd.iptv.utils.UnsafeOkHttpClient.safe.newBuilder()
                    .addInterceptor { chain ->
                        val req = chain.request()
                        val newReq = req.newBuilder()
                            .header(
                                "User-Agent",
                                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                                    "AppleWebKit/537.36 (KHTML, like Gecko) " +
                                    "Chrome/120.0.0.0 Safari/537.36"
                            )
                            .header("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
                            .build()
                        var response = chain.proceed(newReq)
                        if (response.code == 403) {
                            response.close()
                            val retryReq = req.newBuilder()
                                .removeHeader("User-Agent")
                                .header("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
                                .build()
                            response = chain.proceed(retryReq)
                        }
                        response
                    }
                    .build()
            }
            .memoryCache {
                MemoryCache.Builder(applicationContext)
                    .maxSizePercent(if (lowEnd || isTv) 0.14 else 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(applicationContext.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(if (lowEnd) 48L * 1024 * 1024 else 80L * 1024 * 1024)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .apply {
                if (lowEnd || isTv) crossfade(false) else crossfade(150)
            }
            .build()
        Coil.setImageLoader(imageLoader)

        // Subscribe to FCM topic for live match notifications
        try {
            FirebaseMessaging.getInstance().subscribeToTopic("all_users")
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d("FCM", "Subscribed to all_users topic successfully!")
                    }
                }
        } catch (_: Exception) {}

        setContent {
            var latestAvailableRelease by remember {
                mutableStateOf<com.streambd.iptv.utils.GitHubRelease?>(null)
            }
            var showUpdateDialog by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            val checkUpdate = { showToastIfLatest: Boolean ->
                scope.launch {
                    try {
                        if (showToastIfLatest) {
                            android.widget.Toast.makeText(
                                applicationContext,
                                "Checking for updates…",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                        val pInfo = packageManager.getPackageInfo(packageName, 0)
                        val currentVersion = pInfo.versionName ?: ""
                        val update = com.streambd.iptv.utils.UpdateManager
                            .checkForUpdate(currentVersion)
                        if (update != null) {
                            latestAvailableRelease = update
                            showUpdateDialog = true
                        } else {
                            latestAvailableRelease = null
                            if (showToastIfLatest) {
                                android.widget.Toast.makeText(
                                    applicationContext,
                                    "You are on the latest version!",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            LaunchedEffect(Unit) {
                checkUpdate(false)
            }

            StreamBDPlayerTheme {
                Surface(
                    // Content starts below the status bar on every screen.
                    // Edge-to-edge is enforced on Android 15+, so without
                    // this the UI draws behind the status bar. In the
                    // player the bars are hidden, the inset is 0, and
                    // playback stays full-screen. Child headers that also
                    // call statusBarsPadding() get the consumed inset (0),
                    // so there is no double padding.
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        mainViewModel = mainViewModel,
                        tmdbViewModel = tmdbViewModel,
                        playlistViewModel = playlistViewModel,
                        playlistChannelsViewModel = playlistChannelsViewModel,
                        hasUpdateAvailable = latestAvailableRelease != null,
                        onCheckUpdate = {
                            if (latestAvailableRelease != null) {
                                showUpdateDialog = true
                            } else {
                                checkUpdate(true)
                            }
                        }
                    )

                    val activeRelease = latestAvailableRelease
                    if (showUpdateDialog && activeRelease != null) {
                        UpdateDialog(
                            release = activeRelease,
                            onDismiss = { showUpdateDialog = false },
                            onUpdate = {
                                com.streambd.iptv.utils.UpdateManager.startDownload(
                                    applicationContext,
                                    activeRelease
                                )
                                showUpdateDialog = false
                            }
                        )
                    }
                }
            }
        }
    }
}
