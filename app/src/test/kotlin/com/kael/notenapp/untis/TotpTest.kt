package com.kael.notenapp.untis

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class TotpTest {
    @Test
    fun base32DecodeRfcVector() {
        assertArrayEquals("12345678901234567890".toByteArray(), Totp.base32Decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
    }

    @Test
    fun otpRfcVector() {
        assertEquals(287082, Totp.otp("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", 59000))
    }
}