package com.example.booknookv2

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Test doubles for the two book services. Responses are parsed with Gson, as Retrofit would. */
private val gson = Gson()

fun googleJson(json: String): GoogleBooksResponse = gson.fromJson(json, GoogleBooksResponse::class.java)

fun openLibraryJson(json: String): Map<String, OpenLibraryBook> =
    gson.fromJson(json, object : TypeToken<Map<String, OpenLibraryBook>>() {}.type)

fun httpError(code: Int): HttpException =
    HttpException(Response.error<Any>(code, ResponseBody.create("application/json".toMediaType(), "{}")))

class FakeGoogle(private val handler: (String) -> GoogleBooksResponse) : GoogleBooksService {
    val queries = mutableListOf<String>()
    val keys = mutableListOf<String?>()
    override suspend fun searchByIsbn(isbnQuery: String, apiKey: String?, maxResults: Int, projection: String): GoogleBooksResponse {
        queries += isbnQuery
        keys += apiKey
        return handler(isbnQuery)
    }
}

class FakeOpenLibrary(private val handler: (String) -> Map<String, OpenLibraryBook>) : OpenLibraryService {
    val keys = mutableListOf<String>()
    override suspend fun getBookByIsbn(isbnKey: String): Map<String, OpenLibraryBook> {
        keys += isbnKey
        return handler(isbnKey)
    }
}

class MemoryCache : LookupCache {
    val saved = mutableMapOf<String, BookDetails>()
    override suspend fun get(isbn13: String): BookDetails? = saved[isbn13]
    override suspend fun put(details: BookDetails) { saved[details.isbn] = details }
}

val NO_GOOGLE_RESULT = googleJson("""{"kind":"books#volumes","totalItems":0}""")
val NO_OL_RESULT: Map<String, OpenLibraryBook> = emptyMap()

fun offline(): Nothing = throw IOException("Unable to resolve host")
