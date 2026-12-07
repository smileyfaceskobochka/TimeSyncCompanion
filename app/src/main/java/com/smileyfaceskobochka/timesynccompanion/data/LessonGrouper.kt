package com.smileyfaceskobochka.timesynccompanion.data

/**
 * Pure lesson-grouping logic shared by the repository: subject/teacher cleanup and
 * collapsing of raw teacher/student lessons into [GroupedLessonItem] cards.
 *
 * Extracted verbatim from [ScheduleRepository] so it can be unit-tested without Android.
 */
object LessonGrouper {

    fun cleanSubjectAndTeacher(rawSubject: String, rawTeacher: String?): Pair<String, String?> {
        if (!rawTeacher.isNullOrBlank()) {
            return rawSubject.trim().trimEnd('"', ' ', '.') to rawTeacher.trim()
        }
        // Quotes are presentation noise and can sit between the subject and the initials,
        // while the final dot belongs to those initials and must survive until the regex
        // below has had a chance to read it.
        val cleanSubj = rawSubject.replace("\"", "").trim()
        val teacherRegex = Regex("""\s+([А-ЯЁ][а-яё]+(?:-[А-ЯЁ][а-яё]+)?\s+[А-ЯЁ]\.(?:\s?[А-ЯЁ]\.)?)\s*"?$""")
        val match = teacherRegex.find(cleanSubj)
        return if (match != null) {
            val teacher = match.groupValues[1].trim()
            val subject = cleanSubj.substring(0, match.range.first).trim().trimEnd('"', ' ', '.')
            subject to teacher
        } else {
            cleanSubj.trimEnd('"', ' ', '.') to null
        }
    }

    fun groupTeacherLessons(rawLessons: List<TeacherLesson>): List<GroupedLessonItem> {
        val result = mutableListOf<GroupedLessonItem>()
        val grouped = rawLessons.groupBy { it.pairNumber ?: 0 }
        var idx = 0

        for ((pairNum, list) in grouped) {
            val first = list.first()
            val timeStr = if (!first.startTime.isNullOrBlank() && !first.endTime.isNullOrBlank()) {
                "${first.startTime}-${first.endTime}"
            } else first.startTime ?: ""

            val details = list.map { l ->
                val (cleanSubj, _) = cleanSubjectAndTeacher(l.subject, null)
                val loc = when {
                    l.building != null && l.room != null -> "${l.building}-${l.room}"
                    l.room != null -> "ауд. ${l.room}"
                    else -> null
                }
                SubgroupDetail(
                    subgroup = l.groupName,
                    teacher = null,
                    location = loc,
                    classType = l.classType,
                    subject = cleanSubj
                )
            }

            val distinctSubjects = details.mapNotNull { it.subject }.distinct()
            val commonLoc = if (details.mapNotNull { it.location }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.location }
            } else null

            val commonGroup = if (details.mapNotNull { it.subgroup }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.subgroup }
            } else null

            val title: String
            val classType: String?
            val secondaryInfo: String?

            if (distinctSubjects.size <= 1) {
                title = distinctSubjects.firstOrNull() ?: first.subject
                classType = first.classType
                secondaryInfo = commonGroup ?: "${list.size} групп(ы)"
            } else {
                title = "По выбору (${distinctSubjects.size} напр.)"
                classType = if (list.mapNotNull { it.classType }.distinct().size == 1) list.first().classType else "Траектории"
                secondaryInfo = distinctSubjects.joinToString(" • ")
            }

            result.add(
                GroupedLessonItem(
                    id = "item_${first.pairNumber ?: pairNum}_$idx",
                    pairNumber = first.pairNumber,
                    time = timeStr,
                    subject = title,
                    classType = classType,
                    location = commonLoc,
                    secondaryInfo = secondaryInfo,
                    count = list.size,
                    details = details
                )
            )
            idx++
        }
        return result
    }

    fun groupStudentLessons(rawLessons: List<StudentLesson>): List<GroupedLessonItem> {
        val result = mutableListOf<GroupedLessonItem>()
        // Group lessons by pair number to collapse elective tracks at the same hour into a single card
        val grouped = rawLessons.groupBy { it.pairNumber ?: 0 }
        var idx = 0

        for ((pairNum, list) in grouped) {
            val first = list.first()
            val timeStr = if (!first.startTime.isNullOrBlank() && !first.endTime.isNullOrBlank()) {
                "${first.startTime}-${first.endTime}"
            } else first.startTime ?: ""

            val details = list.map { l ->
                val (cleanSubj, cleanTeacher) = cleanSubjectAndTeacher(l.subject, l.teacher)
                val loc = when {
                    l.building != null && l.room != null -> "${l.building}-${l.room}"
                    l.room != null -> "ауд. ${l.room}"
                    else -> null
                }
                val subLabel = if (l.subgroup != null) "${l.subgroup} подгр." else null
                SubgroupDetail(
                    subgroup = subLabel,
                    teacher = cleanTeacher,
                    location = loc,
                    classType = l.classType,
                    subject = cleanSubj
                )
            }

            val distinctSubjects = details.mapNotNull { it.subject }.distinct()
            val commonTeacher = if (details.mapNotNull { it.teacher }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.teacher }
            } else null

            val commonLoc = if (details.mapNotNull { it.location }.distinct().size == 1) {
                details.firstNotNullOfOrNull { it.location }
            } else null

            val title: String
            val classType: String?
            val secondaryInfo: String?

            if (distinctSubjects.size <= 1) {
                title = distinctSubjects.firstOrNull() ?: first.subject
                classType = first.classType
                secondaryInfo = commonTeacher ?: if (list.size > 1) "${list.size} подгрупп(ы)" else commonLoc
            } else {
                title = "По выбору (${distinctSubjects.size} напр.)"
                classType = if (list.mapNotNull { it.classType }.distinct().size == 1) list.first().classType else "Траектории"
                secondaryInfo = distinctSubjects.joinToString(" • ")
            }

            result.add(
                GroupedLessonItem(
                    id = "item_${first.pairNumber ?: pairNum}_$idx",
                    pairNumber = first.pairNumber,
                    time = timeStr,
                    subject = title,
                    classType = classType,
                    location = commonLoc,
                    secondaryInfo = secondaryInfo,
                    count = list.size,
                    details = details
                )
            )
            idx++
        }
        return result
    }
}
