package dev.chantree.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentParserTest {
    @Test fun nullCommentIsEmpty() = assertEquals(emptyList<Segment>(), parseComment(null))

    @Test fun quoteLinkParsed() = assertEquals(
        listOf(111L, 222L),
        quotedPostNumbers("""<a href="#p111" class="quotelink">&gt;&gt;111</a><br><a href="#p222" class="quotelink">&gt;&gt;222</a> hi""")
    )

    @Test fun quoteSegmentsEmitted() {
        val segs = parseComment("""<a href="#p111" class="quotelink">&gt;&gt;111</a><br>hi""")
        assertEquals(listOf(Segment.Quote(111), Segment.LineBreak, Segment.Text("hi", false, false)), segs)
    }

    @Test fun duplicateQuotesDeduped() = assertEquals(
        listOf(111L),
        quotedPostNumbers("""<a href="#p111" class="quotelink">&gt;&gt;111</a> <a href="#p111" class="quotelink">&gt;&gt;111</a>""")
    )

    @Test fun crossThreadQuoteIsNotAQuote() {
        val com = """<a href="/g/thread/123#p456" class="quotelink">&gt;&gt;&gt;/g/456</a>"""
        assertEquals(emptyList<Long>(), quotedPostNumbers(com))
        assertTrue(parseComment(com).single() is Segment.CrossLink)
    }

    @Test fun greentextAndEntities() = assertEquals(
        listOf(Segment.Text(">it's & ok", greentext = true, spoiler = false)),
        parseComment("""<span class="quote">&gt;it&#039;s &amp; ok</span>""")
    )

    @Test fun spoiler() = assertEquals(listOf(Segment.Text("x", false, true)), parseComment("<s>x</s>"))

    @Test fun wbrJoinsUrl() = assertEquals(
        listOf(Segment.Url("https://example.com/abcdef")),
        parseComment("https://example.com/abc<wbr>def")
    )

    @Test fun urlInsideText() = assertEquals(
        listOf(Segment.Text("see ", false, false), Segment.Url("https://a.b/c"), Segment.Text(" ok", false, false)),
        parseComment("see https://a.b/c ok")
    )

    @Test fun brIsLineBreak() = assertEquals(
        listOf(Segment.Text("a", false, false), Segment.LineBreak, Segment.Text("b", false, false)),
        parseComment("a<br>b")
    )

    @Test fun invalidCodePointKeptAsText() = assertEquals(
        listOf(Segment.Text("&#99999999;", false, false)),
        parseComment("&#99999999;"),
    )

    @Test fun numericEntity() = assertEquals(
        listOf(Segment.Text("A\"<", false, false)),
        parseComment("&#65;&quot;&lt;")
    )
}
