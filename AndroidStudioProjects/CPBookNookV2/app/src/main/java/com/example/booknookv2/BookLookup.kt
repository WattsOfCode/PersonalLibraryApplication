package com.example.booknookv2

import com.google.gson.JsonElement

/**
 * Book details found online for one ISBN, before they become a [Book] row.
 * Pure Kotlin (no Android), so the mapping and merge rules are unit tested on the JVM.
 */
data class BookDetails(
    val isbn: String = "",
    val title: String? = null,
    val authors: List<String> = emptyList(),
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val pageCount: Int? = null,
    val categories: List<String> = emptyList(),
    val description: String? = null,
    val coverUrl: String? = null,
    /** Which services supplied data, in order, for example ["Google Books", "Open Library"]. */
    val sources: List<String> = emptyList()
) {
    /** The fields the second service is asked to fill when the first one left them blank. */
    val missingFields: Set<String>
        get() = buildSet {
            if (title.isNullOrBlank()) add("title")
            if (authors.isEmpty()) add("authors")
            if (description.isNullOrBlank()) add("description")
            if (categories.isEmpty()) add("categories")
            if (pageCount == null) add("pageCount")
            if (coverUrl.isNullOrBlank()) add("cover")
            if (publisher.isNullOrBlank()) add("publisher")
            if (publishedYear == null) add("publishedYear")
        }

    val isComplete: Boolean get() = missingFields.isEmpty()

    fun toBook(ownerId: Int, bookcaseId: Int? = null, status: String = BookStatus.OWNED): Book = Book(
        ownerId = ownerId,
        bookcaseId = bookcaseId,
        title = title?.takeIf { it.isNotBlank() } ?: "Unknown Title",
        author = authors.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "Unknown Author",
        publisher = publisher,
        publishedYear = publishedYear,
        pageCount = pageCount,
        tagsGenre = categories.takeIf { it.isNotEmpty() }?.joinToString(", "),
        isbn = isbn,
        summary = description,
        status = status,
        imageUrl = coverUrl,
        dataSource = sources.takeIf { it.isNotEmpty() }?.joinToString(" + ")
    )
}

object BookDetailsMapper {
    const val GOOGLE = "Google Books"
    const val OPEN_LIBRARY = "Open Library"
    private const val MAX_CATEGORIES = 3

    fun fromGoogle(isbn: String, info: VolumeInfo?): BookDetails? {
        if (info == null) return null
        val details = BookDetails(
            isbn = isbn,
            title = info.title.clean(),
            authors = info.authors.orEmpty().mapNotNull { it.clean() },
            publisher = info.publisher.clean(),
            publishedYear = parseYear(info.publishedDate),
            pageCount = info.pageCount?.takeIf { it > 0 },
            categories = googleCategories(info.categories),
            description = cleanDescription(info.description),
            coverUrl = googleCover(info.imageLinks),
            sources = listOf(GOOGLE)
        )
        return details.takeIf { it.hasAnyData() }
    }

    fun fromOpenLibrary(isbn: String, book: OpenLibraryBook?): BookDetails? {
        val d = book?.details ?: return null
        val details = BookDetails(
            isbn = isbn,
            title = d.title.clean(),
            authors = d.authors.orEmpty().mapNotNull { it.name.clean() },
            publisher = d.publishers?.firstNotNullOfOrNull { it.clean() },
            publishedYear = parseYear(d.publishDate),
            pageCount = d.numberOfPages?.takeIf { it > 0 },
            categories = openLibrarySubjects(d.subjects),
            description = cleanDescription(textOf(d.description)),
            coverUrl = openLibraryCover(book.thumbnailUrl),
            sources = listOf(OPEN_LIBRARY)
        )
        return details.takeIf { it.hasAnyData() }
    }

    /** Fields from [primary] win; any blank field is filled from [secondary]. */
    fun merge(primary: BookDetails?, secondary: BookDetails?): BookDetails? {
        if (primary == null) return secondary
        if (secondary == null) return primary
        val merged = BookDetails(
            isbn = primary.isbn,
            title = primary.title ?: secondary.title,
            authors = primary.authors.ifEmpty { secondary.authors },
            publisher = primary.publisher ?: secondary.publisher,
            publishedYear = primary.publishedYear ?: secondary.publishedYear,
            pageCount = primary.pageCount ?: secondary.pageCount,
            categories = primary.categories.ifEmpty { secondary.categories },
            description = primary.description ?: secondary.description,
            coverUrl = primary.coverUrl ?: secondary.coverUrl,
            sources = primary.sources
        )
        // Credit the second service only when it actually filled something.
        return if (merged != primary) merged.copy(sources = (primary.sources + secondary.sources).distinct()) else merged
    }

    fun parseYear(date: String?): Int? =
        date?.let { Regex("(1[5-9]|20)\\d{2}").find(it)?.value?.toIntOrNull() }

    /** Google gives "Computers / Programming / General": keep the specific parts, drop "General". */
    fun googleCategories(raw: List<String>?): List<String> =
        raw.orEmpty()
            .flatMap { it.split("/") }
            .mapNotNull { it.clean() }
            .filterNot { it.equals("General", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(MAX_CATEGORIES)

    /** Open Library lists many subjects; keep the first few readable ones. */
    fun openLibrarySubjects(raw: List<JsonElement>?): List<String> =
        raw.orEmpty()
            .mapNotNull { el ->
                when {
                    el.isJsonPrimitive -> el.asString
                    el.isJsonObject -> el.asJsonObject.get("name")?.takeIf { it.isJsonPrimitive }?.asString
                    else -> null
                }.clean()
            }
            .filterNot { it.contains(':') || it.length > 40 } // skips "nyt:..." tags and long phrases
            .distinctBy { it.lowercase() }
            .take(MAX_CATEGORIES)

    /** Open Library's description is a plain string or {"type": "/type/text", "value": "..."}. */
    fun textOf(el: JsonElement?): String? = when {
        el == null || el.isJsonNull -> null
        el.isJsonPrimitive -> el.asString
        el.isJsonObject -> el.asJsonObject.get("value")?.takeIf { it.isJsonPrimitive }?.asString
        else -> null
    }

    /** Google descriptions can hold simple HTML. Turns it into plain text. */
    fun cleanDescription(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val text = raw
            .replace(Regex("(?i)<br\\s*/?>|</p>\\s*<p>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
            .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
            .lines().joinToString("\n") { it.trim() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return text.ifBlank { null }
    }

    fun googleCover(links: ImageLinks?): String? {
        val url = links?.let { it.thumbnail ?: it.smallThumbnail ?: it.small ?: it.medium } ?: return null
        return url.replaceFirst("http://", "https://").replace("&edge=curl", "")
    }

    /** Open Library's thumbnail is the small (-S) size; the medium (-M) one reads better in the app. */
    fun openLibraryCover(url: String?): String? =
        url.clean()?.replaceFirst("http://", "https://")?.replace("-S.jpg", "-M.jpg")

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun BookDetails.hasAnyData(): Boolean =
        title != null || authors.isNotEmpty() || description != null
}

/** Allowed values for [Book.status]. */
object BookStatus {
    const val OWNED = "Owned"
    const val READ = "Read"
    const val WISHLIST = "Wishlist"
}
