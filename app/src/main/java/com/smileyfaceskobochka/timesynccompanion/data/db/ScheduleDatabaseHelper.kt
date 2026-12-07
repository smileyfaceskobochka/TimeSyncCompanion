package com.smileyfaceskobochka.timesynccompanion.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.smileyfaceskobochka.timesynccompanion.data.FavoriteItem
import com.smileyfaceskobochka.timesynccompanion.data.NoteItem

/**
 * SQLite helper managing local persistent storage for 3-day and week schedules of students and teachers,
 * bookmarks / favorites, local time-stamped notes, tracked (favourite) subjects, and application settings.
 */
class ScheduleDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        const val DATABASE_NAME = "timesyncbot_schedule.db"
        const val DATABASE_VERSION = 5

        // Table: cached_days (Aggregated schedule day blocks)
        const val TABLE_CACHED_DAYS = "cached_days"
        const val COL_DAY_ID = "id"
        const val COL_DAY_SCREEN = "screen_type"       // "STUDENT" or "TEACHER"
        const val COL_DAY_TARGET = "target_name"       // e.g. "ИВТб-1301-06-00" or "Долженкова М.Л."
        const val COL_DAY_DATE = "date"               // "YYYY-MM-DD"
        const val COL_DAY_JSON = "grouped_lessons_json"
        const val COL_DAY_COUNT = "lessons_count"
        const val COL_DAY_UPDATED_AT = "updated_at"

        // Table: cached_lessons (Granular individual lesson items)
        const val TABLE_CACHED_LESSONS = "cached_lessons"
        const val COL_LESSON_ID = "id"
        const val COL_LESSON_SCREEN = "screen_type"
        const val COL_LESSON_TARGET = "target_name"
        const val COL_LESSON_DATE = "date"
        const val COL_LESSON_PAIR_NUM = "pair_number"
        const val COL_LESSON_START_TIME = "start_time"
        const val COL_LESSON_END_TIME = "end_time"
        const val COL_LESSON_SUBJECT = "subject"
        const val COL_LESSON_CLASS_TYPE = "class_type"
        const val COL_LESSON_TEACHER = "teacher"
        const val COL_LESSON_BUILDING = "building"
        const val COL_LESSON_ROOM = "room"
        const val COL_LESSON_SUBGROUP = "subgroup"
        const val COL_LESSON_GROUP_NAME = "group_name"
        const val COL_LESSON_UPDATED_AT = "updated_at"

        // Table: favorites (Bookmarked groups and teachers)
        const val TABLE_FAVORITES = "favorites"
        const val COL_FAV_ID = "id"
        const val COL_FAV_TYPE = "target_type"         // "STUDENT" or "TEACHER"
        const val COL_FAV_NAME = "target_name"
        const val COL_FAV_ADDED_AT = "added_at"

        // Table: user_settings (Local key-value preferences)
        const val TABLE_SETTINGS = "user_settings"
        const val COL_SETTING_KEY = "setting_key"
        const val COL_SETTING_VAL = "setting_val"

        // Table: notes (Local time-stamped reminders, never synced to the server)
        const val TABLE_NOTES = "notes"
        const val COL_NOTE_ID = "id"
        const val COL_NOTE_TITLE = "title"
        const val COL_NOTE_TEXT = "text"
        const val COL_NOTE_TIME = "note_time"          // ISO-8601 local "yyyy-MM-dd'T'HH:mm"
        const val COL_NOTE_CREATED_AT = "created_at"   // ISO-8601 local "yyyy-MM-dd'T'HH:mm"
        const val COL_NOTE_DONE = "is_done"            // 0 / 1

        // Table: tracked_subjects (Favourite subjects driving range schedule filtering)
        const val TABLE_TRACKED_SUBJECTS = "tracked_subjects"
        const val COL_TRACKED_SUBJECT = "subject"

        @Volatile
        private var instance: ScheduleDatabaseHelper? = null

        fun getInstance(context: Context): ScheduleDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: ScheduleDatabaseHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createDaysTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_CACHED_DAYS (
                $COL_DAY_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_DAY_SCREEN TEXT NOT NULL,
                $COL_DAY_TARGET TEXT NOT NULL,
                $COL_DAY_DATE TEXT NOT NULL,
                $COL_DAY_JSON TEXT NOT NULL,
                $COL_DAY_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_DAY_UPDATED_AT INTEGER NOT NULL,
                UNIQUE($COL_DAY_SCREEN, $COL_DAY_TARGET, $COL_DAY_DATE) ON CONFLICT REPLACE
            );
        """.trimIndent()

        val createLessonsTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_CACHED_LESSONS (
                $COL_LESSON_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_LESSON_SCREEN TEXT NOT NULL,
                $COL_LESSON_TARGET TEXT NOT NULL,
                $COL_LESSON_DATE TEXT NOT NULL,
                $COL_LESSON_PAIR_NUM INTEGER,
                $COL_LESSON_START_TIME TEXT,
                $COL_LESSON_END_TIME TEXT,
                $COL_LESSON_SUBJECT TEXT NOT NULL,
                $COL_LESSON_CLASS_TYPE TEXT,
                $COL_LESSON_TEACHER TEXT,
                $COL_LESSON_BUILDING TEXT,
                $COL_LESSON_ROOM TEXT,
                $COL_LESSON_SUBGROUP TEXT,
                $COL_LESSON_GROUP_NAME TEXT,
                $COL_LESSON_UPDATED_AT INTEGER NOT NULL
            );
        """.trimIndent()

        val createFavoritesTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_FAVORITES (
                $COL_FAV_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_FAV_TYPE TEXT NOT NULL,
                $COL_FAV_NAME TEXT NOT NULL,
                $COL_FAV_ADDED_AT INTEGER NOT NULL,
                UNIQUE($COL_FAV_TYPE, $COL_FAV_NAME) ON CONFLICT IGNORE
            );
        """.trimIndent()

        val createSettingsTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_SETTINGS (
                $COL_SETTING_KEY TEXT PRIMARY KEY,
                $COL_SETTING_VAL TEXT NOT NULL
            );
        """.trimIndent()

        val createNotesTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_NOTES (
                $COL_NOTE_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_NOTE_TITLE TEXT NOT NULL DEFAULT '',
                $COL_NOTE_TEXT TEXT NOT NULL,
                $COL_NOTE_TIME TEXT NOT NULL,
                $COL_NOTE_CREATED_AT TEXT NOT NULL,
                $COL_NOTE_DONE INTEGER NOT NULL DEFAULT 0
            );
        """.trimIndent()

        val createTrackedSubjectsTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_TRACKED_SUBJECTS (
                $COL_TRACKED_SUBJECT TEXT PRIMARY KEY
            );
        """.trimIndent()

        val indexDays = """
            CREATE INDEX IF NOT EXISTS idx_cached_days_query 
            ON $TABLE_CACHED_DAYS($COL_DAY_SCREEN, $COL_DAY_TARGET, $COL_DAY_DATE);
        """.trimIndent()

        val indexLessons = """
            CREATE INDEX IF NOT EXISTS idx_cached_lessons_query 
            ON $TABLE_CACHED_LESSONS($COL_LESSON_SCREEN, $COL_LESSON_TARGET, $COL_LESSON_DATE);
        """.trimIndent()

        val indexNotes = """
            CREATE INDEX IF NOT EXISTS idx_notes_note_time 
            ON $TABLE_NOTES($COL_NOTE_TIME);
        """.trimIndent()

        db.execSQL(createDaysTable)
        db.execSQL(createLessonsTable)
        db.execSQL(createFavoritesTable)
        db.execSQL(createSettingsTable)
        db.execSQL(createNotesTable)
        db.execSQL(createTrackedSubjectsTable)
        db.execSQL(indexDays)
        db.execSQL(indexLessons)
        db.execSQL(indexNotes)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            val createFavoritesTable = """
                CREATE TABLE IF NOT EXISTS $TABLE_FAVORITES (
                    $COL_FAV_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COL_FAV_TYPE TEXT NOT NULL,
                    $COL_FAV_NAME TEXT NOT NULL,
                    $COL_FAV_ADDED_AT INTEGER NOT NULL,
                    UNIQUE($COL_FAV_TYPE, $COL_FAV_NAME) ON CONFLICT IGNORE
                );
            """.trimIndent()

            val createSettingsTable = """
                CREATE TABLE IF NOT EXISTS $TABLE_SETTINGS (
                    $COL_SETTING_KEY TEXT PRIMARY KEY,
                    $COL_SETTING_VAL TEXT NOT NULL
                );
            """.trimIndent()

            db.execSQL(createFavoritesTable)
            db.execSQL(createSettingsTable)
        }

        if (oldVersion < 3) {
            val createNotesTable = """
                CREATE TABLE IF NOT EXISTS $TABLE_NOTES (
                    $COL_NOTE_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COL_NOTE_TEXT TEXT NOT NULL,
                    $COL_NOTE_TIME TEXT NOT NULL,
                    $COL_NOTE_CREATED_AT TEXT NOT NULL,
                    $COL_NOTE_DONE INTEGER NOT NULL DEFAULT 0
                );
            """.trimIndent()

            val createTrackedSubjectsTable = """
                CREATE TABLE IF NOT EXISTS $TABLE_TRACKED_SUBJECTS (
                    $COL_TRACKED_SUBJECT TEXT PRIMARY KEY
                );
            """.trimIndent()

            db.execSQL(createNotesTable)
            db.execSQL(createTrackedSubjectsTable)
        }

        // v4: notes gain a title column (existing rows get an empty title)
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE $TABLE_NOTES ADD COLUMN $COL_NOTE_TITLE TEXT NOT NULL DEFAULT ''")
        }

        // v5: repair installs where v4's onCreate produced a notes table without the title column
        if (oldVersion < 5) {
            addColumnIfMissing(db, TABLE_NOTES, COL_NOTE_TITLE, "TEXT NOT NULL DEFAULT ''")
        }
    }

    /**
     * Adds a column to an existing table when it is absent.
     * SQLite has no portable "ADD COLUMN IF NOT EXISTS", so the schema is inspected first.
     */
    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, definition: String) {
        var exists = false
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIndex >= 0 && cursor.getString(nameIndex) == column) {
                    exists = true
                    break
                }
            }
        }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    /**
     * Store day schedule and its individual lessons transactionally in SQLite.
     */
    fun saveDaySchedule(
        screen: String,
        targetName: String,
        date: String,
        groupedLessonsJson: String,
        lessonsCount: Int,
        individualLessons: List<ContentValues>
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()

            val dayValues = ContentValues().apply {
                put(COL_DAY_SCREEN, screen)
                put(COL_DAY_TARGET, targetName)
                put(COL_DAY_DATE, date)
                put(COL_DAY_JSON, groupedLessonsJson)
                put(COL_DAY_COUNT, lessonsCount)
                put(COL_DAY_UPDATED_AT, now)
            }
            db.insertWithOnConflict(
                TABLE_CACHED_DAYS,
                null,
                dayValues,
                SQLiteDatabase.CONFLICT_REPLACE
            )

            db.delete(
                TABLE_CACHED_LESSONS,
                "$COL_LESSON_SCREEN = ? AND $COL_LESSON_TARGET = ? AND $COL_LESSON_DATE = ?",
                arrayOf(screen, targetName, date)
            )

            for (lessonValue in individualLessons) {
                lessonValue.put(COL_LESSON_SCREEN, screen)
                lessonValue.put(COL_LESSON_TARGET, targetName)
                lessonValue.put(COL_LESSON_DATE, date)
                lessonValue.put(COL_LESSON_UPDATED_AT, now)
                db.insert(TABLE_CACHED_LESSONS, null, lessonValue)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Retrieve pre-grouped lessons JSON string for a specific day.
     */
    fun getGroupedLessonsJson(screen: String, targetName: String, date: String): String? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_TARGET, COL_DAY_JSON),
            "$COL_DAY_SCREEN = ? AND $COL_DAY_DATE = ?",
            arrayOf(screen, date),
            null,
            null,
            null
        )
        return cursor.use {
            val cleanTarget = targetName.trim()
            while (it.moveToNext()) {
                val dbTarget = it.getString(0)
                if (dbTarget.equals(cleanTarget, ignoreCase = true)) {
                    return@use it.getString(1)
                }
            }
            null
        }
    }

    /**
     * Checks if schedule for a given date is cached in SQLite (case-insensitive).
     */
    fun hasCachedDay(screen: String, targetName: String, date: String): Boolean {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_TARGET),
            "$COL_DAY_SCREEN = ? AND $COL_DAY_DATE = ?",
            arrayOf(screen, date),
            null,
            null,
            null
        )
        return cursor.use {
            val cleanTarget = targetName.trim()
            while (it.moveToNext()) {
                val dbTarget = it.getString(0)
                if (dbTarget.equals(cleanTarget, ignoreCase = true)) {
                    return@use true
                }
            }
            false
        }
    }

    /**
     * Get list of dates currently cached for target (case-insensitive).
     */
    fun getCachedDates(screen: String, targetName: String): List<String> {
        val db = readableDatabase
        val dates = mutableListOf<String>()
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_TARGET, COL_DAY_DATE),
            "$COL_DAY_SCREEN = ?",
            arrayOf(screen),
            null,
            null,
            "$COL_DAY_DATE ASC"
        )
        cursor.use {
            val cleanTarget = targetName.trim()
            while (it.moveToNext()) {
                val dbTarget = it.getString(0)
                if (dbTarget.equals(cleanTarget, ignoreCase = true)) {
                    dates.add(it.getString(1))
                }
            }
        }
        return dates
    }

    /**
     * Clean up records older than threshold date.
     */
    fun deleteDaysBefore(thresholdDate: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_CACHED_DAYS, "$COL_DAY_DATE < ?", arrayOf(thresholdDate))
            db.delete(TABLE_CACHED_LESSONS, "$COL_DAY_DATE < ?", arrayOf(thresholdDate))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Clear all cached schedule days and individual lessons.
     */
    fun clearAllScheduleCache() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_CACHED_DAYS, null, null)
            db.delete(TABLE_CACHED_LESSONS, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getLastUpdatedTimestamp(screen: String, targetName: String): Long? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_TARGET, COL_DAY_UPDATED_AT),
            "$COL_DAY_SCREEN = ?",
            arrayOf(screen),
            null,
            null,
            null
        )
        val cleanTarget = targetName.trim()
        var maxTime: Long? = null
        cursor.use {
            while (it.moveToNext()) {
                val dbTarget = it.getString(0)
                if (dbTarget.equals(cleanTarget, ignoreCase = true)) {
                    val time = it.getLong(1)
                    if (maxTime == null || time > maxTime!!) {
                        maxTime = time
                    }
                }
            }
        }
        return maxTime
    }

    /**
     * Return all unique cached targets for the screen type.
     */
    fun getAllCachedTargets(screen: String): List<String> {
        val db = readableDatabase
        val targets = mutableListOf<String>()
        val cursor = db.query(
            true,
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_TARGET),
            "$COL_DAY_SCREEN = ?",
            arrayOf(screen),
            null,
            null,
            "$COL_DAY_TARGET ASC",
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                val t = it.getString(0)
                if (!targets.any { existing -> existing.equals(t, ignoreCase = true) }) {
                    targets.add(t)
                }
            }
        }
        return targets
    }

    // ================= Favorites Operations =================

    fun addFavorite(type: String, name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_FAV_TYPE, type)
            put(COL_FAV_NAME, cleanName)
            put(COL_FAV_ADDED_AT, System.currentTimeMillis())
        }
        db.insertWithOnConflict(TABLE_FAVORITES, null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun removeFavorite(type: String, name: String) {
        val cleanName = name.trim()
        val allFavs = getFavorites()
        val matched = allFavs.filter { it.type == type && it.name.equals(cleanName, ignoreCase = true) }
        val db = writableDatabase
        if (matched.isNotEmpty()) {
            for (f in matched) {
                db.delete(TABLE_FAVORITES, "$COL_FAV_TYPE = ? AND $COL_FAV_NAME = ?", arrayOf(type, f.name))
            }
        } else {
            db.delete(TABLE_FAVORITES, "$COL_FAV_TYPE = ? AND $COL_FAV_NAME = ?", arrayOf(type, cleanName))
        }
    }

    fun isFavorite(type: String, name: String): Boolean {
        val cleanName = name.trim()
        val allFavs = getFavorites()
        return allFavs.any { it.type == type && it.name.equals(cleanName, ignoreCase = true) }
    }

    fun getFavorites(): List<FavoriteItem> {
        val db = readableDatabase
        val list = mutableListOf<FavoriteItem>()
        val cursor = db.query(
            TABLE_FAVORITES,
            arrayOf(COL_FAV_ID, COL_FAV_TYPE, COL_FAV_NAME, COL_FAV_ADDED_AT),
            null,
            null,
            null,
            null,
            "$COL_FAV_ADDED_AT DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    FavoriteItem(
                        id = it.getLong(0),
                        type = it.getString(1),
                        name = it.getString(2),
                        addedAt = it.getLong(3)
                    )
                )
            }
        }
        return list
    }

    // ================= Notes Operations (client-local only) =================

    fun addNote(title: String, text: String, noteTime: String): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_NOTE_TITLE, title.trim())
            put(COL_NOTE_TEXT, text.trim())
            put(COL_NOTE_TIME, noteTime)
            put(COL_NOTE_CREATED_AT, java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME).toString())
            put(COL_NOTE_DONE, 0)
        }
        return db.insert(TABLE_NOTES, null, values)
    }

    fun updateNote(id: Long, title: String, text: String, noteTime: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_NOTE_TITLE, title.trim())
            put(COL_NOTE_TEXT, text.trim())
            put(COL_NOTE_TIME, noteTime)
        }
        db.update(TABLE_NOTES, values, "$COL_NOTE_ID = ?", arrayOf(id.toString()))
    }

    fun setNoteDone(id: Long, done: Boolean) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_NOTE_DONE, if (done) 1 else 0)
        }
        db.update(TABLE_NOTES, values, "$COL_NOTE_ID = ?", arrayOf(id.toString()))
    }

    fun deleteNote(id: Long) {
        val db = writableDatabase
        db.delete(TABLE_NOTES, "$COL_NOTE_ID = ?", arrayOf(id.toString()))
    }

    fun getNotes(): List<NoteItem> {
        val db = readableDatabase
        val list = mutableListOf<NoteItem>()
        val cursor = db.query(
            TABLE_NOTES,
            arrayOf(COL_NOTE_ID, COL_NOTE_TITLE, COL_NOTE_TEXT, COL_NOTE_TIME, COL_NOTE_CREATED_AT, COL_NOTE_DONE),
            null,
            null,
            null,
            null,
            "$COL_NOTE_TIME ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    NoteItem(
                        id = it.getLong(0),
                        title = it.getString(1) ?: "",
                        text = it.getString(2),
                        noteTime = it.getString(3),
                        createdAt = it.getString(4) ?: "",
                        isDone = it.getInt(5) == 1
                    )
                )
            }
        }
        return list
    }

    fun getUpcomingNoteIdsAndTimes(): List<Pair<Long, String>> {
        return getNotes()
            .filter { !it.isDone }
            .filter {
                try {
                    java.time.LocalDateTime.parse(it.noteTime)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli() > System.currentTimeMillis()
                } catch (e: Exception) { false }
            }
            .sortedBy { it.noteTime }
            .map { it.id to it.noteTime }
    }

    fun getNoteById(id: Long): NoteItem? = getNotes().firstOrNull { it.id == id }

    // ================= Tracked Subjects Operations =================

    fun addTrackedSubject(subject: String) {
        val clean = subject.trim()
        if (clean.isBlank()) return
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_TRACKED_SUBJECT, clean)
        }
        db.insertWithOnConflict(TABLE_TRACKED_SUBJECTS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun removeTrackedSubject(subject: String) {
        val db = writableDatabase
        db.delete(TABLE_TRACKED_SUBJECTS, "$COL_TRACKED_SUBJECT = ?", arrayOf(subject.trim()))
    }

    fun getTrackedSubjects(): List<String> {
        val db = readableDatabase
        val list = mutableListOf<String>()
        val cursor = db.query(
            TABLE_TRACKED_SUBJECTS,
            arrayOf(COL_TRACKED_SUBJECT),
            null,
            null,
            null,
            null,
            "$COL_TRACKED_SUBJECT ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                val s = it.getString(0)
                list.add(s)
            }
        }
        return list
    }

    fun clearTrackedSubjects() {
        val db = writableDatabase
        db.delete(TABLE_TRACKED_SUBJECTS, null, null)
    }

    // ================= Settings Operations =================

    fun setSetting(key: String, value: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_SETTING_KEY, key)
            put(COL_SETTING_VAL, value)
        }
        db.insertWithOnConflict(TABLE_SETTINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getSetting(key: String, defaultValue: String): String {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_SETTINGS,
            arrayOf(COL_SETTING_VAL),
            "$COL_SETTING_KEY = ?",
            arrayOf(key),
            null,
            null,
            null,
            "1"
        )
        return cursor.use {
            if (it.moveToFirst()) it.getString(0) else defaultValue
        }
    }
}
