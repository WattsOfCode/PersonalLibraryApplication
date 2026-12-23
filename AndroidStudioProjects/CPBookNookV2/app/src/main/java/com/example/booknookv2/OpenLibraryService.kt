package com.example.booknookv2

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenLibraryService {
    /** @param isbnKey for example "ISBN:9780134685991" */
    @GET("api/books?format=json&jscmd=details")
    suspend fun getBookByIsbn(
        @Query("bibkeys") isbnKey: String
    ): Map<String, OpenLibraryBook>
}

data class OpenLibraryBook(
    val details: OpenLibraryDetails? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null
)

data class OpenLibraryDetails(
    val title: String? = null,
    val subtitle: String? = null,
    val publishers: List<String>? = null,
    @SerializedName("publish_date") val publishDate: String? = null,
    @SerializedName("number_of_pages") val numberOfPages: Int? = null,
    /** Either a plain string or an object like {"type": "/type/text", "value": "..."}. */
    val description: JsonElement? = null,
    /** Usually strings; some records hold objects with a "name" field. */
    val subjects: List<JsonElement>? = null,
    val authors: List<OLAuthor>? = null
)

data class OLAuthor(val name: String? = null)
