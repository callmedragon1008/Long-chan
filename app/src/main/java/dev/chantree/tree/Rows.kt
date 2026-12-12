package dev.chantree.tree

import dev.chantree.data.Post

/** One visible line in the thread tree. */
data class Row(
    val key: String,
    val post: Post,
    val depth: Int,
    val isHome: Boolean,
    val collapsed: Boolean,
    val hiddenReplies: Int,
    val quotes: List<Long>,
    val alsoUnder: List<Long>,
    val hasChildren: Boolean,
)

/**
 * Rows to show for the reply tree (OP excluded). `overrides[key] = true`
 * collapses a row, `false` expands it. Without an override, a post's home
 * occurrence is expanded and its other occurrences are collapsed.
 */
fun flattenRows(graph: ReplyGraph, overrides: Map<String, Boolean>): List<Row> {
    data class Frame(val no: Long, val parentKey: String?, val parentNo: Long?, val depth: Int)

    val out = ArrayList<Row>()
    val stack = ArrayDeque<Frame>()
    graph.topLevel.asReversed().forEach { stack.addLast(Frame(it, null, null, 0)) }
    while (stack.isNotEmpty()) {
        val f = stack.removeLast()
        val post = graph.post(f.no) ?: continue
        val key = if (f.parentKey == null) "${f.no}" else "${f.parentKey}/${f.no}"
        val home = graph.homeParent(f.no)
        // Home only if the parent row is itself the parent's home occurrence.
        val isHome = f.parentNo == home && (home == null || f.parentKey == graph.homeKey(home))
        val children = graph.children(f.no)
        val collapsed = children.isNotEmpty() && (overrides[key] ?: !isHome)
        val alsoUnder = if (isHome) graph.parents(f.no).filter { it != f.parentNo } else listOfNotNull(home)
        out += Row(
            key = key,
            post = post,
            depth = f.depth,
            isHome = isHome,
            collapsed = collapsed,
            hiddenReplies = if (collapsed) graph.descendantCount(f.no) else 0,
            quotes = graph.quotes(f.no),
            alsoUnder = alsoUnder,
            hasChildren = children.isNotEmpty(),
        )
        if (!collapsed) children.asReversed().forEach { stack.addLast(Frame(it, key, f.no, f.depth + 1)) }
    }
    return out
}

/** Overrides that expand every ancestor on the home path of [no], so its home row is visible. */
fun expandPathTo(graph: ReplyGraph, no: Long, overrides: Map<String, Boolean>): Map<String, Boolean> {
    val homeKey = graph.homeKey(no) ?: return overrides
    val parts = homeKey.split('/')
    val result = overrides.toMutableMap()
    for (i in 1 until parts.size) result[parts.subList(0, i).joinToString("/")] = false
    return result
}
