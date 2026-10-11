package com.m3.widget.glance.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.m3.widget.glance.data.FavoriteItem

/**
 * SQLite helper managing local persistent storage for 3-day and week schedules of students and teachers,
 * bookmarks / favorites, and application settings.
 */
class ScheduleDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        const val DATABASE_NAME = "timesyncbot_schedule.db"
        const val DATABASE_VERSION = 2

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

        val indexDays = """
            CREATE INDEX IF NOT EXISTS idx_cached_days_query 
            ON $TABLE_CACHED_DAYS($COL_DAY_SCREEN, $COL_DAY_TARGET, $COL_DAY_DATE);
        """.trimIndent()

        val indexLessons = """
            CREATE INDEX IF NOT EXISTS idx_cached_lessons_query 
            ON $TABLE_CACHED_LESSONS($COL_LESSON_SCREEN, $COL_LESSON_TARGET, $COL_LESSON_DATE);
        """.trimIndent()

        db.execSQL(createDaysTable)
        db.execSQL(createLessonsTable)
        db.execSQL(createFavoritesTable)
        db.execSQL(createSettingsTable)
        db.execSQL(indexDays)
        db.execSQL(indexLessons)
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
