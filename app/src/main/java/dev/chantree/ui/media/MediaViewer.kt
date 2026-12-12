package dev.chantree.ui.media

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.SubcomposeAsyncImage
import dev.chantree.app
import dev.chantree.data.Post
import dev.chantree.data.mediaUrl

@Composable
fun MediaViewer(board: String, thread: Long, startPost: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val media = remember { ctx.app.threadCache[board to thread].orEmpty().filter { it.hasMedia } }
    val start = media.indexOfFirst { it.no == startPost }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { media.size }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (media.isEmpty()) {
            Text("Không có ảnh", color = Color.White, modifier = Modifier.align(Alignment.Center))
        } else {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 0) { page ->
                val post = media[page]
                val url = mediaUrl(board, post) ?: return@HorizontalPager
                if (post.isVideo) VideoPage(url, active = pager.currentPage == page) else ZoomableImage(url, post)
            }
            Text(
                "${pager.currentPage + 1}/${media.size} · ${media[pager.currentPage].filename ?: ""}${media[pager.currentPage].ext ?: ""}",
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
                    .background(Color(0x88000000)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color.White)
        }
    }
}

@Composable
private fun ZoomableImage(url: String, post: Post) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = post.filename,
        contentScale = ContentScale.Fit,
        loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2f
                })
            }
            .pointerInput(Unit) {
                // Only consume pan/zoom while zoomed or pinching, so the pager can still swipe at 1x.
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 6f)
                    if (newScale > 1f || zoom != 1f) {
                        scale = newScale
                        offset = if (scale == 1f) Offset.Zero else offset + pan
                    }
                }
            }
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(url: String, active: Boolean) {
    val ctx = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }
    player.playWhenReady = active
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { PlayerView(it).apply { this.player = player; setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS) } },
        modifier = Modifier.fillMaxSize(),
    )
}
