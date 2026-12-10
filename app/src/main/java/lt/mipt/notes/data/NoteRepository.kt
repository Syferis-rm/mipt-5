package lt.mipt.notes.data

/** Common contract implemented by every storage backend. */
interface NoteRepository {
    /** Visible (non-deleted) notes, newest first. */
    fun getAll(): List<Note>

    /** All notes including tombstones; used by synchronization. */
    fun getAllIncludingDeleted(): List<Note>

    fun getById(id: String): Note?

    /** Inserts or replaces a note with the same id. */
    fun save(note: Note)

    /** Marks a note as deleted (tombstone). */
    fun delete(id: String)

    /** Replaces the whole content of the storage. */
    fun replaceAll(notes: List<Note>)
}
