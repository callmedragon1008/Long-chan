package dev.chantree.ui.media

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil3.compose.SubcomposeAsyncImage
import androidx.compose.ui.res.stringResource
import dev.chantree.R
import dev.chantree.app
import dev.chantree.ui.common.UiText
import dev.chantree.ui.common.resolve
import dev.chantree.data.ChanApi
import dev.chantree.data.Post
import dev.chantree.data.mediaUrl

@Composable
fun MediaViewer(board: String, thread: Long, startPost: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val media = remember { ctx.app.threadCache[board to thread].orEmpty().filter { it.hasMedia } }
    val start = media.indexOfFirst { it.no == startPost }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { media.size }

    val downloadingMsg = stringResource(R.string.downloading)
    val permissionMsg = stringResource(R.string.download_permission)
    var pendingDownload by remember { mutableStateOf<Post?>(null) }
    fun download(post: Post) {
        val url = mediaUrl(board, post) ?: return
        enqueueDownload(ctx, url, downloadFileName(post))
        Toast.makeText(ctx, downloadingMsg, Toast.LENGTH_SHORT).show()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val p = pendingDownload
        pendingDownload = null
        if (granted && p != null) download(p)
        else if (!granted) Toast.makeText(ctx, permissionMsg, Toast.LENGTH_SHORT).show()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (media.isEmpty()) {
            Text(stringResource(R.string.no_media), color = Color.White, modifier = Modifier.align(Alignment.Center))
        } else {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 0) { page ->
                val post = media[page]
                val url = mediaUrl(board, post) ?: return@HorizontalPager
                if (post.isVideo) VideoPage(url, active = pager.currentPage == page) else ZoomableImage(url, post)
            }
        }
        // Compact top bar: back, position, download. Nothing at the bottom, so player controls stay clear.
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White) }
            Text(
                if (media.isEmpty()) "" else "${pager.currentPage + 1}/${media.size}",
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (media.isNotEmpty()) {
                IconButton(onClick = {
                    val post = media[pager.currentPage]
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        pendingDownload = post
                        permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else download(post)
                }) { Icon(Icons.Default.Download, stringResource(R.string.download), tint = Color.White) }
            }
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
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                })
            }
            .pointerInput(Unit) {
                // Consume only while pinching or zoomed in; at 1x a one-finger drag goes to the pager.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                            val maxX = size.width * (scale - 1f) / 2f
                            val maxY = size.height * (scale - 1f) / 2f
                            val next = offset + event.calculatePan()
                            offset = if (scale == 1f) Offset.Zero
                            else Offset(next.x.coerceIn(-maxX, maxX), next.y.coerceIn(-maxY, maxY))
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(url: String, active: Boolean) {
    val ctx = LocalContext.current
    var error by remember(url) { mutableStateOf<UiText?>(null) }
    val player = remember(url) {
        // Same OkHttp stack (and User-Agent) as the API and images.
        val dataSource = OkHttpDataSource.Factory(ChanApi.defaultClient).setUserAgent(ChanApi.userAgent)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ctx).setDataSourceFactory(dataSource))
            .build().apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = Player.REPEAT_MODE_ONE
                addListener(object : Player.Listener {
                    override fun onPlayerError(e: PlaybackException) {
                        val detail = e.cause?.message ?: e.message ?: ""
                        error = if (detail.contains("429")) UiText(R.string.video_rate_limited)
                        else UiText(R.string.video_error, listOf(e.errorCodeName, detail))
                    }
                })
                prepare()
            }
    }
    LaunchedEffect(player, active) { player.playWhenReady = active }

    // Pause when the app goes to the background or the screen locks.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) player.pause() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { PlayerView(it).apply { setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS) } },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )
        error?.let {
            Column(
                Modifier.align(Alignment.Center).background(Color(0xCC000000)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(it.resolve(), color = Color.White, textAlign = TextAlign.Center)
                Button(onClick = { error = null; player.prepare(); player.playWhenReady = true },
                    modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}
