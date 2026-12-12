package dev.chantree.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageQualityTest {
    private fun post(ext: String?, fsize: Long? = 300_000, spoiler: Int? = null) =
        Post(no = 1, time = 0, tim = 123, ext = ext, fsize = fsize, spoiler = spoiler)

    @Test fun wifiModeLoadsOnUnmeteredOnly() {
        assertEquals(true, shouldLoadFullImage(FullImageMode.WIFI, metered = false, post(".jpg")))
        assertEquals(false, shouldLoadFullImage(FullImageMode.WIFI, metered = true, post(".jpg")))
    }

    @Test fun alwaysAndNever() {
        assertEquals(true, shouldLoadFullImage(FullImageMode.ALWAYS, metered = true, post(".png")))
        assertEquals(false, shouldLoadFullImage(FullImageMode.NEVER, metered = false, post(".png")))
    }

    @Test fun onlyStillImages() {
        listOf(".gif", ".webm", ".mp4", null).forEach {
            assertEquals(it, false, shouldLoadFullImage(FullImageMode.ALWAYS, metered = false, post(it)))
        }
        assertEquals(true, shouldLoadFullImage(FullImageMode.ALWAYS, metered = false, post(".webp")))
    }

    @Test fun androidDataSaverBlocksFullImages() {
        assertEquals(false, shouldLoadFullImage(FullImageMode.ALWAYS, metered = false, post(".jpg"), systemDataSaver = true))
        assertEquals(false, shouldLoadFullImage(FullImageMode.WIFI, metered = false, post(".jpg"), systemDataSaver = true))
    }

    @Test fun skipsSpoilersAndHugeFiles() {
        assertEquals(false, shouldLoadFullImage(FullImageMode.ALWAYS, metered = false, post(".jpg", spoiler = 1)))
        assertEquals(false, shouldLoadFullImage(FullImageMode.ALWAYS, metered = false, post(".png", fsize = 6_000_000)))
        assertEquals(true, shouldLoadFullImage(FullImageMode.ALWAYS, metered = false, post(".png", fsize = null)))
    }
}
