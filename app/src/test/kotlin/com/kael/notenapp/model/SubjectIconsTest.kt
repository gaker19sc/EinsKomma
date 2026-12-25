package com.kael.notenapp.model

import com.kael.notenapp.grade.GradeCalc
import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectIconsTest {
    @Test
    fun autoIconsByPrefix() {
        assertEquals("calc", autoIconId("ma"))
        assertEquals("calc", autoIconId("Mathematik"))
        assertEquals("pen", autoIconId("Deutsch"))
        assertEquals("letter", autoIconId("Englisch"))
        assertEquals("letter", autoIconId("Französisch"))
        assertEquals("atom", autoIconId("Physik"))
        assertEquals("flask", autoIconId("Chemie"))
        assertEquals("dna", autoIconId("Biologie"))
        assertEquals("earth", autoIconId("Geografie"))
        assertEquals("history", autoIconId("Geschichte"))
        assertEquals("palette", autoIconId("Kunst"))
        assertEquals("music", autoIconId("Musik"))
        assertEquals("ball", autoIconId("Sport"))
        assertEquals("code", autoIconId("Informatik"))
        assertEquals("chart", autoIconId("Wirtschaft"))
        assertEquals("hammer", autoIconId("Technik"))
        assertEquals("letter", autoIconId("Religion"))
        assertEquals("backpack", autoIconId("XYZ"))
    }
}