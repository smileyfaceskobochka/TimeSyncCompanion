package com.smileyfaceskobochka.timesynccompanion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    private val markdown = """
        # Коротко об обновлениях

        ## 1.2.1 — 2026-10-27
        - Старое изменение.

        ## 1.2.2 — 2026-12-07
        - Первое изменение.
        - Второе изменение.

        [Полная история изменений](https://example.com/CHANGELOG.md)
    """.trimIndent()

    @Test
    fun returnsOnlyTheRequestedSection() {
        assertEquals(
            "- Первое изменение.\n- Второе изменение.",
            ReleaseNotes.parseSection(markdown, "1.2.2")
        )
    }

    @Test
    fun unknownVersionReturnsEmptyString() {
        assertEquals("", ReleaseNotes.parseSection(markdown, "9.9.9"))
    }

    @Test
    fun doesNotMatchAShorterVersionPrefix() {
        assertEquals("", ReleaseNotes.parseSection(markdown, "1.2"))
    }

    @Test
    fun stopsAtTheNextSectionHeading() {
        val section = ReleaseNotes.parseSection(markdown, "1.2.1")
        assertEquals("- Старое изменение.", section)
        assertFalse(section.contains("Второе изменение"))
    }

    @Test
    fun excludesTheLinkLine() {
        assertFalse(ReleaseNotes.parseSection(markdown, "1.2.2").contains("["))
    }

    @Test
    fun showsNotesOnFirstRun() {
        assertTrue(ReleaseNotes.shouldShow(null, "1.2.2"))
    }

    @Test
    fun showsNotesAfterAnUpdate() {
        assertTrue(ReleaseNotes.shouldShow("1.2.1", "1.2.2"))
    }

    @Test
    fun hidesNotesWhenTheVersionIsUnchanged() {
        assertFalse(ReleaseNotes.shouldShow("1.2.2", "1.2.2"))
    }
}
