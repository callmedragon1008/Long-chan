package dev.chantree

import android.app.Application
import android.content.Context
import android.os.Build
import android.webkit.WebSettings
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dev.chantree.data.ChanApi
import dev.chantree.data.Post
import dev.chantree.data.PostTranslator
import dev.chantree.data.Settings
import java.util.concurrent.ConcurrentHashMap

class LongChanApp : Application(), SingletonImageLoader.Factory {
    val api by lazy { ChanApi() }
    val settings by lazy { Settings(this) }
    val translator by lazy { PostTranslator() }

    override fun onCreate() {
        super.onCreate()
        // Look like the device's own browser (see ChanApi.userAgent).
        runCatching { WebSettings.getDefaultUserAgent(this) }
            .getOrNull()?.takeIf { it.isNotBlank() }
            ?.let { ChanApi.userAgent = it }
    }

    /** Last loaded posts per (board, thread), shared with the media viewer. */
    val threadCache = ConcurrentHashMap<Pair<String, Long>, List<Post>>()

    /** Images go through the shared OkHttp client (per-host limit + 429 retry). */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { ChanApi.defaultClient }))
                if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
            }
            .build()
}

val Context.app: LongChanApp get() = applicationContext as LongChanApp
