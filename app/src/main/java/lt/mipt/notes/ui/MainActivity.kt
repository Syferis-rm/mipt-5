package lt.mipt.notes.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.snackbar.Snackbar
import lt.mipt.notes.R
import lt.mipt.notes.data.NoteRepository
import lt.mipt.notes.data.RepositoryProvider
import lt.mipt.notes.data.StorageType
import lt.mipt.notes.data.SyncManager
import lt.mipt.notes.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Note list. The user chooses which storage (SQLite / file) is shown and used.
 * All storage access runs on [Dispatchers.IO]; only the UI update happens on the main thread.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var storage: StorageType
    private var loadJob: Job? = null
    private var syncing = false
    private val adapter = NotesAdapter { note ->
        startActivity(
            Intent(this, NoteDetailActivity::class.java)
                .putExtra(Extras.NOTE_ID, note.id)
                .putExtra(Extras.STORAGE, storage.name)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarInsets()
        setSupportActionBar(binding.toolbar)

        binding.recyclerNotes.adapter = adapter

        storage = RepositoryProvider.getSelectedType(this)
        binding.toggleStorage.check(
            if (storage == StorageType.SQLITE) R.id.buttonSqlite else R.id.buttonFile
        )
        binding.toggleStorage.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            storage = if (checkedId == R.id.buttonSqlite) StorageType.SQLITE else StorageType.FILE
            RepositoryProvider.setSelectedType(this, storage)
            loadNotes()
        }

        binding.fabAdd.setOnClickListener {
            startActivity(
                Intent(this, NoteEditActivity::class.java)
                    .putExtra(Extras.STORAGE, storage.name)
            )
        }
    }

    override fun onResume() {
        super.onResume()
        loadNotes()
    }

    private fun repository(): NoteRepository = RepositoryProvider.get(this, storage)

    private fun loadNotes() {
        val type = storage
        val repo = repository()
        // A newer load (e.g. the user switched storage again) replaces an unfinished one.
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val notes = try {
                withContext(Dispatchers.IO) { repo.getAll() }
            } catch (e: Exception) {
                Snackbar.make(binding.root, getString(R.string.load_failed, e.localizedMessage ?: ""), Snackbar.LENGTH_LONG).show()
                emptyList()
            }
            adapter.submitList(notes)
            binding.textEmpty.isVisible = notes.isEmpty()
            binding.textEmpty.text = getString(R.string.empty_notes, getString(type.labelRes()))
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_sync -> {
            syncStorages()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun syncStorages() {
        if (syncing) return // ignore repeated taps while a sync is running
        syncing = true
        val manager = SyncManager(
            RepositoryProvider.get(this, StorageType.SQLITE),
            RepositoryProvider.get(this, StorageType.FILE)
        )
        lifecycleScope.launch {
            val message = try {
                val result = withContext(Dispatchers.IO) { manager.sync() }
                getString(R.string.sync_done, result.toPrimary, result.toSecondary, result.total)
            } catch (e: Exception) {
                getString(R.string.sync_failed, e.localizedMessage ?: "")
            } finally {
                syncing = false
            }
            loadNotes()
            Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
        }
    }
}
