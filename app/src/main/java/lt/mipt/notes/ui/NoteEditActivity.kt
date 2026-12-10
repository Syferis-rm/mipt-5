package lt.mipt.notes.ui

import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lt.mipt.notes.R
import lt.mipt.notes.data.Note
import lt.mipt.notes.data.NoteRepository
import lt.mipt.notes.data.NoteValidator
import lt.mipt.notes.data.RepositoryProvider
import lt.mipt.notes.databinding.ActivityNoteEditBinding

/** Creates a new note or edits an existing one. Empty title/content is rejected. */
class NoteEditActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNoteEditBinding
    private lateinit var repository: NoteRepository
    private var existing: Note? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityNoteEditBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarInsets()
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val storage = intent.storageType()
        repository = RepositoryProvider.get(this, storage)
        val noteId = intent.getStringExtra(Extras.NOTE_ID)

        supportActionBar?.setTitle(if (noteId == null) R.string.new_note else R.string.edit_note)
        binding.textStorage.text = getString(R.string.saving_to, getString(storage.labelRes()))

        binding.editTitle.doAfterTextChanged { binding.layoutTitle.error = null }
        binding.editContent.doAfterTextChanged { binding.layoutContent.error = null }
        binding.buttonSave.setOnClickListener { save() }

        if (noteId != null) {
            // Saving is enabled only after the note is loaded, so an edit cannot become a new note.
            binding.buttonSave.isEnabled = false
            lifecycleScope.launch {
                existing = withContext(Dispatchers.IO) { repository.getById(noteId) }
                if (savedInstanceState == null) {
                    existing?.let {
                        binding.editTitle.setText(it.title)
                        binding.editContent.setText(it.content)
                    }
                }
                binding.buttonSave.isEnabled = true
            }
        }
    }

    private fun save() {
        val title = binding.editTitle.text?.toString().orEmpty().trim()
        val content = binding.editContent.text?.toString().orEmpty().trim()

        val errors = NoteValidator.validate(title, content)
        binding.layoutTitle.error =
            if (NoteValidator.Error.TITLE_EMPTY in errors) getString(R.string.error_title_empty) else null
        binding.layoutContent.error =
            if (NoteValidator.Error.CONTENT_EMPTY in errors) getString(R.string.error_content_empty) else null
        if (errors.isNotEmpty()) return

        val note = existing?.copy(title = title, content = content, updatedAt = System.currentTimeMillis())
            ?: Note(title = title, content = content)
        binding.buttonSave.isEnabled = false // also prevents a double tap from saving twice
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { repository.save(note) }
            Toast.makeText(this@NoteEditActivity, R.string.note_saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
