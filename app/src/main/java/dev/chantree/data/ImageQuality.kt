package dev.chantree.data

/** When threads load the original image over 4chan's small, blurry thumbnail. */
enum class FullImageMode { ALWAYS, WIFI, NEVER }

private val stillImageExts = setOf(".jpg", ".jpeg", ".png", ".webp")
private const val MAX_INLINE_BYTES = 5_000_000L

/**
 * Whether a thread should show [post]'s original image instead of the thumbnail.
 * Only still images (GIF and video stay tap-to-open), never spoilers, never files over 5 MB,
 * and never while Android's Data Saver is on.
 */
fun shouldLoadFullImage(mode: FullImageMode, metered: Boolean, post: Post, systemDataSaver: Boolean = false): Boolean {
    if (systemDataSaver || post.ext !in stillImageExts || post.spoiler == 1) return false
    if ((post.fsize ?: 0) > MAX_INLINE_BYTES) return false
    return when (mode) {
        FullImageMode.ALWAYS -> true
        FullImageMode.WIFI -> !metered
        FullImageMode.NEVER -> false
    }
}
