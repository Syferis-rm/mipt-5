package lt.mipt.notes.data

import java.util.UUID

/**
 * A single note. [id] is a UUID so the same note can be identified across storages.
 * [deleted] is a tombstone flag: deleted notes are kept (hidden) so that a deletion
 * can be propagated by synchronization instead of being "resurrected".
 */
data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false
)
