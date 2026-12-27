package com.streambd.iptv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.streambd.iptv.ui.StreamPlayApp
import com.streambd.iptv.ui.theme.StreamPlayColors
import com.streambd.iptv.ui.theme.StreamPlayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StreamPlayTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StreamPlayColors.Background
                ) {
                    StreamPlayApp()
                }
            }
        }
    }
}
