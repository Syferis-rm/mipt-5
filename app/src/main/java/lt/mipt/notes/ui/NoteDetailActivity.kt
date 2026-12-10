package lt.mipt.notes.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lt.mipt.notes.R
import lt.mipt.notes.data.NoteRepository
import lt.mipt.notes.data.RepositoryProvider
import lt.mipt.notes.databinding.ActivityNoteDetailBinding
import java.text.DateFormat
import java.util.Date

/** Read-only view of a single note with Edit and Delete actions. */
class NoteDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNoteDetailBinding
    private lateinit var repository: NoteRepository
    private lateinit var noteId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityNoteDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarInsets()
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        repository = RepositoryProvider.get(this, intent.storageType())
        noteId = intent.getStringExtra(Extras.NOTE_ID) ?: run { finish(); return }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val note = withContext(Dispatchers.IO) { repository.getById(noteId) }
            if (note == null) {
                Toast.makeText(this@NoteDetailActivity, R.string.note_not_found, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            binding.textTitle.text = note.title
            binding.textContent.text = note.content
            binding.textMeta.text = getString(
                R.string.note_meta,
                getString(intent.storageType().labelRes()),
                DateFormat.getDateTimeInstance().format(Date(note.updatedAt))
            )
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_note_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> {
            finish()
            true
        }
        R.id.action_edit -> {
            startActivity(
                Intent(this, NoteEditActivity::class.java)
                    .putExtra(Extras.NOTE_ID, noteId)
                    .putExtra(Extras.STORAGE, intent.storageType().name)
            )
            true
        }
        R.id.action_delete -> {
            confirmDelete()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_title)
            .setMessage(R.string.delete_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { repository.delete(noteId) }
                    Toast.makeText(this@NoteDetailActivity, R.string.note_deleted, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .show()
    }
}
