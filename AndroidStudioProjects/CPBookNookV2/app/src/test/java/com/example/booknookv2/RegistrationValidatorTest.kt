package com.example.booknookv2

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RegistrationValidatorTest {
    @Test fun acceptsGoodInput() {
        assertNull(RegistrationValidator.validate(" reader_1 ", "me@example.com ", "longenough"))
    }

    @Test fun rejectsBadInput() {
        assertNotNull(RegistrationValidator.validate("ab", "me@example.com", "longenough"))
        assertNotNull(RegistrationValidator.validate("reader", "not-an-email", "longenough"))
        assertNotNull(RegistrationValidator.validate("reader", "me@example.com", "short"))
        assertNotNull(RegistrationValidator.validate("has space", "me@example.com", "longenough"))
    }
}
