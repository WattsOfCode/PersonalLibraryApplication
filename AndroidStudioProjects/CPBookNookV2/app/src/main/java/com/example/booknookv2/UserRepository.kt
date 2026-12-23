package com.example.booknookv2

class UserRepository(private val userDao: UserDao) {

    suspend fun insertUser(user: User): Long = userDao.register(user)

    suspend fun getUserById(userId: Int): User? = userDao.findById(userId)

    suspend fun getUserByEmail(email: String): User? = userDao.findByEmail(email)

    suspend fun getUserByUsername(username: String): User? = userDao.findByUsername(username)

    suspend fun updatePassword(userId: Int, newHash: String) = userDao.updatePassword(userId, newHash)
}
