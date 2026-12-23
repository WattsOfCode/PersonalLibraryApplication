package com.example.booknookv2

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.google.gson.Gson

/** One saved online lookup, keyed by ISBN-13, stored as JSON. */
@Entity(tableName = "lookup_cache")
data class LookupCacheEntry(
    @PrimaryKey val isbn: String,
    val json: String,
    val fetchedAt: Long
)

@Dao
interface LookupCacheDao {
    @Query("SELECT * FROM lookup_cache WHERE isbn = :isbn LIMIT 1")
    suspend fun get(isbn: String): LookupCacheEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: LookupCacheEntry)
}

/** Room-backed [LookupCache]. Entries older than [maxAgeMs] are looked up again. */
class RoomLookupCache(
    private val dao: LookupCacheDao,
    private val gson: Gson = Gson(),
    private val maxAgeMs: Long = 90L * 24 * 60 * 60 * 1000,
    private val now: () -> Long = System::currentTimeMillis
) : LookupCache {

    override suspend fun get(isbn13: String): BookDetails? {
        val entry = dao.get(isbn13) ?: return null
        if (now() - entry.fetchedAt > maxAgeMs) return null
        return try {
            gson.fromJson(entry.json, BookDetails::class.java)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun put(details: BookDetails) {
        dao.put(LookupCacheEntry(details.isbn, gson.toJson(details), now()))
    }
}
