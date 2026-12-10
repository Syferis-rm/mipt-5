package lt.mipt.notes.ui

import androidx.annotation.StringRes
import lt.mipt.notes.R
import lt.mipt.notes.data.StorageType

@StringRes
fun StorageType.labelRes(): Int = when (this) {
    StorageType.SQLITE -> R.string.storage_sqlite
    StorageType.FILE -> R.string.storage_file
}
