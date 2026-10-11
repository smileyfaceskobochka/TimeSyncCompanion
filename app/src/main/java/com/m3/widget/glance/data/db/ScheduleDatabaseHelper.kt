package com.m3.widget.glance.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * SQLite helper managing local persistent storage for 3-day schedules of students and teachers.
 * Guarantees 0ms instant loading in the Glance widget, full offline support, and daily updates.
 */
class ScheduleDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        const val DATABASE_NAME = "timesyncbot_schedule.db"
        const val DATABASE_VERSION = 1

        // Table: cached_days (Aggregated 3-day schedule blocks)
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
        db.execSQL(indexDays)
        db.execSQL(indexLessons)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CACHED_DAYS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CACHED_LESSONS")
        onCreate(db)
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

            // 1. Insert or replace day summary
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

            // 2. Remove previous granular lessons for this day & target
            db.delete(
                TABLE_CACHED_LESSONS,
                "$COL_LESSON_SCREEN = ? AND $COL_LESSON_TARGET = ? AND $COL_LESSON_DATE = ?",
                arrayOf(screen, targetName, date)
            )

            // 3. Insert fresh individual lesson rows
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
     * Returns null if date is not in database.
     */
    fun getGroupedLessonsJson(screen: String, targetName: String, date: String): String? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_JSON),
            "$COL_DAY_SCREEN = ? AND $COL_DAY_TARGET = ? AND $COL_DAY_DATE = ?",
            arrayOf(screen, targetName, date),
            null,
            null,
            null,
            "1"
        )
        return cursor.use {
            if (it.moveToFirst()) {
                it.getString(0)
            } else {
                null
            }
        }
    }

    /**
     * Checks if schedule for a given date is cached in SQLite.
     */
    fun hasCachedDay(screen: String, targetName: String, date: String): Boolean {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_ID),
            "$COL_DAY_SCREEN = ? AND $COL_DAY_TARGET = ? AND $COL_DAY_DATE = ?",
            arrayOf(screen, targetName, date),
            null,
            null,
            null,
            "1"
        )
        return cursor.use { it.moveToFirst() }
    }

    /**
     * Get list of dates currently cached for target.
     */
    fun getCachedDates(screen: String, targetName: String): List<String> {
        val db = readableDatabase
        val dates = mutableListOf<String>()
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf(COL_DAY_DATE),
            "$COL_DAY_SCREEN = ? AND $COL_DAY_TARGET = ?",
            arrayOf(screen, targetName),
            null,
            null,
            "$COL_DAY_DATE ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                dates.add(it.getString(0))
            }
        }
        return dates
    }

    /**
     * Get the latest update timestamp for a target in SQLite.
     */
    fun getLastUpdatedTimestamp(screen: String, targetName: String): Long? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_CACHED_DAYS,
            arrayOf("MAX($COL_DAY_UPDATED_AT)"),
            "$COL_DAY_SCREEN = ? AND $COL_DAY_TARGET = ?",
            arrayOf(screen, targetName),
            null,
            null,
            null
        )
        return cursor.use {
            if (it.moveToFirst() && !it.isNull(0)) {
                it.getLong(0)
            } else {
                null
            }
        }
    }

    /**
     * Clean up records older than threshold date to keep database lean and fresh.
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
}
