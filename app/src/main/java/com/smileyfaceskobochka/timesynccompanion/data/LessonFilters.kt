package com.smileyfaceskobochka.timesynccompanion.data

/**
 * Pure schedule-filtering logic shared by the repository and widget: the subgroup
 * filter and tracked-(favourite)-subject pinning.
 *
 * Extracted verbatim from [ScheduleRepository] so it can be unit-tested without Android.
 * Tracked matching normalises with the locale-independent `lowercase()` so it stays
 * Turkish-safe (`I` -> `i`, never dotless `ı`).
 */
object LessonFilters {

    /**
     * Filter or customize lessons according to user's selected subgroup.
     * A subgroup of zero (or less) means "no preference" and returns the input untouched.
     */
    fun filterBySubgroup(
        lessons: List<GroupedLessonItem>,
        preferredSubgroup: Int
    ): List<GroupedLessonItem> {
        if (preferredSubgroup <= 0) return lessons

        return lessons.mapNotNull { item ->
            if (item.details.isEmpty()) {
                item
            } else {
                val matchingDetails = item.details.filter { d ->
                    d.subgroup == null || d.subgroup.contains("$preferredSubgroup")
                }
                if (matchingDetails.isEmpty()) {
                    null
                } else {
                    val distinctSubjects = matchingDetails.mapNotNull { it.subject }.distinct()
                    val title = if (distinctSubjects.size == 1) {
                        distinctSubjects.first()
                    } else if (distinctSubjects.size > 1) {
                        "По выбору (${distinctSubjects.size} напр.)"
                    } else {
                        item.subject
                    }
                    val secInfo = if (distinctSubjects.size > 1) {
                        distinctSubjects.joinToString(" • ")
                    } else {
                        matchingDetails.firstOrNull()?.teacher ?: item.secondaryInfo
                    }
                    item.copy(
                        subject = title,
                        secondaryInfo = secInfo,
                        details = matchingDetails,
                        count = matchingDetails.size,
                        location = matchingDetails.firstOrNull()?.location ?: item.location
                    )
                }
            }
        }
    }

    /**
     * Pins tracked (favourite) subjects, nothing is hidden: a grouped "По выбору" card
     * whose direction is starred shows the pinned subject(s) in its title.
     */
    fun pinTrackedSubjects(
        lessons: List<GroupedLessonItem>,
        tracked: Set<String>
    ): List<GroupedLessonItem> {
        if (tracked.isEmpty()) return lessons

        val trackedExact = tracked.map { it.trim().lowercase() }.toSet()
        fun matches(subj: String): Boolean {
            val clean = subj.trim().lowercase()
            return trackedExact.any { t -> clean == t || clean.startsWith(t) || t.startsWith(clean) }
        }

        // Tracking = pinning, not hiding: every пара stays visible. For a grouped
        // "По выбору" card, restricting the title to the pinned direction(s) only.
        return lessons.map { item ->
            val candidateDetails = item.details.mapNotNull { it.subject }
            val isShortlist = item.count > 1 || item.details.size > 1
            val wholeTitleMatches = matches(item.subject)
            if (isShortlist && !wholeTitleMatches) {
                val pinned = candidateDetails.filter { matches(it) }
                if (pinned.isNotEmpty()) {
                    return@map item.copy(
                        subject = pinned.joinToString(" • "),
                        secondaryInfo = null
                    )
                }
            }
            item
        }
    }

    /**
     * Single composition point for app/widget schedule filtering, student-only:
     *  1. subgroup filter (order preserved)
     *  2. tracked-subject pinning.
     *
     * Teacher schedules are returned untouched: their cards carry the real group name
     * in `details[].subgroup`, which the numeric subgroup match would drop, and a
     * student's starred subjects must never rewrite them either.
     */
    fun apply(
        lessons: List<GroupedLessonItem>,
        screen: String,
        subgroup: Int,
        tracked: Set<String>
    ): List<GroupedLessonItem> {
        if (screen != "STUDENT") return lessons
        return pinTrackedSubjects(filterBySubgroup(lessons, subgroup), tracked)
    }
}
