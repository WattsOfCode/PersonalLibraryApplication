package com.example.booknookv2

/**
 * ISBN helpers. Pure Kotlin, so they can be unit tested on the JVM.
 */
object Isbn {

    /** Strips spaces, hyphens and other separators. Keeps digits and an X (ISBN-10 check digit). */
    fun normalize(raw: String): String =
        raw.trim().uppercase().filter { it.isDigit() || it == 'X' }

    fun isValidIsbn13(isbn: String): Boolean {
        if (isbn.length != 13 || !isbn.all { it.isDigit() }) return false
        val sum = isbn.take(12).mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
        return (10 - sum % 10) % 10 == isbn[12] - '0'
    }

    fun isValidIsbn10(isbn: String): Boolean {
        if (isbn.length != 10) return false
        if (!isbn.take(9).all { it.isDigit() }) return false
        val last = isbn[9]
        if (!last.isDigit() && last != 'X') return false
        val sum = isbn.mapIndexed { i, c ->
            val v = if (c == 'X') 10 else c - '0'
            v * (10 - i)
        }.sum()
        return sum % 11 == 0
    }

    /** A book barcode (EAN-13 "Bookland") starts with 978 or 979. Other EAN-13s are not books. */
    fun isBookland(isbn13: String): Boolean = isbn13.startsWith("978") || isbn13.startsWith("979")

    fun toIsbn13(isbn10: String): String? {
        if (!isValidIsbn10(isbn10)) return null
        val body = "978" + isbn10.take(9)
        val sum = body.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
        return body + ((10 - sum % 10) % 10)
    }

    /** Only 978-prefixed ISBN-13s have an ISBN-10 form. */
    fun toIsbn10(isbn13: String): String? {
        if (!isValidIsbn13(isbn13) || !isbn13.startsWith("978")) return null
        val body = isbn13.substring(3, 12)
        val sum = body.mapIndexed { i, c -> (c - '0') * (10 - i) }.sum()
        val check = (11 - sum % 11) % 11
        return body + if (check == 10) "X" else check.toString()
    }

    /**
     * Returns the canonical ISBN-13 for a scanned or typed value, or null when it isn't a valid
     * book ISBN. Accepts ISBN-10 and ISBN-13 (978/979 only), with or without hyphens and spaces.
     */
    fun canonical(raw: String): String? {
        val clean = normalize(raw)
        return when (clean.length) {
            13 -> clean.takeIf { isValidIsbn13(it) && isBookland(it) }
            10 -> toIsbn13(clean)
            else -> null
        }
    }
}

/** The sprint checklist's name for [Isbn.normalize]. */
fun normalizeIsbn(raw: String): String = Isbn.normalize(raw)
