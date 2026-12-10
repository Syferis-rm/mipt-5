package lt.mipt.notes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import lt.mipt.notes.data.NotesDbHelper.Companion.COL_CONTENT
import lt.mipt.notes.data.NotesDbHelper.Companion.COL_DELETED
import lt.mipt.notes.data.NotesDbHelper.Companion.COL_ID
import lt.mipt.notes.data.NotesDbHelper.Companion.COL_TITLE
import lt.mipt.notes.data.NotesDbHelper.Companion.COL_UPDATED_AT
import lt.mipt.notes.data.NotesDbHelper.Companion.TABLE

/** Primary storage: SQLite database. */
class SqliteNoteRepository(context: Context) : NoteRepository {

    private val helper = NotesDbHelper.getInstance(context)

    override fun getAll(): List<Note> =
        query("$COL_DELETED = 0", null)

    override fun getAllIncludingDeleted(): List<Note> =
        query(null, null)

    override fun getById(id: String): Note? =
        query("$COL_ID = ? AND $COL_DELETED = 0", arrayOf(id)).firstOrNull()

    override fun save(note: Note) {
        helper.writableDatabase.insertWithOnConflict(
            TABLE, null, note.toValues(), SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    override fun delete(id: String) {
        val values = ContentValues().apply {
            put(COL_DELETED, 1)
            put(COL_UPDATED_AT, System.currentTimeMillis())
        }
        helper.writableDatabase.update(TABLE, values, "$COL_ID = ?", arrayOf(id))
    }

    override fun replaceAll(notes: List<Note>) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, null, null)
            notes.forEach { db.insert(TABLE, null, it.toValues()) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun query(selection: String?, args: Array<String>?): List<Note> {
        val result = mutableListOf<Note>()
        helper.readableDatabase.query(
            TABLE, null, selection, args, null, null, "$COL_UPDATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.toNote())
        }
        return result
    }

    private fun Note.toValues() = ContentValues().apply {
        put(COL_ID, id)
        put(COL_TITLE, title)
        put(COL_CONTENT, content)
        put(COL_UPDATED_AT, updatedAt)
        put(COL_DELETED, if (deleted) 1 else 0)
    }

    private fun Cursor.toNote() = Note(
        id = getString(getColumnIndexOrThrow(COL_ID)),
        title = getString(getColumnIndexOrThrow(COL_TITLE)),
        content = getString(getColumnIndexOrThrow(COL_CONTENT)),
        updatedAt = getLong(getColumnIndexOrThrow(COL_UPDATED_AT)),
        deleted = getInt(getColumnIndexOrThrow(COL_DELETED)) == 1
    )
}
