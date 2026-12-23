package com.example.booknookv2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {
    // Fewer iterations keep the test fast; the format and checks are the same.
    private val fast = 1_000

    @Test fun hashThenVerify() {
        val stored = PasswordHasher.hash("correct horse", fast)
        assertTrue(stored.startsWith("pbkdf2_sha256$"))
        assertTrue(PasswordHasher.verify("correct horse", stored))
    }

    @Test fun wrongPasswordFails() {
        val stored = PasswordHasher.hash("correct horse", fast)
        assertFalse(PasswordHasher.verify("Correct horse", stored))
        assertFalse(PasswordHasher.verify("", stored))
    }

    @Test fun samePasswordGivesDifferentHashes() {
        assertNotEquals(PasswordHasher.hash("same", fast), PasswordHasher.hash("same", fast))
    }

    @Test fun legacyHashCodeIsRecognisedAndFlaggedForUpgrade() {
        val legacy = "hunter22".hashCode().toString()
        assertTrue(PasswordHasher.isLegacy(legacy))
        assertTrue(PasswordHasher.verify("hunter22", legacy))
        assertFalse(PasswordHasher.verify("hunter23", legacy))
        assertTrue(PasswordHasher.needsRehash(legacy))
    }

    @Test fun currentHashNeedsNoRehashButWeakOneDoes() {
        assertFalse(PasswordHasher.needsRehash(PasswordHasher.hash("pw")))
        assertTrue(PasswordHasher.needsRehash(PasswordHasher.hash("pw", fast)))
    }

    @Test fun malformedStoredValuesFailSafely() {
        assertFalse(PasswordHasher.verify("pw", "pbkdf2_sha256$"))
        assertFalse(PasswordHasher.verify("pw", "pbkdf2_sha256\$abc\$zz\$zz"))
        assertFalse(PasswordHasher.verify("pw", "pbkdf2_md5\$1000\$00\$00"))
    }
}
