package dev.chantree

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import dev.chantree.ui.AppNav
import dev.chantree.ui.theme.LongChanTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // null until the saved theme is read, so a fixed light/dark choice never flashes the system theme.
            val mode by app.settings.themeMode.collectAsState(initial = null)
            val current = mode ?: return@setContent
            LongChanTheme(current) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { AppNav() }
            }
        }
    }
}
