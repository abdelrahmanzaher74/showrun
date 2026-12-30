package io.github.abdelrahmanzaher74.showrun

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.abdelrahmanzaher74.showrun.ui.ShowRunNavigation
import io.github.abdelrahmanzaher74.showrun.ui.ShowRunTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { ShowRunTheme { ShowRunNavigation() } }
    }
}
