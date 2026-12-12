package dev.chantree.ui.media

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri
import dev.chantree.data.ChanApi
import dev.chantree.data.Post

private val unsafeChars = Regex("""[\\/:*?"<>|\x00-\x1F]""")

/** File name to save a post's media as: original name when known, else the 4chan timestamp. */
fun downloadFileName(post: Post): String {
    val base = post.filename?.replace(unsafeChars, "_")?.trim()?.take(80)?.ifBlank { null } ?: post.tim.toString()
    return base + (post.ext ?: "")
}

/** Queues the file in Android's download manager, saved to Downloads/Long-chan. */
fun enqueueDownload(context: Context, url: String, fileName: String) {
    val request = DownloadManager.Request(url.toUri())
        .setTitle(fileName)
        .setDescription("Long-chan")
        .addRequestHeader("User-Agent", ChanApi.userAgent)
        .addRequestHeader("Referer", ChanApi.REFERER)
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Long-chan/$fileName")
    context.getSystemService(DownloadManager::class.java).enqueue(request)
}
