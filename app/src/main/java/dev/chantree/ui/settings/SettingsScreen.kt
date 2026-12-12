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
import androidx.compose.ui.res.stringResource
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import dev.chantree.R
import dev.chantree.data.FullImageMode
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
    val target by settings.targetLanguage.collectAsState(initial = "")
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
            listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark).forEach { (m, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { scope.launch { settings.setThemeMode(m) } }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == m, onClick = { scope.launch { settings.setThemeMode(m) } })
                    Text(stringResource(label))
                }
            }
            LanguagePicker()
            ImageQualityPicker()
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.translate_to), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.translate_info),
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

/** App language: follow the phone, or force English / Vietnamese (AppCompat per-app locales). */
@Composable
private fun LanguagePicker() {
    var current by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')) }
    Spacer(Modifier.height(20.dp))
    Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
    listOf("" to stringResource(R.string.language_system), "en" to "English", "vi" to "Tiếng Việt").forEach { (tag, label) ->
        val select = {
            current = tag
            AppCompatDelegate.setApplicationLocales(
                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
            )
        }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = select).padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = current == tag, onClick = select)
            Text(label)
        }
    }
}

/** Whether threads replace blurry thumbnails with original images. */
@Composable
private fun ImageQualityPicker() {
    val settings = LocalContext.current.app.settings
    val mode by settings.fullImageMode.collectAsState(initial = FullImageMode.WIFI)
    val scope = rememberCoroutineScope()
    Spacer(Modifier.height(20.dp))
    Text(stringResource(R.string.full_images), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.full_images_info), style = MaterialTheme.typography.bodySmall)
    listOf(
        FullImageMode.WIFI to R.string.full_images_wifi,
        FullImageMode.ALWAYS to R.string.full_images_always,
        FullImageMode.NEVER to R.string.full_images_never,
    ).forEach { (m, label) ->
        val select = { scope.launch { settings.setFullImageMode(m) }; Unit }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = select).padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = mode == m, onClick = select)
            Text(stringResource(label))
        }
    }
}
