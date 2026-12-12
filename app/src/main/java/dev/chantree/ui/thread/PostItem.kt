package dev.chantree.ui.thread

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.chantree.R
import dev.chantree.data.Post
import dev.chantree.ui.common.resolve
import dev.chantree.data.thumbUrl
import android.net.ConnectivityManager
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import dev.chantree.app
import dev.chantree.data.FullImageMode
import dev.chantree.data.mediaUrl
import dev.chantree.data.shouldLoadFullImage
import dev.chantree.text.Line
import dev.chantree.text.Segment
import dev.chantree.text.parseComment
import dev.chantree.text.translatableLines
import dev.chantree.ui.common.htmlToPlain
import dev.chantree.ui.common.relativeTime
import dev.chantree.ui.theme.ChanColors
import dev.chantree.ui.theme.LocalChanColors

const val MAX_INDENT = 6

/** Drops lines that contain only an in-thread quote; the "replying to" chips already show them. */
fun stripQuoteOnlyLines(segs: List<Segment>): List<Segment> {
    val out = mutableListOf<Segment>()
    var i = 0
    while (i < segs.size) {
        val s = segs[i]
        val atLineStart = out.isEmpty() || out.last() == Segment.LineBreak
        val next = segs.getOrNull(i + 1)
        val lineEnds = next == null || next == Segment.LineBreak ||
            (next is Segment.Text && next.text.isBlank() && segs.getOrNull(i + 2).let { it == null || it == Segment.LineBreak })
        if (s is Segment.Quote && atLineStart && lineEnds) {
            i++
            while (i < segs.size && (segs[i] == Segment.LineBreak || (segs[i] as? Segment.Text)?.text?.isBlank() == true)) {
                if (segs[i] == Segment.LineBreak) { i++; break }
                i++
            }
            continue
        }
        out += s
        i++
    }
    while (out.lastOrNull() == Segment.LineBreak) out.removeAt(out.lastIndex)
    return out
}

