package com.smileyfaceskobochka.timesynccompanion

/**
 * Build metadata for the app.
 *
 * The single source is `version.properties` at the repository root; Gradle
 * copies it into `BuildConfig` (optionally overridden by the `VERSION_NAME` /
 * `VERSION_CODE` environment variables in CI). [VersionMirrorTest] keeps the
 * two in sync.
 */
object AppVersion {
    val name: String = BuildConfig.VERSION_NAME
    val code: Int = BuildConfig.VERSION_CODE

    const val CHANGELOG_URL =
        "https://github.com/smileyfaceskobochka/TimeSyncCompanion/blob/master/CHANGELOG.md"
}
