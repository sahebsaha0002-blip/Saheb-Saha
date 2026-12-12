package com.example

import com.example.security.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun normalizeAndValidateUsername_works() {
        assertEquals("maya_chen", PasswordHasher.normalizeUsername("  @Maya_Chen "))
        assertTrue(PasswordHasher.isValidUsername("maya_chen"))
        assertTrue(PasswordHasher.isValidUsername("alex.01"))
        assertFalse(PasswordHasher.isValidUsername("ab"))
        assertFalse(PasswordHasher.isValidUsername("bad user!"))
    }
}
