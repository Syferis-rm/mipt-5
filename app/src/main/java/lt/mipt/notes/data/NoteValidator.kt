package lt.mipt.notes.data

/** Validates user input so that empty notes cannot be saved. */
object NoteValidator {

    enum class Error { TITLE_EMPTY, CONTENT_EMPTY }

    fun validate(title: String, content: String): Set<Error> = buildSet {
        if (title.isBlank()) add(Error.TITLE_EMPTY)
        if (content.isBlank()) add(Error.CONTENT_EMPTY)
    }
}
