package dev.chantree.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.chantree.app
import dev.chantree.data.ThemeMode
import dev.chantree.data.targetLanguages
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val settings = LocalContext.current.app.settings
    val mode by settings.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
    val target by settings.targetLanguage.collectAsState(initial = "vi")
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Cài đặt") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Giao diện", style = MaterialTheme.typography.titleMedium)
            listOf(ThemeMode.SYSTEM to "Theo hệ thống", ThemeMode.LIGHT to "Sáng", ThemeMode.DARK to "Tối").forEach { (m, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { settings.setThemeMode(m) } }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == m, onClick = { scope.launch { settings.setThemeMode(m) } })
                    Text(label)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Dịch sang", style = MaterialTheme.typography.titleMedium)
            Text(
                "Dịch ngay trên máy (Google ML Kit). Lần đầu dịch từ mỗi ngôn ngữ sẽ tải gói khoảng 30 MB.",
                style = MaterialTheme.typography.bodySmall,
            )
            targetLanguages.forEach { (code, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { settings.setTargetLanguage(code) } }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = target == code, onClick = { scope.launch { settings.setTargetLanguage(code) } })
                    Text(label)
                }
            }
        }
    }
}