@Composable
fun PostItem(
    board: String,
    post: Post,
    opNo: Long,
    depth: Int,
    isOp: Boolean,
    quotes: List<Long>,
    alsoUnder: List<Long>,
    collapsed: Boolean,
    hiddenReplies: Int,
    highlighted: Boolean,
    exists: (Long) -> Boolean,
    onToggle: () -> Unit,
    onJump: (Long) -> Unit,
    onMedia: (Long) -> Unit,
    translation: TrState? = null,
    showTranslated: Boolean = false,
    onTranslate: () -> Unit = {},
) {
    val chan = LocalChanColors.current
    val bg = if (highlighted) chan.highlight else Color.Transparent
    Row(
        Modifier.fillMaxWidth().background(bg).height(IntrinsicSize.Min).padding(start = 8.dp, end = 12.dp),
    ) {
        repeat(minOf(depth, MAX_INDENT)) { i ->
            val colorIndex = if (i == MAX_INDENT - 1) depth - 1 else i
            Box(Modifier.width(14.dp).fillMaxHeight()) {
                Box(
                    Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight()
                        .background(chan.depth[colorIndex % chan.depth.size].copy(alpha = 0.6f)),
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 4.dp, top = 10.dp, bottom = 8.dp)) {
            Header(post, isOp, collapsed, hiddenReplies, chan, onToggle)
            val chipQuotes = if (isOp) emptyList() else quotes
            if (chipQuotes.isNotEmpty()) QuoteChips(chipQuotes, opNo, exists, chan, onJump)
            if (!isOp && alsoUnder.isNotEmpty()) {
                Text(
                    stringResource(R.string.also_under, alsoUnder.joinToString(" ") { ">>$it" }),
                    style = MaterialTheme.typography.labelSmall,
                    color = chan.secondaryText,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (isOp && !post.sub.isNullOrBlank()) {
                Text(htmlToPlain(post.sub), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp))
            }
            Thumbnail(board, post, onMedia)
            val done = translation as? TrState.Done
            if (showTranslated && done != null) TranslatedBody(done.lines, chan) else Body(post, opNo, isOp, chan, onJump)
            TranslateButton(post, translation, showTranslated, chan, onTranslate)
        }
    }
}

@Composable
private fun TranslatedBody(lines: List<Line>, chan: ChanColors) {
    val text = buildAnnotatedString {
        lines.forEachIndexed { i, l ->
            if (i > 0) append('\n')
            withStyle(SpanStyle(color = if (l.greentext) chan.greentext else Color.Unspecified)) { append(l.text) }
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun TranslateButton(post: Post, tr: TrState?, shown: Boolean, chan: ChanColors, onClick: () -> Unit) {
    val translatable = remember(post.com) { translatableLines(parseComment(post.com)).any { it.translate } }
    if (!translatable) return
    val (label, enabled) = when {
        tr == TrState.Loading -> stringResource(R.string.translating) to false
        tr is TrState.Failed -> stringResource(R.string.translate_failed, tr.message.resolve()) to true
        shown && tr is TrState.Done -> stringResource(R.string.show_original) to true
        else -> stringResource(R.string.translate) to true
    }
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (tr is TrState.Failed) MaterialTheme.colorScheme.error else chan.secondaryText,
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp, horizontal = 2.dp),
    )
}

@Composable
private fun Header(post: Post, isOp: Boolean, collapsed: Boolean, hidden: Int, chan: ChanColors, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
        Text(
            htmlToPlain(post.name ?: "Anonymous"),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isOp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (isOp) Text(" OP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        val meta = buildList {
            post.id?.let { add("ID:$it") }
            post.countryName?.let { add(it) }
            add(relativeTime(post.time))
            add("No.${post.no}")
        }.joinToString(" · ")
        Text(" · $meta", style = MaterialTheme.typography.labelMedium, color = chan.secondaryText, maxLines = 1,
            modifier = Modifier.weight(1f, fill = false))
        if (collapsed && hidden > 0) {
            Spacer(Modifier.width(6.dp))
            Text("▸ " + pluralStringResource(R.plurals.replies_count, hidden, hidden), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuoteChips(quotes: List<Long>, opNo: Long, exists: (Long) -> Boolean, chan: ChanColors, onJump: (Long) -> Unit) {
    FlowRow(
        Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("↪", color = chan.secondaryText, style = MaterialTheme.typography.labelLarge)
        quotes.forEach { q ->
            val ok = q == opNo || exists(q)
            Text(
                if (q == opNo) ">>OP" else ">>$q",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (ok) chan.quote else chan.secondaryText.copy(alpha = 0.6f),
                textDecoration = if (ok) null else TextDecoration.LineThrough,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(if (ok) Modifier.clickable { onJump(q) } else Modifier)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun Thumbnail(board: String, post: Post, onMedia: (Long) -> Unit) {
    val url = thumbUrl(board, post) ?: return
    val w = (post.tnW ?: 125).coerceAtMost(180)
    val h = ((post.tnH ?: 125) * w / (post.tnW ?: 125).coerceAtLeast(1)).coerceAtMost(240)
    Box(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).clickable { onMedia(post.no) }) {
        if (post.spoiler == 1) {
            Box(Modifier.size(120.dp, 80.dp).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.spoiler_image), style = MaterialTheme.typography.labelMedium)
            }
        } else {
            AsyncImage(model = url, contentDescription = post.filename, contentScale = ContentScale.Crop,
                modifier = Modifier.size(w.dp, h.dp))
            // Original image drawn over the blurry thumbnail once it has loaded.
            val ctx = LocalContext.current
            val mode by ctx.app.settings.fullImageMode.collectAsState(initial = FullImageMode.NEVER)
            val cm = remember { ctx.getSystemService(ConnectivityManager::class.java) }
            val metered = cm?.isActiveNetworkMetered ?: true
            val dataSaver = cm?.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
            if (shouldLoadFullImage(mode, metered, post, dataSaver)) {
                AsyncImage(model = mediaUrl(board, post), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(w.dp, h.dp))
            }
        }
        if (post.isVideo) {
            Text("▶", color = Color.White, modifier = Modifier.align(Alignment.Center)
                .background(Color(0x99000000), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun Body(post: Post, opNo: Long, isOp: Boolean, chan: ChanColors, onJump: (Long) -> Unit) {
    var revealed by rememberSaveable(post.no) { mutableStateOf(false) }
    val segs = remember(post.com) { parseComment(post.com).let { if (isOp) it else stripQuoteOnlyLines(it) } }
    if (segs.isEmpty()) return
    val onSurface = MaterialTheme.colorScheme.onSurface
    val text: AnnotatedString = buildAnnotatedString {
        for (s in segs) when (s) {
            is Segment.Text -> {
                val hidden = s.spoiler && !revealed
                val style = SpanStyle(
                    color = when {
                        hidden -> onSurface
                        s.greentext -> chan.greentext
                        else -> Color.Unspecified
                    },
                    background = if (hidden) onSurface else Color.Unspecified,
                )
                if (hidden) {
                    withLink(LinkAnnotation.Clickable("spoiler") { revealed = true }) { withStyle(style) { append(s.text) } }
                } else withStyle(style) { append(s.text) }
            }
            is Segment.Quote -> withLink(
                LinkAnnotation.Clickable("q${s.no}", TextLinkStyles(SpanStyle(color = chan.quote, fontWeight = FontWeight.Medium))) { onJump(s.no) },
            ) { append(if (s.no == opNo) ">>${s.no} (OP)" else ">>${s.no}") }
            is Segment.CrossLink -> withStyle(SpanStyle(color = chan.quote)) { append(s.text) }
            is Segment.Url -> withLink(
                LinkAnnotation.Url(s.url, TextLinkStyles(SpanStyle(color = chan.quote, textDecoration = TextDecoration.Underline))),
            ) { append(s.url) }
            Segment.LineBreak -> append('\n')
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
}
