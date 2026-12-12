package dev.chantree

import android.app.Application
import android.content.Context
import dev.chantree.data.ChanApi
import dev.chantree.data.Post
import dev.chantree.data.PostTranslator
import dev.chantree.data.Settings
import java.util.concurrent.ConcurrentHashMap

class LongChanApp : Application() {
    val api by lazy { ChanApi() }
    val settings by lazy { Settings(this) }
    val translator by lazy { PostTranslator() }

    /** Last loaded posts per (board, thread), shared with the media viewer. */
    val threadCache = ConcurrentHashMap<Pair<String, Long>, List<Post>>()
}

val Context.app: LongChanApp get() = applicationContext as LongChanApp
