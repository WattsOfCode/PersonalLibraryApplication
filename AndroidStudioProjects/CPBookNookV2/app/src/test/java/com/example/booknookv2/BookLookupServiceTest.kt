package com.example.booknookv2

import com.example.booknookv2.BookDetailsMapperTest.Companion.GOOGLE_FULL
import com.example.booknookv2.BookDetailsMapperTest.Companion.GOOGLE_NO_DESCRIPTION
import com.example.booknookv2.BookDetailsMapperTest.Companion.OL_DESCRIPTION_OBJECT
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookLookupServiceTest {

    private val isbn = "9780134685991"

    private fun service(
        google: GoogleBooksService,
        ol: OpenLibraryService,
        cache: LookupCache? = null,
        key: String? = null
    ) = BookLookupService(google, ol, cache, key, retryDelayMs = 0)

    @Test fun googleOnly_completeResultSkipsOpenLibrary() = runTest {
        // Google's result is complete except for nothing worth asking for... it has every field.
        val google = FakeGoogle { googleJson(GOOGLE_FULL) }
        val ol = FakeOpenLibrary { error("should not be called") }
        val r = service(google, ol).lookup("978-0-13-468599-1") as LookupResult.Found
        assertEquals("Effective Java", r.details.title)
        assertEquals(listOf("Google Books"), r.details.sources)
        assertTrue(ol.keys.isEmpty())
        assertEquals(listOf("isbn:9780134685991"), google.queries)
    }

    @Test fun googleMissingDescription_filledFromOpenLibrary() = runTest {
        val google = FakeGoogle { googleJson(GOOGLE_NO_DESCRIPTION) }
        val ol = FakeOpenLibrary { openLibraryJson(OL_DESCRIPTION_OBJECT) }
        val r = service(google, ol).lookup(isbn) as LookupResult.Found
        assertEquals("Object form description.", r.details.description)
        assertEquals(listOf("Java (Computer program language)", "Programming"), r.details.categories)
        assertEquals(412, r.details.pageCount) // Google's value kept
        assertEquals(listOf("Google Books", "Open Library"), r.details.sources)
    }

    @Test fun openLibraryOnly_whenGoogleHasNothing() = runTest {
        val google = FakeGoogle { NO_GOOGLE_RESULT }
        val ol = FakeOpenLibrary { openLibraryJson(OL_DESCRIPTION_OBJECT) }
        val r = service(google, ol).lookup(isbn) as LookupResult.Found
        assertEquals(listOf("Open Library"), r.details.sources)
        assertEquals(listOf("Joshua Bloch"), r.details.authors)
        // Both ISBN forms were tried on Google before falling back.
        assertEquals(listOf("isbn:9780134685991", "isbn:0134685997"), google.queries)
    }

    @Test fun triesIsbn10WhenIsbn13FindsNothing() = runTest {
        val google = FakeGoogle { q -> if (q == "isbn:0134685997") googleJson(GOOGLE_FULL) else NO_GOOGLE_RESULT }
        val r = service(google, FakeOpenLibrary { NO_OL_RESULT }).lookup(isbn) as LookupResult.Found
        assertEquals("Effective Java", r.details.title)
        assertEquals(isbn, r.details.isbn) // stored as ISBN-13 either way
    }

    @Test fun bothEmpty_isNotFound() = runTest {
        val r = service(FakeGoogle { NO_GOOGLE_RESULT }, FakeOpenLibrary { NO_OL_RESULT }).lookup(isbn)
        assertEquals(LookupResult.NotFound(isbn), r)
    }

    @Test fun quotaErrorAndNoBackup_isServiceErrorNotNotFound() = runTest {
        val google = FakeGoogle { throw httpError(429) }
        val r = service(google, FakeOpenLibrary { offline() }).lookup(isbn)
        assertTrue(r is LookupResult.ServiceError)
        // One retry per ISBN form on a 429.
        assertEquals(4, google.queries.size)
    }

    @Test fun offline_isServiceError() = runTest {
        val r = service(FakeGoogle { offline() }, FakeOpenLibrary { offline() }).lookup(isbn)
        assertEquals(LookupResult.ServiceError(BookLookupService.SERVICE_ERROR_MESSAGE), r)
    }

    @Test fun googleQuotaError_fallsBackToOpenLibrary() = runTest {
        val r = service(FakeGoogle { throw httpError(429) }, FakeOpenLibrary { openLibraryJson(OL_DESCRIPTION_OBJECT) })
            .lookup(isbn) as LookupResult.Found
        assertEquals(listOf("Open Library"), r.details.sources)
    }

    @Test fun retriesOnceAfterServerError() = runTest {
        var calls = 0
        val google = FakeGoogle { calls++; if (calls == 1) throw httpError(503) else googleJson(GOOGLE_FULL) }
        val r = service(google, FakeOpenLibrary { NO_OL_RESULT }).lookup(isbn)
        assertTrue(r is LookupResult.Found)
        assertEquals(2, calls)
    }

    @Test fun badRequestIsNotRetried() = runTest {
        val google = FakeGoogle { throw httpError(400) }
        service(google, FakeOpenLibrary { NO_OL_RESULT }).lookup(isbn)
        assertEquals(2, google.queries.size) // one call per ISBN form, no retries
    }

    @Test fun invalidBarcodeNeverCallsTheNetwork() = runTest {
        val google = FakeGoogle { error("should not be called") }
        assertEquals(LookupResult.InvalidIsbn, service(google, FakeOpenLibrary { error("no") }).lookup("4006381333931"))
        assertEquals(LookupResult.InvalidIsbn, service(google, FakeOpenLibrary { error("no") }).lookup("12345"))
    }

    @Test fun cacheIsUsedSoEachBookIsFetchedOnce() = runTest {
        val cache = MemoryCache()
        val google = FakeGoogle { googleJson(GOOGLE_FULL) }
        val svc = service(google, FakeOpenLibrary { NO_OL_RESULT }, cache)
        svc.lookup(isbn)
        val second = svc.lookup("0134685997") as LookupResult.Found
        assertTrue(second.fromCache)
        assertEquals(1, google.queries.size)
    }

    @Test fun partialResultAfterErrorIsNotCached() = runTest {
        val cache = MemoryCache()
        // Google is down; Open Library has only a title, so the result is incomplete.
        val ol = FakeOpenLibrary { openLibraryJson("""{"ISBN:$isbn":{"details":{"title":"Effective Java"}}}""") }
        service(FakeGoogle { offline() }, ol, cache).lookup(isbn)
        assertTrue(cache.saved.isEmpty())
    }

    @Test fun apiKeyIsSentOnlyWhenSet() = runTest {
        val withKey = FakeGoogle { googleJson(GOOGLE_FULL) }
        service(withKey, FakeOpenLibrary { NO_OL_RESULT }, key = "test-key").lookup(isbn)
        assertEquals(listOf<String?>("test-key"), withKey.keys)

        val blank = FakeGoogle { googleJson(GOOGLE_FULL) }
        service(blank, FakeOpenLibrary { NO_OL_RESULT }, key = "").lookup(isbn)
        assertEquals(listOf<String?>(null), blank.keys)
    }
}
