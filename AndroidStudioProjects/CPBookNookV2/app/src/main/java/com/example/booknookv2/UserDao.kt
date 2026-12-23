package com.example.booknookv2

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface UserDao {
    // Login no longer matches the hash in SQL: LoginViewModel loads the user by name and
    // checks the password with PasswordHasher.verify (salted hashes can't be compared in SQL).

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun findById(userId: Int): User?

    @Query("SELECT * FROM users WHERE email = :email COLLATE NOCASE LIMIT 1")
    suspend fun findByEmail(email: String): User?

    @Query("UPDATE users SET passwordHash = :newHash WHERE id = :userId")
    suspend fun updatePassword(userId: Int, newHash: String)

    @Query("SELECT * FROM users WHERE username = :name LIMIT 1")
    suspend fun findByUsername(name: String): User?

    @Insert
    suspend fun register(user: User): Long
}
