package com.smileyfaceskobochka.timesynccompanion.data

/**
 * Pure helpers for the one-time "Что нового" dialog.
 *
 * No Android types here, so the parsing rules stay unit-testable on the JVM.
 */
object ReleaseNotes {

    /** A line that is only a markdown link, e.g. the "full history" footer. */
    private val linkOnlyLine = Regex("""^\[[^\]]+]\([^)]*\)$""")

    /**
     * Returns the body of the `## <version>` section of [markdown], without the
     * heading, the trailing link line, or any leading/trailing blank lines.
     * Returns an empty string when the version has no section.
     */
    fun parseSection(markdown: String, version: String): String {
        val heading = Regex("""^##\s+${Regex.escape(version)}(?:\s|$)""")
        val lines = markdown.lineSequence().toList()
        val start = lines.indexOfFirst { heading.containsMatchIn(it) }
        if (start == -1) return ""

        return lines
            .drop(start + 1)
            .takeWhile { !it.startsWith("## ") }
            .map { it.trimEnd() }
            .filterNot { linkOnlyLine.containsMatchIn(it.trim()) }
            .dropWhile { it.isBlank() }
            .dropLastWhile { it.isBlank() }
            .joinToString("\n")
    }

    /** The dialog is due whenever the stored version differs from the running one. */
    fun shouldShow(lastSeen: String?, current: String): Boolean = lastSeen != current
}
