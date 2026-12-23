package com.example.booknookv2

import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleBooksService {
    /**
     * @param isbnQuery for example "isbn:9780134685991"
     * @param apiKey free Google Books API key, or null to call without one (shared, low quota).
     */
    @GET("books/v1/volumes")
    suspend fun searchByIsbn(
        @Query("q") isbnQuery: String,
        @Query("key") apiKey: String? = null,
        @Query("maxResults") maxResults: Int = 1,
        @Query("projection") projection: String = "full"
    ): GoogleBooksResponse
}

// Every field is nullable with a default: Gson leaves missing JSON fields null even for
// non-null Kotlin types, which used to crash later (for example a volume with no title).
data class GoogleBooksResponse(
    val totalItems: Int? = null,
    val items: List<BookItem>? = null
)

data class BookItem(val volumeInfo: VolumeInfo? = null)

data class VolumeInfo(
    val title: String? = null,
    val subtitle: String? = null,
    val authors: List<String>? = null,
    val publisher: String? = null,
    val publishedDate: String? = null,
    val description: String? = null,
    val pageCount: Int? = null,
    val categories: List<String>? = null,
    val industryIdentifiers: List<IndustryIdentifier>? = null,
    val imageLinks: ImageLinks? = null
)

data class IndustryIdentifier(val type: String? = null, val identifier: String? = null)

data class ImageLinks(
    val smallThumbnail: String? = null,
    val thumbnail: String? = null,
    val small: String? = null,
    val medium: String? = null
)
