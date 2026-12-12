package dev.chantree.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import dev.chantree.R
import dev.chantree.text.Segment
import dev.chantree.text.parseComment

/**
 * Text produced outside Compose (ViewModels) as a resource id plus arguments, so it is
 * resolved in the current app language at display time, even after a language switch.
 */
data class UiText(@StringRes val id: Int, val args: List<Any> = emptyList())

@Composable
fun UiText.resolve(): String = stringResource(id, *args.toTypedArray())

/** UI load state shared by all screens. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val data: T) : Load<T>
    data class Error(val message: UiText) : Load<Nothing>
}

/** "5 min", "2 h", "3 d" (localized) from a unix time in seconds. */
@Composable
fun relativeTime(epochSeconds: Long, nowMs: Long = System.currentTimeMillis()): String {
    val s = (nowMs / 1000 - epochSeconds).coerceAtLeast(0)
    return when {
        s < 60 -> stringResource(R.string.time_now)
        s < 3600 -> stringResource(R.string.time_minutes, (s / 60).toInt())
        s < 86_400 -> stringResource(R.string.time_hours, (s / 3600).toInt())
        s < 30 * 86_400 -> stringResource(R.string.time_days, (s / 86_400).toInt())
        else -> stringResource(R.string.time_months, (s / (30 * 86_400)).toInt())
    }
}

/** Plain text of an HTML snippet (name, subject, comment preview). */
fun htmlToPlain(html: String?): String = parseComment(html).joinToString("") {
    when (it) {
        is Segment.Text -> it.text
        is Segment.Quote -> ">>${it.no}"
        is Segment.CrossLink -> it.text
        is Segment.Url -> it.url
        Segment.LineBreak -> "\n"
    }
}

@Composable
fun LoadingBox() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
