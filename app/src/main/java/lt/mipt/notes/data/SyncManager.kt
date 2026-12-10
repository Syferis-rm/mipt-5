package lt.mipt.notes.data

/**
 * Two-way synchronization between the primary (SQLite) and secondary (JSON file) storage.
 * For every note id the version with the newest [Note.updatedAt] wins; tombstones
 * (deleted notes) are propagated too. Afterwards both storages contain identical data.
 */
class SyncManager(
    private val primary: NoteRepository,
    private val secondary: NoteRepository
) {

    data class Result(
        val toPrimary: Int,
        val toSecondary: Int,
        val total: Int
    )

    fun sync(): Result {
        val primaryById = primary.getAllIncludingDeleted().associateBy { it.id }
        val secondaryById = secondary.getAllIncludingDeleted().associateBy { it.id }

        var toPrimary = 0
        var toSecondary = 0
        val merged = (primaryById.keys + secondaryById.keys).map { id ->
            val p = primaryById[id]
            val s = secondaryById[id]
            when {
                p == null -> { toPrimary++; s!! }
                s == null -> { toSecondary++; p }
                p == s -> p
                s.updatedAt > p.updatedAt -> { toPrimary++; s }
                else -> { toSecondary++; p }
            }
        }

        primary.replaceAll(merged)
        secondary.replaceAll(merged)
        return Result(toPrimary, toSecondary, merged.count { !it.deleted })
    }
}
