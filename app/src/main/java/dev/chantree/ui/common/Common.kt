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
import dev.chantree.text.Segment
import dev.chantree.text.parseComment

/** UI load state shared by all screens. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val data: T) : Load<T>
    data class Error(val message: String) : Load<Nothing>
}

/** "5 phút", "2 giờ", "3 ngày" from a unix time in seconds. */
fun relativeTime(epochSeconds: Long, nowMs: Long = System.currentTimeMillis()): String {
    val s = (nowMs / 1000 - epochSeconds).coerceAtLeast(0)
    return when {
        s < 60 -> "vừa xong"
        s < 3600 -> "${s / 60} phút"
        s < 86_400 -> "${s / 3600} giờ"
        s < 30 * 86_400 -> "${s / 86_400} ngày"
        else -> "${s / (30 * 86_400)} tháng"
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
        Button(onClick = onRetry) { Text("Thử lại") }
    }
}
