package lt.mipt.notes.ui

import android.content.Intent
import lt.mipt.notes.data.StorageType

object Extras {
    const val NOTE_ID = "extra_note_id"
    const val STORAGE = "extra_storage"
}

fun Intent.storageType(): StorageType =
    StorageType.entries.firstOrNull { it.name == getStringExtra(Extras.STORAGE) } ?: StorageType.SQLITE
