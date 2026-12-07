package com.smileyfaceskobochka.timesynccompanion

import com.smileyfaceskobochka.timesynccompanion.data.ReleaseNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Properties

/**
 * `version.properties` is the single source for the app version. Gradle copies
 * it into `BuildConfig`, and this test fails if the two ever drift apart.
 */
class VersionMirrorTest {

    @Test
    fun buildConfigMatchesVersionProperties() {
        val properties = Properties().apply {
            File(repoRoot(), "version.properties").inputStream().use { load(it) }
        }
        assertEquals(properties.getProperty("VERSION_NAME"), BuildConfig.VERSION_NAME)
        assertEquals(properties.getProperty("VERSION_CODE")!!.toInt(), BuildConfig.VERSION_CODE)
    }

    @Test
    fun generatedShortChangelogHasTheCurrentSection() {
        val generated = File(repoRoot(), "app/build/generated/changelog/CHANGELOG_SHORT.md")
        assertTrue("Missing generated asset: $generated", generated.isFile)
        val section = ReleaseNotes.parseSection(generated.readText(), BuildConfig.VERSION_NAME)
        assertTrue("CHANGELOG_SHORT.md has no section for ${BuildConfig.VERSION_NAME}", section.isNotEmpty())
    }

    private fun repoRoot(): File {
        val workingDir = checkNotNull(System.getProperty("user.dir")) { "user.dir is not set" }
        var directory: File = File(workingDir).absoluteFile
        while (directory.parentFile != null) {
            if (File(directory, "version.properties").isFile) return directory
            directory = directory.parentFile ?: break
        }
        error("version.properties not found above $workingDir")
    }
}
