package com.example.booknookv2

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {

    /** Loans for one user's books only. */
    @Transaction
    @Query("""
        SELECT Loans.* FROM Loans
        JOIN books ON books.id = Loans.bookId
        WHERE books.ownerId = :userId
        ORDER BY Loans.loanDate DESC
    """)
    fun getLoansWithBookForUser(userId: Int): Flow<List<LoanWithBook>>

    @Insert
    suspend fun insertLoan(loan: Loan): Long

    @Update
    suspend fun updateLoan(loan: Loan)

    @Delete
    suspend fun deleteLoan(loan: Loan)
}
