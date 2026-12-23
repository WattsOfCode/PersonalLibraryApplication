package com.example.booknookv2

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Results the screens react to. Replaces matching on message text. */
sealed class BookEvent {
    data class ScanSaved(val bookId: Int, val title: String) : BookEvent()
    data class ScanAlreadyOwned(val bookId: Int, val title: String) : BookEvent()
    data class ScanNotFound(val isbn: String) : BookEvent()
    object ScanInvalidIsbn : BookEvent()
    data class ScanFailed(val message: String) : BookEvent()
    data class Saved(val bookId: Int, val title: String) : BookEvent()
    data class SaveFailed(val message: String) : BookEvent()
    data class Deleted(val title: String) : BookEvent()
    data class DeleteFailed(val message: String) : BookEvent()
    data class ShelfAdded(val name: String) : BookEvent()
    data class ShelfFailed(val message: String) : BookEvent()
}

class BookViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as BookNookApplication).bookRepository

    private val _events = MutableLiveData<Event<BookEvent>>()
    val events: LiveData<Event<BookEvent>> = _events

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    // Library list: one stream driven by the user and the search text, observed once.
    private val libraryUserId = MutableStateFlow(-1)
    private val searchQuery = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val libraryBooks: LiveData<List<Book>> =
        combine(libraryUserId, searchQuery) { userId, query -> userId to query.trim() }
            .flatMapLatest { (userId, query) ->
                when {
                    userId <= 0 -> flowOf(emptyList())
                    query.isEmpty() -> repository.getBooksForUser(userId)
                    else -> repository.searchUserLibrary(userId, "%$query%")
                }
            }
            .asLiveData()

    fun setLibraryUser(userId: Int) { libraryUserId.value = userId }

    fun setSearchQuery(query: String) { searchQuery.value = query }

    fun getBooksForUser(userId: Int): LiveData<List<Book>> = repository.getBooksForUser(userId).asLiveData()

    fun getBookcases(userId: Int): LiveData<List<Bookcase>> = repository.getBookcases(userId).asLiveData()

    fun loadBook(bookId: Int, userId: Int): LiveData<Book?> = liveData { emit(repository.getBook(bookId, userId)) }

    fun addBookcase(bookcase: Bookcase) {
        viewModelScope.launch {
            try {
                repository.insertBookcase(bookcase)
                post(BookEvent.ShelfAdded(bookcase.shelfName))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                post(BookEvent.ShelfFailed("Couldn't add the shelf: ${e.message}"))
            }
        }
    }

    /** Looks the ISBN up online and saves it once. The scan screen passes the new id to the edit screen. */
    fun lookupAndSave(isbn: String, userId: Int) {
        viewModelScope.launch {
            _busy.value = true
            try {
                when (val result = repository.lookupBook(isbn)) {
                    is LookupResult.Found -> {
                        val existing = repository.findByIsbn(userId, result.details.isbn)
                        if (existing != null) {
                            post(BookEvent.ScanAlreadyOwned(existing.id, existing.title))
                        } else {
                            val book = result.details.toBook(ownerId = userId)
                            val id = repository.saveBook(book)
                            post(BookEvent.ScanSaved(id, book.title))
                        }
                    }
                    is LookupResult.NotFound -> post(BookEvent.ScanNotFound(result.isbn))
                    LookupResult.InvalidIsbn -> post(BookEvent.ScanInvalidIsbn)
                    is LookupResult.ServiceError -> post(BookEvent.ScanFailed(result.message))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                post(BookEvent.ScanFailed("Couldn't save the book: ${e.message}"))
            } finally {
                _busy.value = false
            }
        }
    }

    /** Inserts a new book or updates an existing one in place, then reports the result. */
    fun saveBook(book: Book) {
        viewModelScope.launch {
            try {
                val id = repository.saveBook(book)
                post(BookEvent.Saved(id, book.title))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                post(BookEvent.SaveFailed("Couldn't save ${book.title}: ${e.message}"))
            }
        }
    }

    fun deleteBook(book: Book) {
        viewModelScope.launch {
            try {
                repository.deleteBook(book)
                post(BookEvent.Deleted(book.title))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                post(BookEvent.DeleteFailed("Couldn't delete ${book.title}: ${e.message}"))
            }
        }
    }

    private fun post(event: BookEvent) {
        // postValue is safe from any thread; no need to hop to Dispatchers.Main.
        _events.postValue(Event(event))
    }
}
