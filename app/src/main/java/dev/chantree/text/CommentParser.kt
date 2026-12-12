package dev.chantree.text

/** A piece of a post body after parsing 4chan's comment HTML. */
sealed interface Segment {
    data class Text(val text: String, val greentext: Boolean, val spoiler: Boolean) : Segment
    data class Quote(val no: Long) : Segment
    data class CrossLink(val text: String) : Segment
    data class Url(val url: String) : Segment
    data object LineBreak : Segment
}

private val inThreadHref = Regex("""^#p(\d+)$""")
private val attrRegex = Regex("""(\w+)\s*=\s*"([^"]*)"""")
private val urlRegex = Regex("""https?://[^\s<>"]+""")

/** In-thread post numbers quoted by [com], distinct, in order of appearance. */
fun quotedPostNumbers(com: String?): List<Long> =
    parseComment(com).filterIsInstance<Segment.Quote>().map { it.no }.distinct()

fun parseComment(com: String?): List<Segment> {
    if (com.isNullOrEmpty()) return emptyList()
    val out = mutableListOf<Segment>()
    val buf = StringBuilder()
    var green = 0
    var spoiler = 0
    // For each open <span>, whether it was a greentext span.
    val spanStack = ArrayDeque<Boolean>()
    // Open anchor: (href, isQuotelink) and its captured text.
    var anchor: Pair<String, Boolean>? = null
    val anchorText = StringBuilder()

    fun flush() {
        if (buf.isEmpty()) return
        out += Segment.Text(buf.toString(), green > 0, spoiler > 0)
        buf.clear()
    }

    var i = 0
    while (i < com.length) {
        val c = com[i]
        if (c == '<') {
            val end = com.indexOf('>', i)
            if (end < 0) { buf.append(com, i, com.length); break }
            val raw = com.substring(i + 1, end).trim()
            i = end + 1
            val closing = raw.startsWith("/")
            val name = raw.removePrefix("/").takeWhile { it.isLetterOrDigit() }.lowercase()
            val attrs = attrRegex.findAll(raw).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
            when (name) {
                "br" -> { flushTo(anchor, anchorText, ::flush); if (anchor == null) out += Segment.LineBreak }
                "wbr" -> Unit
                "s" -> if (anchor == null) { flush(); if (closing) spoiler = maxOf(0, spoiler - 1) else spoiler++ }
                "span" -> if (anchor == null) {
                    flush()
                    if (closing) { if (spanStack.removeLastOrNull() == true) green = maxOf(0, green - 1) }
                    else {
                        val isGreen = attrs["class"]?.split(' ')?.contains("quote") == true
                        spanStack.addLast(isGreen)
                        if (isGreen) green++
                    }
                }
                "a" -> if (!closing) {
                    flush()
                    anchor = (attrs["href"] ?: "") to (attrs["class"]?.split(' ')?.contains("quotelink") == true)
                    anchorText.clear()
                } else {
                    val (href, isQuote) = anchor ?: ("" to false)
                    val text = anchorText.toString()
                    anchor = null
                    val m = inThreadHref.find(href)
                    when {
                        isQuote && m != null -> out += Segment.Quote(m.groupValues[1].toLong())
                        isQuote -> out += Segment.CrossLink(text)
                        else -> buf.append(text)
                    }
                }
                else -> Unit
            }
            continue
        }
        val target = if (anchor != null) anchorText else buf
        if (c == '&') {
            val semi = com.indexOf(';', i)
            if (semi in (i + 2)..(i + 10)) {
                val decoded = decodeEntity(com.substring(i + 1, semi))
                if (decoded != null) { target.append(decoded); i = semi + 1; continue }
            }
        }
        target.append(c)
        i++
    }
    flush()
    return splitUrls(mergeTexts(out))
}

private inline fun flushTo(anchor: Pair<String, Boolean>?, anchorText: StringBuilder, flush: () -> Unit) {
    if (anchor != null) anchorText.append(' ') else flush()
}

private fun decodeEntity(e: String): String? = when {
    e == "gt" -> ">"
    e == "lt" -> "<"
    e == "amp" -> "&"
    e == "quot" -> "\""
    e == "apos" -> "'"
    e == "nbsp" -> " "
    e.startsWith("#x") || e.startsWith("#X") -> e.substring(2).toIntOrNull(16)?.let(::codePoint)
    e.startsWith("#") -> e.substring(1).toIntOrNull()?.let(::codePoint)
    else -> null
}

private fun codePoint(cp: Int): String? = if (Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else null

private fun mergeTexts(segs: List<Segment>): List<Segment> {
    val out = mutableListOf<Segment>()
    for (s in segs) {
        val last = out.lastOrNull()
        if (s is Segment.Text && last is Segment.Text && last.greentext == s.greentext && last.spoiler == s.spoiler) {
            out[out.lastIndex] = last.copy(text = last.text + s.text)
        } else out += s
    }
    return out
}

private fun splitUrls(segs: List<Segment>): List<Segment> = segs.flatMap { s ->
    if (s !is Segment.Text || s.spoiler || !s.text.contains("http")) return@flatMap listOf(s)
    val parts = mutableListOf<Segment>()
    var last = 0
    for (m in urlRegex.findAll(s.text)) {
        if (m.range.first > last) parts += s.copy(text = s.text.substring(last, m.range.first))
        parts += Segment.Url(m.value.trimEnd('.', ',', ')', '!', '?'))
        val trimmed = m.value.length - m.value.trimEnd('.', ',', ')', '!', '?').length
        last = m.range.last + 1 - trimmed
    }
    if (last < s.text.length) parts += s.copy(text = s.text.substring(last))
    parts
}
