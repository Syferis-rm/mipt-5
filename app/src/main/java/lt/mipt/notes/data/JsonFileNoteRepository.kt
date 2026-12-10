package lt.mipt.notes.data

import android.content.Context
import android.util.Log
import androidx.core.util.AtomicFile
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Secondary storage: a JSON text file in the app's internal storage.
 *
 * Writes go through [AtomicFile], so a crash or a full disk during a write can never leave a
 * half-written or missing file. A file that cannot be parsed does not crash the app: it is
 * moved aside to `notes.json.corrupt-<time>` (so the data can still be recovered by hand)
 * and the storage starts empty.
 */
class JsonFileNoteRepository(context: Context) : NoteRepository {

    private val dir = context.applicationContext.filesDir
    private val file = File(dir, FILE_NAME)
    private val atomicFile = AtomicFile(file)

    override fun getAll(): List<Note> =
        readAll().filter { !it.deleted }.sortedByDescending { it.updatedAt }

    override fun getAllIncludingDeleted(): List<Note> = readAll()

    override fun getById(id: String): Note? =
        readAll().firstOrNull { it.id == id && !it.deleted }

    override fun save(note: Note) = synchronized(LOCK) {
        writeAll(readAll().filter { it.id != note.id } + note)
    }

    override fun delete(id: String) = synchronized(LOCK) {
        val now = System.currentTimeMillis()
        writeAll(readAll().map { if (it.id == id) it.copy(deleted = true, updatedAt = now) else it })
    }

    override fun replaceAll(notes: List<Note>) = synchronized(LOCK) { writeAll(notes) }

    private fun readAll(): List<Note> = synchronized(LOCK) {
        // AtomicFile also falls back to the previous version if a write was interrupted.
        val text = try {
            atomicFile.readFully().toString(Charsets.UTF_8)
        } catch (e: FileNotFoundException) {
            return emptyList() // nothing saved yet
        }
        // Any other IOException propagates: returning an empty list here would let the next
        // save() overwrite notes that merely could not be read.
        if (text.isBlank()) return emptyList()
        return try {
            parse(text)
        } catch (e: JSONException) {
            quarantineCorruptFile(e)
            emptyList()
        }
    }

    private fun parse(text: String): List<Note> {
        val array = JSONArray(text)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Note(
                id = o.getString(KEY_ID),
                title = o.getString(KEY_TITLE),
                content = o.getString(KEY_CONTENT),
                updatedAt = o.getLong(KEY_UPDATED_AT),
                deleted = o.optBoolean(KEY_DELETED, false)
            )
        }
    }

    /** Keeps the unreadable file for manual recovery instead of overwriting or crashing on it. */
    private fun quarantineCorruptFile(cause: Exception) {
        val backup = File(dir, "$FILE_NAME.corrupt-${System.currentTimeMillis()}")
        val moved = file.renameTo(backup)
        Log.w(TAG, "Corrupt $FILE_NAME, moved=$moved to ${backup.name}; starting empty", cause)
        if (!moved) atomicFile.delete()
    }

    private fun writeAll(notes: List<Note>) {
        val array = JSONArray()
        notes.forEach { n ->
            array.put(
                JSONObject()
                    .put(KEY_ID, n.id)
                    .put(KEY_TITLE, n.title)
                    .put(KEY_CONTENT, n.content)
                    .put(KEY_UPDATED_AT, n.updatedAt)
                    .put(KEY_DELETED, n.deleted)
            )
        }
        val out = atomicFile.startWrite()
        try {
            out.write(array.toString(2).toByteArray(Charsets.UTF_8))
            atomicFile.finishWrite(out) // fsync + atomic rename
        } catch (e: IOException) {
            atomicFile.failWrite(out)   // the old file stays intact
            throw e
        }
    }

    companion object {
        const val FILE_NAME = "notes.json"
        private const val TAG = "JsonFileNoteRepository"
        private const val KEY_ID = "id"
        private const val KEY_TITLE = "title"
        private const val KEY_CONTENT = "content"
        private const val KEY_UPDATED_AT = "updatedAt"
        private const val KEY_DELETED = "deleted"

        /** One lock for every instance: [RepositoryProvider] creates a new instance per call. */
        private val LOCK = Any()
    }
}
