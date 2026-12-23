package com.example.booknookv2

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.booknookv2.databinding.ActivityDashboardBinding
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

class DashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDashboardBinding
    private lateinit var viewModel: BookViewModel
    private var userId: Int = -1
    private var lookupDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userId = requireUserIdOrLogin() ?: return

        binding = ActivityDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[BookViewModel::class.java]

        setupStats(userId)
        observeEvents()

        binding.btnAddBook.setOnClickListener {
            startActivity(Intent(this, EditBookActivity::class.java))
        }
        binding.btnAddShelf.setOnClickListener {
            showAddBookcaseDialog()
        }
        binding.btnMyLibrary.setOnClickListener {
            startActivity(Intent(this, LibraryActivity::class.java))
        }
        binding.btnScanBarcode.setOnClickListener { startScan() }
    }

    private fun startScan() {
        // Book barcodes are EAN-13. Limiting the scanner skips QR codes and price add-ons.
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13)
            .build()
        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue ?: return@addOnSuccessListener
                if (Isbn.canonical(raw) == null) {
                    showResultDialog("Not a book barcode", "$raw isn't an ISBN. Scan the barcode that starts with 978 or 979.")
                    return@addOnSuccessListener
                }
                viewModel.lookupAndSave(raw, userId)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Scan failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun observeEvents() {
        viewModel.busy.observe(this) { busy ->
            if (busy) {
                lookupDialog = AlertDialog.Builder(this)
                    .setTitle("Looking up the book")
                    .setMessage("Checking Google Books and Open Library…")
                    .setCancelable(false)
                    .show()
            } else {
                lookupDialog?.dismiss()
                lookupDialog = null
            }
        }
        viewModel.events.observe(this) { event ->
            when (val e = event.getIfNotHandled() ?: return@observe) {
                is BookEvent.ScanSaved -> showScanSavedDialog(e.bookId, e.title)
                is BookEvent.ScanAlreadyOwned -> showAlreadyOwnedDialog(e.bookId, e.title)
                is BookEvent.ScanNotFound -> showResultDialog(
                    "Book not found",
                    "Neither Google Books nor Open Library knows ISBN ${e.isbn}. You can add it by hand with Add Book."
                )
                BookEvent.ScanInvalidIsbn -> showResultDialog("Not a book barcode", "That barcode isn't a valid ISBN.")
                is BookEvent.ScanFailed -> showResultDialog("Couldn't look it up", e.message)
                is BookEvent.ShelfAdded -> Toast.makeText(this, "'${e.name}' added to your library!", Toast.LENGTH_SHORT).show()
                is BookEvent.ShelfFailed -> Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
                else -> Unit
            }
        }
    }

    private fun showScanSavedDialog(bookId: Int, title: String) {
        AlertDialog.Builder(this)
            .setTitle("Book added")
            .setMessage("$title is in your library. Would you like to view or edit it, or scan another?")
            .setPositiveButton("Scan Another") { _, _ -> startScan() }
            .setNeutralButton("View/Edit") { _, _ -> openBook(bookId) }
            .setNegativeButton("Done", null)
            .show()
    }

    private fun showAlreadyOwnedDialog(bookId: Int, title: String) {
        AlertDialog.Builder(this)
            .setTitle("Already in your library")
            .setMessage("$title is already in your library, so it wasn't added again.")
            .setPositiveButton("Scan Another") { _, _ -> startScan() }
            .setNeutralButton("View/Edit") { _, _ -> openBook(bookId) }
            .setNegativeButton("Done", null)
            .show()
    }

    private fun showResultDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun openBook(bookId: Int) {
        // Pass the saved book's id, not the ISBN, so the edit screen doesn't save it a second time.
        startActivity(Intent(this, EditBookActivity::class.java).putExtra(EditBookActivity.EXTRA_BOOK_ID, bookId))
    }

    private fun setupStats(userId: Int) {
        viewModel.getBooksForUser(userId).observe(this) { books ->
            binding.dbCountBooks.text = "Books: ${books.size}"
            binding.dbWishlistCount.text = "Wishlist: ${books.count { it.status == BookStatus.WISHLIST }}"
        }
    }

    private fun showAddBookcaseDialog() {
        val input = android.widget.EditText(this)
        input.hint = "Shelf Name"

        AlertDialog.Builder(this)
            .setTitle("New Bookcase")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.addBookcase(Bookcase(ownerId = userId, shelfName = name))
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroy() {
        lookupDialog?.dismiss()
        super.onDestroy()
    }
}
