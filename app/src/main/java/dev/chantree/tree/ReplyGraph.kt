package dev.chantree.tree

import dev.chantree.data.Post
import dev.chantree.text.quotedPostNumbers

/**
 * Reply relationships inside one thread, built from `>>123` quotes.
 * The first post is the OP. Quotes to the OP, to unknown posts or to later
 * posts never create a parent, so the graph is acyclic.
 */
class ReplyGraph(posts: List<Post>) {
    val op: Post = posts.first()
    private val byNo: Map<Long, Post> = posts.associateBy { it.no }
    private val quotesOf: Map<Long, List<Long>> = posts.associate { it.no to quotedPostNumbers(it.com) }
    private val parentsOf: Map<Long, List<Long>>
    private val childrenOf: Map<Long, List<Long>>
    val topLevel: List<Long>
    private val descendantMemo = HashMap<Long, Int>()

    init {
        val parents = HashMap<Long, List<Long>>()
        val children = HashMap<Long, MutableList<Long>>()
        for (p in posts.drop(1)) {
            val ps = quotesOf.getValue(p.no)
                .filter { it != op.no && it < p.no && it in byNo }
                .distinct().sorted()
            parents[p.no] = ps
            for (parent in ps) children.getOrPut(parent) { mutableListOf() } += p.no
        }
        children.values.forEach { it.sort() }
        parentsOf = parents
        childrenOf = children
        topLevel = posts.drop(1).filter { parents[it.no].isNullOrEmpty() }.map { it.no }.sorted()
    }

    fun post(no: Long): Post? = byNo[no]
    fun quotes(no: Long): List<Long> = quotesOf[no].orEmpty()
    fun parents(no: Long): List<Long> = parentsOf[no].orEmpty()
    fun children(no: Long): List<Long> = if (no == op.no) topLevel else childrenOf[no].orEmpty()
    fun homeParent(no: Long): Long? = parents(no).firstOrNull()

    /** Row key of the post's home occurrence, e.g. "2/4/7"; null for the OP or unknown posts. */
    fun homeKey(no: Long): String? {
        if (no == op.no || no !in byNo) return null
        val path = ArrayDeque<Long>()
        var cur: Long? = no
        while (cur != null) { path.addFirst(cur); cur = homeParent(cur) }
        return path.joinToString("/")
    }

    /** Number of distinct posts below [no] in the reply graph. */
    fun descendantCount(no: Long): Int = descendantMemo.getOrPut(no) {
        val seen = HashSet<Long>()
        val stack = ArrayDeque(children(no))
        while (stack.isNotEmpty()) {
            val n = stack.removeLast()
            if (seen.add(n)) stack.addAll(children(n))
        }
        seen.size
    }
}
