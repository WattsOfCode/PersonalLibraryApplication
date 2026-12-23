package com.example.booknookv2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookDetailsMapperTest {

    private val isbn = "9780134685991"

    @Test fun mapsEveryGoogleField() {
        val info = googleJson(GOOGLE_FULL).items!!.first().volumeInfo
        val d = BookDetailsMapper.fromGoogle(isbn, info)!!
        assertEquals("Effective Java", d.title)
        assertEquals(listOf("Joshua Bloch"), d.authors)
        assertEquals("Addison-Wesley Professional", d.publisher)
        assertEquals(2018, d.publishedYear)
        assertEquals(412, d.pageCount)
        assertEquals(listOf("Computers", "Programming"), d.categories)
        assertEquals("The definitive guide to Java & best practices.\nUpdated for Java 9.", d.description)
        assertEquals("https://books.google.com/books/content?id=abc&zoom=1&source=gbs_api", d.coverUrl)
        assertEquals(listOf("Google Books"), d.sources)
    }

    @Test fun googleVolumeWithMissingTitleDoesNotCrash() {
        val info = googleJson("""{"items":[{"volumeInfo":{"authors":["A. Writer"]}}]}""").items!!.first().volumeInfo
        val d = BookDetailsMapper.fromGoogle(isbn, info)!!
        assertNull(d.title)
        assertEquals("Unknown Title", d.toBook(ownerId = 1).title)
    }

    @Test fun openLibraryDescriptionAsObjectAndAsString() {
        val obj = openLibraryJson(OL_DESCRIPTION_OBJECT)["ISBN:$isbn"]
        assertEquals("Object form description.", BookDetailsMapper.fromOpenLibrary(isbn, obj)!!.description)

        val str = openLibraryJson(OL_DESCRIPTION_STRING)["ISBN:$isbn"]
        assertEquals("String form description.", BookDetailsMapper.fromOpenLibrary(isbn, str)!!.description)
    }

    @Test fun mapsOpenLibrarySubjectsPagesCoverAndYear() {
        val ol = openLibraryJson(OL_DESCRIPTION_OBJECT)["ISBN:$isbn"]
        val d = BookDetailsMapper.fromOpenLibrary(isbn, ol)!!
        assertEquals(listOf("Java (Computer program language)", "Programming"), d.categories)
        assertEquals(416, d.pageCount)
        assertEquals(2017, d.publishedYear)
        assertEquals("https://covers.openlibrary.org/b/id/8314135-M.jpg", d.coverUrl)
        assertEquals(listOf("Joshua Bloch"), d.authors)
        assertEquals("Addison-Wesley", d.publisher)
    }

    @Test fun mergeFillsOnlyBlankFieldsAndCreditsBothSources() {
        val google = BookDetails(isbn, title = "Effective Java", authors = listOf("Joshua Bloch"),
            pageCount = 412, sources = listOf("Google Books"))
        val ol = BookDetails(isbn, title = "Effective Java (3rd Edition)", authors = listOf("J. Bloch"),
            pageCount = 416, description = "From Open Library", categories = listOf("Java"),
            coverUrl = "https://covers.openlibrary.org/b/id/1-M.jpg", sources = listOf("Open Library"))

        val merged = BookDetailsMapper.merge(google, ol)!!
        assertEquals("Effective Java", merged.title)          // Google wins where it has a value
        assertEquals(listOf("Joshua Bloch"), merged.authors)
        assertEquals(412, merged.pageCount)
        assertEquals("From Open Library", merged.description) // filled from Open Library
        assertEquals(listOf("Java"), merged.categories)
        assertEquals("https://covers.openlibrary.org/b/id/1-M.jpg", merged.coverUrl)
        assertEquals(listOf("Google Books", "Open Library"), merged.sources)
    }

    @Test fun mergeDoesNotCreditUnusedSource() {
        val google = BookDetails(isbn, title = "T", description = "D", sources = listOf("Google Books"))
        val ol = BookDetails(isbn, title = "Other", sources = listOf("Open Library"))
        assertEquals(listOf("Google Books"), BookDetailsMapper.merge(google, ol)!!.sources)
    }

    @Test fun mergeWithOneSideMissing() {
        val only = BookDetails(isbn, title = "T", sources = listOf("Open Library"))
        assertEquals(only, BookDetailsMapper.merge(null, only))
        assertEquals(only, BookDetailsMapper.merge(only, null))
        assertNull(BookDetailsMapper.merge(null, null))
    }

    @Test fun toBookFillsGenreSourceAndDefaults() {
        val book = BookDetails(isbn, title = "T", categories = listOf("Fantasy", "Adventure"),
            sources = listOf("Google Books", "Open Library")).toBook(ownerId = 7)
        assertEquals(7, book.ownerId)
        assertEquals("Unknown Author", book.author)
        assertEquals("Fantasy, Adventure", book.tagsGenre)
        assertEquals("Google Books + Open Library", book.dataSource)
        assertEquals(BookStatus.OWNED, book.status)
        assertEquals(isbn, book.isbn)
    }

    @Test fun parseYearHandlesCommonFormats() {
        assertEquals(2018, BookDetailsMapper.parseYear("2018-01-06"))
        assertEquals(1999, BookDetailsMapper.parseYear("March 1999"))
        assertEquals(2004, BookDetailsMapper.parseYear("c2004"))
        assertNull(BookDetailsMapper.parseYear("n.d."))
        assertNull(BookDetailsMapper.parseYear(null))
    }

    @Test fun subjectsSkipTagsAndKeepThree() {
        val subjects = openLibraryJson("""{"ISBN:1":{"details":{"title":"T","subjects":
            ["nyt:hardcover-fiction=2020-01-01","Fantasy","fantasy",{"name":"Dragons"},"Magic","Wizards"]}}}""")["ISBN:1"]
        val d = BookDetailsMapper.fromOpenLibrary("1", subjects)!!
        assertEquals(listOf("Fantasy", "Dragons", "Magic"), d.categories)
        assertTrue(d.missingFields.contains("description"))
    }

    companion object {
        val GOOGLE_FULL = """
        {"kind":"books#volumes","totalItems":1,"items":[{"volumeInfo":{
          "title":"Effective Java","authors":["Joshua Bloch"],
          "publisher":"Addison-Wesley Professional","publishedDate":"2018-01-06",
          "description":"<p>The definitive guide to Java &amp; best practices.</p><p>Updated for Java 9.</p>",
          "industryIdentifiers":[{"type":"ISBN_13","identifier":"9780134685991"},{"type":"ISBN_10","identifier":"0134685997"}],
          "pageCount":412,"categories":["Computers / Programming / General"],
          "imageLinks":{"smallThumbnail":"http://books.google.com/books/content?id=abc&zoom=5&edge=curl&source=gbs_api",
                        "thumbnail":"http://books.google.com/books/content?id=abc&zoom=1&edge=curl&source=gbs_api"}
        }}]}""".trimIndent()

        val GOOGLE_NO_DESCRIPTION = """
        {"totalItems":1,"items":[{"volumeInfo":{"title":"Effective Java","authors":["Joshua Bloch"],
          "publisher":"Addison-Wesley Professional","publishedDate":"2018","pageCount":412}}]}""".trimIndent()

        val OL_DESCRIPTION_OBJECT = """
        {"ISBN:9780134685991":{"bib_key":"ISBN:9780134685991",
          "thumbnail_url":"https://covers.openlibrary.org/b/id/8314135-S.jpg",
          "details":{"title":"Effective Java","publishers":["Addison-Wesley"],"publish_date":"Dec 18, 2017",
            "number_of_pages":416,"authors":[{"key":"/authors/OL1A","name":"Joshua Bloch"}],
            "subjects":["Java (Computer program language)","Programming"],
            "description":{"type":"/type/text","value":"Object form description."}}}}""".trimIndent()

        val OL_DESCRIPTION_STRING = """
        {"ISBN:9780134685991":{"details":{"title":"Effective Java","description":"String form description."}}}""".trimIndent()
    }
}
