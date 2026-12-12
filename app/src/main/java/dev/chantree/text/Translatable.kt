package dev.chantree.text

/** One line of a post body prepared for translation. */
data class Line(val text: String, val greentext: Boolean, val translate: Boolean)

/**
 * Splits parsed segments into lines. Lines holding only quote links are dropped
 * (the reply chips show them); lines with no words outside URLs are kept but not translated.
 */
fun translatableLines(segs: List<Segment>): List<Line> {
    val lines = mutableListOf<List<Segment>>()
    var cur = mutableListOf<Segment>()
    for (s in segs) {
        if (s == Segment.LineBreak) { lines += cur; cur = mutableListOf() } else cur += s
    }
    if (cur.isNotEmpty() || lines.isNotEmpty()) lines += cur

    return lines.mapNotNull { line ->
        val quoteOnly = line.any { it is Segment.Quote } &&
            line.all { it is Segment.Quote || (it is Segment.Text && it.text.isBlank()) }
        if (quoteOnly) return@mapNotNull null
        val text = line.joinToString("") {
            when (it) {
                is Segment.Text -> if (it.spoiler) "[spoiler]" else it.text
                is Segment.Quote -> ">>${it.no}"
                is Segment.CrossLink -> it.text
                is Segment.Url -> it.url
                Segment.LineBreak -> ""
            }
        }.trim()
        val words = line.filterIsInstance<Segment.Text>().filter { !it.spoiler }.joinToString("") { it.text }
        Line(
            text = text,
            greentext = line.any { it is Segment.Text && it.greentext },
            translate = words.any { it.isLetter() },
        )
    }
}
