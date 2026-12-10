package lt.mipt.notes.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class NotesDbHelper private constructor(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                $COL_ID TEXT PRIMARY KEY,
                $COL_TITLE TEXT NOT NULL,
                $COL_CONTENT TEXT NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                $COL_DELETED INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE")
        onCreate(db)
    }

    companion object {
        @Volatile private var instance: NotesDbHelper? = null

        /**
         * One helper (one connection pool) per process. Separate helpers for the same file
         * would each open their own connection and could hit "database is locked" when
         * background threads write at the same time; a shared helper is never closed.
         */
        fun getInstance(context: Context): NotesDbHelper =
            instance ?: synchronized(this) {
                instance ?: NotesDbHelper(context.applicationContext).also { instance = it }
            }

        const val DB_NAME = "notes.db"
        const val DB_VERSION = 1
        const val TABLE = "notes"
        const val COL_ID = "id"
        const val COL_TITLE = "title"
        const val COL_CONTENT = "content"
        const val COL_UPDATED_AT = "updated_at"
        const val COL_DELETED = "deleted"
    }
}
