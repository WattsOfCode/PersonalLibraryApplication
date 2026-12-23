package com.example.booknookv2

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookcaseDao {
    @Query("SELECT * FROM bookcases WHERE ownerId = :userId ORDER BY shelfName COLLATE NOCASE")
    fun getBookcasesForUser(userId: Int): Flow<List<Bookcase>>

    // ABORT, not REPLACE: REPLACE deletes the old row first, which would set every book's
    // bookcaseId on that shelf to null through the SET_NULL foreign key.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(bookcase: Bookcase): Long

    @Delete
    suspend fun deleteBookcase(bookcase: Bookcase)
}
