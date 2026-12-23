package com.example.booknookv2

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import coil.load
import com.example.booknookv2.databinding.ActivityEditBookBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class EditBookActivity : AppCompatActivity() {
    private lateinit var binding: ActivityEditBookBinding
    private lateinit var viewModel: BookViewModel
    private var userId: Int = -1

    private var allBookcases: List<Bookcase> = emptyList()
    private var selectedBookcaseId: Int? = null

    /** The book being edited, or null when adding a new one. Unedited fields are kept from it. */
    private var loadedBook: Book? = null
    private var bookId: Int = -1

    /** A picked cover, already copied into app storage so it still loads after a restart. */
    private var pickedCoverPath: String? = null

    private val pickMedia =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) copyCoverToAppStorage(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userId = requireUserIdOrLogin() ?: return

        binding = ActivityEditBookBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[BookViewModel::class.java]

        savedInstanceState?.let {
            if (it.containsKey(STATE_SHELF_ID)) selectedBookcaseId = it.getInt(STATE_SHELF_ID)
            pickedCoverPath = it.getString(STATE_COVER)
            pickedCoverPath?.let { path -> binding.imgBookCoverPreview.load(path) }
        }

        setupBookcaseMenu()
        observeEvents()

        bookId = intent.getIntExtra(EXTRA_BOOK_ID, -1)
        if (bookId > 0) {
            binding.btnDeleteBook.visibility = View.VISIBLE
            viewModel.loadBook(bookId, userId).observe(this) { book ->
                if (book == null) {
                    Toast.makeText(this, "That book is no longer in your library", Toast.LENGTH_SHORT).show()
                    finish()
                    return@observe
                }
                loadedBook = book
                // After rotation the views already hold what the user typed; don't overwrite it.
                if (savedInstanceState == null) populateFields(book)
                binding.btnDeleteBook.setOnClickListener { showDeleteConfirmation(book) }
            }
        }

        binding.btnSaveBook.setOnClickListener { saveBook() }
        binding.btnBackBook.setOnClickListener { finish() }
        binding.imgBookCoverPreview.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedBookcaseId?.let { outState.putInt(STATE_SHELF_ID, it) }
        outState.putString(STATE_COVER, pickedCoverPath)
    }

    private fun observeEvents() {
        viewModel.events.observe(this) { event ->
            when (val e = event.getIfNotHandled() ?: return@observe) {
                // Finish only once the database has confirmed the save or delete.
                is BookEvent.Saved -> {
                    Toast.makeText(this, "Saved ${e.title}", Toast.LENGTH_SHORT).show()
                    finish()
                }
                is BookEvent.Deleted -> {
                    Toast.makeText(this, "Removed ${e.title}", Toast.LENGTH_SHORT).show()
                    finish()
                }
                is BookEvent.SaveFailed -> {
                    binding.btnSaveBook.isEnabled = true
                    Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
                }
                is BookEvent.DeleteFailed -> Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
                else -> Unit
            }
        }
    }

    private fun showDeleteConfirmation(book: Book) {
        AlertDialog.Builder(this)
            .setTitle("Delete Book")
            .setMessage("Are you sure you want to remove '${book.title}' from your library?")
            .setPositiveButton("Delete") { _, _ -> viewModel.deleteBook(book) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun populateFields(book: Book) {
        binding.editBookTitle.setText(book.title)
        binding.editBookAuthor.setText(book.author)
        binding.editBookIsbn.setText(book.isbn)
        binding.editBookGenre.setText(book.tagsGenre)
        binding.editBookPublisher.setText(book.publisher)
        binding.editBookYear.setText(book.publishedYear?.toString() ?: "")
        binding.editBookPages.setText(book.pageCount?.toString() ?: "")
        binding.editBookSummary.setText(book.summary)
        binding.editBookNotes.setText(book.myNotes)
        binding.switchIsLoaned.isChecked = book.isLoaned

        when (book.status) {
            BookStatus.READ -> binding.radioStatusRead.isChecked = true
            BookStatus.WISHLIST -> binding.radioStatusWishlist.isChecked = true
            else -> binding.radioStatusOwned.isChecked = true
        }

        selectedBookcaseId = book.bookcaseId
        showSelectedShelf()

        val cover = book.coverImagePath ?: book.imageUrl
        if (!cover.isNullOrEmpty()) {
            binding.imgBookCoverPreview.load(cover) {
                placeholder(R.drawable.ic_book_placeholder)
                error(R.drawable.ic_book_placeholder)
            }
        }
    }

    private fun selectedStatus(): String = when (binding.radioGroupStatus.checkedRadioButtonId) {
        R.id.radio_status_read -> BookStatus.READ
        R.id.radio_status_wishlist -> BookStatus.WISHLIST
        else -> BookStatus.OWNED
    }

    private fun saveBook() {
        val title = binding.editBookTitle.text.toString().trim()
        val author = binding.editBookAuthor.text.toString().trim()

        if (title.isEmpty() || author.isEmpty()) {
            Toast.makeText(this, "Please fill in required fields (*)", Toast.LENGTH_SHORT).show()
            return
        }

        // Start from the stored book so fields this screen doesn't show (cover URL, data source)
        // are kept, then apply what's on screen.
        val base = loadedBook ?: Book(ownerId = userId, bookcaseId = null, title = title, author = author)
        val book = base.copy(
            ownerId = userId,
            title = title,
            author = author,
            isbn = binding.editBookIsbn.text.toString().trim().ifEmpty { null },
            publisher = binding.editBookPublisher.text.toString().trim().ifEmpty { null },
            publishedYear = binding.editBookYear.text.toString().toIntOrNull(),
            tagsGenre = binding.editBookGenre.text.toString().trim().ifEmpty { null },
            pageCount = binding.editBookPages.text.toString().toIntOrNull()?.takeIf { it > 0 },
            summary = binding.editBookSummary.text.toString().trim().ifEmpty { null },
            myNotes = binding.editBookNotes.text.toString().ifEmpty { null },
            status = selectedStatus(),
            isLoaned = binding.switchIsLoaned.isChecked,
            bookcaseId = selectedBookcaseId,
            coverImagePath = pickedCoverPath ?: base.coverImagePath
        )
        binding.btnSaveBook.isEnabled = false
        viewModel.saveBook(book)
    }

    private fun setupBookcaseMenu() {
        viewModel.getBookcases(userId).observe(this) { bookcases ->
            allBookcases = bookcases
            val adapter = ArrayAdapter(
                this@EditBookActivity,
                android.R.layout.simple_dropdown_item_1line,
                bookcases.map { it.shelfName }
            )
            binding.autoCompleteBookcase.setAdapter(adapter)
            binding.autoCompleteBookcase.setOnItemClickListener { _, _, position, _ ->
                selectedBookcaseId = allBookcases[position].id
            }
            showSelectedShelf()
        }
    }

    /** Shelves and the book load separately; this runs after either one arrives. */
    private fun showSelectedShelf() {
        val shelf = allBookcases.find { it.id == selectedBookcaseId } ?: return
        binding.autoCompleteBookcase.setText(shelf.shelfName, false)
    }

    /**
     * The photo picker only grants temporary access to the picked image, so saving its link meant
     * the cover could vanish after a restart. Copy the image into app storage and save that file.
     */
    private fun copyCoverToAppStorage(uri: Uri) {
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val dir = File(filesDir, "covers").apply { mkdirs() }
                    val file = File(dir, "${UUID.randomUUID()}.jpg")
                    val copied = contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (copied == null) null else Uri.fromFile(file).toString()
                } catch (e: Exception) {
                    null
                }
            }
            if (saved == null) {
                Toast.makeText(this@EditBookActivity, "Couldn't use that image", Toast.LENGTH_SHORT).show()
            } else {
                pickedCoverPath = saved
                binding.imgBookCoverPreview.load(saved)
            }
        }
    }

    companion object {
        const val EXTRA_BOOK_ID = "BOOK_ID"
        private const val STATE_SHELF_ID = "selected_shelf_id"
        private const val STATE_COVER = "picked_cover"
    }
}
