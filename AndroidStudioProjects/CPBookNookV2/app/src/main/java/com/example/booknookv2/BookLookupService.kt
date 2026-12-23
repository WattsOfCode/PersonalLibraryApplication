package com.example.booknookv2

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

/** What a lookup found, so the screen can tell "not found" apart from "couldn't reach the service". */
sealed class LookupResult {
    data class Found(val details: BookDetails, val fromCache: Boolean = false) : LookupResult()
    data class NotFound(val isbn: String) : LookupResult()
    object InvalidIsbn : LookupResult()
    data class ServiceError(val message: String) : LookupResult()
}

/** Saves finished lookups so each book is fetched once per device. */
interface LookupCache {
    suspend fun get(isbn13: String): BookDetails?
    suspend fun put(details: BookDetails)
}

/**
 * Looks a book up by ISBN at no cost:
 * 1. the local cache, then
 * 2. Google Books (free; a free API key raises the shared quota), then
 * 3. Open Library (free), only when Google left a field blank or found nothing.
 *
 * Both the ISBN-13 and, when one exists, the ISBN-10 form are tried.
 * Network errors and quota errors come back as [LookupResult.ServiceError], never as "not found".
 */
class BookLookupService(
    private val google: GoogleBooksService,
    private val openLibrary: OpenLibraryService,
    private val cache: LookupCache? = null,
    private val googleApiKey: String? = null,
    private val retryDelayMs: Long = 1_500
) {

    suspend fun lookup(rawIsbn: String): LookupResult {
        val isbn13 = Isbn.canonical(rawIsbn) ?: return LookupResult.InvalidIsbn
        cache?.get(isbn13)?.let { return LookupResult.Found(it, fromCache = true) }

        val keys = listOfNotNull(isbn13, Isbn.toIsbn10(isbn13))
        var hadError = false

        var fromGoogle: BookDetails? = null
        for (key in keys) {
            val outcome = attempt { google.searchByIsbn("isbn:$key", googleApiKey?.takeIf { it.isNotBlank() }) }
            if (outcome.isFailure) { hadError = true; continue }
            val response = outcome.getOrNull()
            val info = response?.items?.firstNotNullOfOrNull { it.volumeInfo }
            fromGoogle = BookDetailsMapper.fromGoogle(isbn13, info)
            if (fromGoogle != null) break
        }

        var fromOpenLibrary: BookDetails? = null
        if (fromGoogle == null || !fromGoogle.isComplete) {
            for (key in keys) {
                val bibKey = "ISBN:$key"
                val outcome = attempt { openLibrary.getBookByIsbn(bibKey) }
                if (outcome.isFailure) { hadError = true; continue }
                fromOpenLibrary = BookDetailsMapper.fromOpenLibrary(isbn13, outcome.getOrNull()?.get(bibKey))
                if (fromOpenLibrary != null) break
            }
        }

        val merged = BookDetailsMapper.merge(fromGoogle, fromOpenLibrary)
        return when {
            merged != null -> {
                // A partial result after an error is shown but not cached, so the next scan tries again.
                if (!hadError || merged.isComplete) cache?.put(merged)
                LookupResult.Found(merged)
            }
            hadError -> LookupResult.ServiceError(SERVICE_ERROR_MESSAGE)
            else -> LookupResult.NotFound(isbn13)
        }
    }

    /** Runs [call], retrying once after a short wait on a timeout, a 429 or a 5xx. */
    private suspend fun <T> attempt(call: suspend () -> T): Result<T> {
        repeat(2) { tryNumber ->
            try {
                return Result.success(call())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val retryable = when (e) {
                    is HttpException -> e.code() == 429 || e.code() >= 500
                    is IOException -> true
                    else -> false
                }
                if (!retryable || tryNumber == 1) return Result.failure(e)
                delay(retryDelayMs)
            }
        }
        return Result.failure(IllegalStateException("unreachable"))
    }

    companion object {
        const val SERVICE_ERROR_MESSAGE = "Can't reach the book service right now. Check your connection and try again."
    }
}
