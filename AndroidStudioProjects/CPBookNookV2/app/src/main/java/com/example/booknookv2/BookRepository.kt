package com.example.booknookv2

import kotlinx.coroutines.flow.Flow

class BookRepository(
    private val bookDao: BookDao,
    private val bookcaseDao: BookcaseDao,
    private val lookupService: BookLookupService
) {

    /** Looks an ISBN up online (cache, Google Books, then Open Library). Never throws. */
    suspend fun lookupBook(isbn: String): LookupResult = lookupService.lookup(isbn)

    fun getBooksForUser(userId: Int): Flow<List<Book>> = bookDao.getBooksForUser(userId)

    suspend fun getBook(bookId: Int, userId: Int): Book? = bookDao.getBookById(bookId, userId)

    suspend fun findByIsbn(userId: Int, isbn: String): Book? = bookDao.findByIsbn(userId, isbn)

    /** Inserts or updates in place. Returns the book's id. */
    suspend fun saveBook(book: Book): Int {
        val rowId = bookDao.upsertBook(book)
        return if (book.id > 0) book.id else rowId.toInt()
    }

    suspend fun deleteBook(book: Book) = bookDao.deleteBook(book)

    fun searchUserLibrary(userId: Int, query: String): Flow<List<Book>> =
        bookDao.searchUserLibrary(userId, query)

    fun getBookcases(userId: Int): Flow<List<Bookcase>> = bookcaseDao.getBookcasesForUser(userId)

    suspend fun insertBookcase(bookcase: Bookcase): Long = bookcaseDao.insert(bookcase)
}
