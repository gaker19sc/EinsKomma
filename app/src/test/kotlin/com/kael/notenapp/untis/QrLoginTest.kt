package com.kael.notenapp.untis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrLoginTest {
    @Test
    fun parseFull() {
        val c = QrLogin.parse("untis://setschool?school=gymnasium-am-kattenberge&user=max&key=SECRET123")!!
        assertEquals("gymnasium-am-kattenberge", c.school)
        assertEquals("max", c.user)
        assertEquals("SECRET123", c.key)
    }

    @Test
    fun parseMissingKey() {
        val c = QrLogin.parse("untis://setschool?school=gymnasium-am-kattenberge&user=max")!!
        assertEquals("gymnasium-am-kattenberge", c.school)
        assertEquals("max", c.user)
        assertNull(c.key)
    }

    @Test
    fun parseGarbage() {
        assertNull(QrLogin.parse("not a qr code"))
    }
}