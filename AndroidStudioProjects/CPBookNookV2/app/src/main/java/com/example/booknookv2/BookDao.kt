package com.example.booknookv2

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Query("SELECT * FROM books WHERE ownerId = :userId ORDER BY title COLLATE NOCASE")
    fun getBooksForUser(userId: Int): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :bookId AND ownerId = :userId LIMIT 1")
    suspend fun getBookById(bookId: Int, userId: Int): Book?

    @Query("SELECT * FROM books WHERE ownerId = :userId AND bookcaseId = :shelfId ORDER BY title COLLATE NOCASE")
    fun getBooksByShelf(userId: Int, shelfId: Int): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE ownerId = :userId AND isLoaned = 1")
    fun getLoanedBooks(userId: Int): Flow<List<Book>>

    @Query("""
    SELECT books.* FROM books
    LEFT JOIN bookcases ON books.bookcaseId = bookcases.id
    WHERE books.ownerId = :userId
    AND (
        books.title LIKE :query OR
        books.author LIKE :query OR
        books.isbn LIKE :query OR
        bookcases.shelfName LIKE :query
    )
    ORDER BY books.title COLLATE NOCASE
""")
    fun searchUserLibrary(userId: Int, query: String): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE ownerId = :userId AND isbn = :isbn LIMIT 1")
    suspend fun findByIsbn(userId: Int, isbn: String): Book?

    /**
     * Inserts a new book (id = 0) or updates an existing one in place.
     * Upsert never deletes the old row, so the book's loans survive an edit
     * (the old REPLACE strategy deleted and re-inserted, which cascaded to Loans).
     * Returns the new row id, or -1 when an existing row was updated.
     */
    @Upsert
    suspend fun upsertBook(book: Book): Long

    @Update
    suspend fun updateBook(book: Book)

    @Delete
    suspend fun deleteBook(book: Book)
}
