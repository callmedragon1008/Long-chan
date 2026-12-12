package dev.chantree.tree

import dev.chantree.data.Post
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun post(no: Long, quotes: List<Long> = emptyList()) = Post(
    no = no,
    time = no,
    com = quotes.joinToString("<br>") { """<a href="#p$it" class="quotelink">&gt;&gt;$it</a>""" } + " text",
)

// OP 1; 2 quotes 1; 3 quotes 2; 4 quotes 2 and 3; 5 quotes 1 and 3; 6 quotes 999; 7 quotes 4.
private val fixture = listOf(
    post(1), post(2, listOf(1)), post(3, listOf(2)), post(4, listOf(2, 3)),
    post(5, listOf(1, 3)), post(6, listOf(999)), post(7, listOf(4)),
)

private fun chain(n: Int, fanIn: Int) = (1..n).map { no ->
    post(no.toLong(), ((no - fanIn).coerceAtLeast(2) until no).map { it.toLong() }.filter { no > 2 })
}

class ReplyGraphTest {
    private val graph = ReplyGraph(fixture)

    @Test fun opQuoteIsTopLevel() = assertEquals(listOf(2L, 6L), graph.topLevel)

    @Test fun opPlusOtherGoesUnderOtherOnly() = assertEquals(listOf(3L), graph.parents(5))

    @Test fun missingQuoteIsTopLevel() = assertTrue(6L in graph.topLevel)

    @Test fun multiQuoteAppearsUnderEachParent() {
        val keys = flattenRows(graph, emptyMap()).map { it.key }
        assertEquals(listOf("2", "2/3", "2/3/4", "2/3/5", "2/4", "2/4/7", "6"), keys)
    }

    @Test fun homeIsLowestParent() {
        val rows = flattenRows(graph, emptyMap()).filter { it.post.no == 4L }
        assertEquals(
            listOf("2/3/4" to false, "2/4" to true),
            rows.map { it.key to it.isHome }.sortedBy { it.first },
        )
        assertEquals("2/4", graph.homeKey(4))
    }

    @Test fun alsoUnderListsOtherParents() {
        val rows = flattenRows(graph, emptyMap())
        assertEquals(listOf(3L), rows.single { it.key == "2/4" }.alsoUnder)
        assertEquals(listOf(2L), rows.single { it.key == "2/3/4" }.alsoUnder)
    }

    @Test fun duplicateSubtreesStayCollapsed() {
        val dup = flattenRows(graph, emptyMap()).single { it.key == "2/3/4" }
        assertTrue(dup.collapsed)
        assertEquals(1, dup.hiddenReplies) // 7 hidden
    }

    @Test fun collapseHidesDescendants() =
        assertEquals(listOf("2", "6"), flattenRows(graph, mapOf("2" to true)).map { it.key })

    @Test fun collapsedCountsUniqueDescendants() =
        assertEquals(4, flattenRows(graph, mapOf("2" to true)).first().hiddenReplies) // 3,4,5,7

    @Test fun expandPathToShowsHome() {
        val o = expandPathTo(graph, 7, mapOf("2" to true))
        assertTrue(flattenRows(graph, o).any { it.key == "2/4/7" })
    }

    @Test fun overridesSurviveRebuild() {
        val bigger = ReplyGraph(fixture + post(8, listOf(3)))
        assertTrue(flattenRows(bigger, mapOf("2/3" to true)).none { it.key.startsWith("2/3/") })
    }

    @Test fun childrenOfExpandedCopyAreNotHome() {
        val row = flattenRows(graph, mapOf("2/3/4" to false)).single { it.key == "2/3/4/7" }
        assertEquals(false, row.isHome)
        assertEquals(listOf(4L), row.alsoUnder)
    }

    @Test fun quotesKeptOnRow() =
        assertEquals(listOf(1L, 3L), flattenRows(graph, emptyMap()).single { it.post.no == 5L }.quotes)

    @Test(timeout = 1000)
    fun bigThreadFlattensFast() {
        val rows = flattenRows(ReplyGraph(chain(500, fanIn = 3)), emptyMap())
        assertTrue(rows.size < 2_000)
    }
}
