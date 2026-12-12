package dev.chantree.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TranslatableLinesTest {
    @Test fun splitsLinesAndKeepsGreentext() = assertEquals(
        listOf(Line("hello world", false, true), Line(">be me", true, true)),
        translatableLines(parseComment("""hello world<br><span class="quote">&gt;be me</span>""")),
    )

    @Test fun quoteOnlyLinesDropped() = assertEquals(
        listOf(Line("nice", false, true)),
        translatableLines(parseComment("""<a href="#p1" class="quotelink">&gt;&gt;1</a><br>nice""")),
    )

    @Test fun urlLineNotTranslated() = assertEquals(
        listOf(Line("look", false, true), Line("https://a.b/c", false, false)),
        translatableLines(parseComment("look<br>https://a.b/c")),
    )

    @Test fun blankLinesKeptUntranslated() = assertEquals(
        listOf(Line("a", false, true), Line("", false, false), Line("b", false, true)),
        translatableLines(parseComment("a<br><br>b")),
    )

    @Test fun spoilerTextIsHidden() = assertEquals(
        listOf(Line("the killer is [spoiler]", false, true)),
        translatableLines(parseComment("the killer is <s>bob</s>")),
    )

    @Test fun emptyComment() = assertEquals(emptyList<Line>(), translatableLines(parseComment(null)))
}
