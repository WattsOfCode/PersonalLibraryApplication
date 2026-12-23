package com.example.booknookv2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IsbnTest {

    @Test fun normalizeStripsHyphensAndSpaces() {
        assertEquals("9780134685991", normalizeIsbn("978-0-13-468599-1 "))
        assertEquals("080442957X", Isbn.normalize(" 0-8044-2957-x"))
    }

    @Test fun validatesIsbn13Checksum() {
        assertTrue(Isbn.isValidIsbn13("9780134685991"))
        assertFalse(Isbn.isValidIsbn13("9780134685992"))
        assertFalse(Isbn.isValidIsbn13("97801346859"))
    }

    @Test fun validatesIsbn10ChecksumIncludingX() {
        assertTrue(Isbn.isValidIsbn10("0134685997"))
        assertTrue(Isbn.isValidIsbn10("080442957X"))
        assertFalse(Isbn.isValidIsbn10("0134685998"))
    }

    @Test fun convertsBetweenForms() {
        assertEquals("9780134685991", Isbn.toIsbn13("0134685997"))
        assertEquals("0134685997", Isbn.toIsbn10("9780134685991"))
        assertEquals("080442957X", Isbn.toIsbn10("9780804429573"))
        // 979 ISBNs have no ISBN-10 form.
        assertNull(Isbn.toIsbn10("9791032305690"))
    }

    @Test fun canonicalAcceptsBooksOnly() {
        assertEquals("9780134685991", Isbn.canonical("0-13-468599-7"))
        assertEquals("9780134685991", Isbn.canonical("978-0-13-468599-1"))
        assertEquals("9791032305690", Isbn.canonical("9791032305690"))
        // A valid EAN-13 that isn't a book (a grocery barcode).
        assertNull(Isbn.canonical("4006381333931"))
        assertNull(Isbn.canonical("9780134685992"))
        assertNull(Isbn.canonical("hello"))
    }
}
