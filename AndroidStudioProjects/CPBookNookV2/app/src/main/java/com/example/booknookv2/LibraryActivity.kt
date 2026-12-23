package com.example.booknookv2

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booknookv2.databinding.ActivityLibraryBinding

class LibraryActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLibraryBinding
    private lateinit var bookAdapter: BookAdapter
    private lateinit var viewModel: BookViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val userId = requireUserIdOrLogin() ?: return

        binding = ActivityLibraryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[BookViewModel::class.java]

        bookAdapter = BookAdapter(emptyList()) { selectedBook ->
            val intent = Intent(this, EditBookActivity::class.java)
            intent.putExtra(EditBookActivity.EXTRA_BOOK_ID, selectedBook.id)
            startActivity(intent)
        }
        binding.recyclerViewLibrary.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewLibrary.adapter = bookAdapter

        // One observer for the whole screen. Changing the search text swaps the query underneath,
        // so old searches no longer keep firing and overwrite the list.
        viewModel.setLibraryUser(userId)
        viewModel.libraryBooks.observe(this) { books -> bookAdapter.updateList(books) }

        binding.editSearchInput.doAfterTextChanged { text -> viewModel.setSearchQuery(text?.toString().orEmpty()) }
        binding.btnSearch.setOnClickListener {
            viewModel.setSearchQuery(binding.editSearchInput.text.toString())
        }
    }
}
