package lt.mipt.notes.data

import android.content.Context

/** Creates repositories and remembers which storage the user selected. */
object RepositoryProvider {

    private const val PREFS = "notes_prefs"
    private const val KEY_STORAGE = "selected_storage"

    fun get(context: Context, type: StorageType): NoteRepository = when (type) {
        StorageType.SQLITE -> SqliteNoteRepository(context)
        StorageType.FILE -> JsonFileNoteRepository(context)
    }

    fun getSelectedType(context: Context): StorageType {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STORAGE, StorageType.SQLITE.name)
        return StorageType.entries.firstOrNull { it.name == name } ?: StorageType.SQLITE
    }

    fun setSelectedType(context: Context, type: StorageType) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_STORAGE, type.name).apply()
    }
}
