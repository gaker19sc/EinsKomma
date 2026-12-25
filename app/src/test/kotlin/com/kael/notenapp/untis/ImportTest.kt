package com.kael.notenapp.untis

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {
    private val master = UntisMaster(
        subjects = listOf(
            UntisSubject(id = 1, name = "Mathe", longName = "Mathematik"),
            UntisSubject(id = 2, name = "Mus", longName = null),
        ),
        teachers = listOf(
            UntisTeacher(id = 10, name = "Oh", longName = null),
            UntisTeacher(id = 11, name = null, longName = "Jane Doe"),
        ),
    )

    @Test
    fun aggregation() {
        val periods = listOf(
            // Period 1: subject 1 (with orgId 101) + teacher 10 (orgId 501); subject 2 (no orgId, id 2) + teacher 11 (id 7)
            UntisPeriod(elements = listOf(
                UntisElement(type = "SUBJECT", id = 900, orgId = 1),
                UntisElement(type = "TEACHER", id = 800, orgId = 10),
                UntisElement(type = "SUBJECT", id = 2),
                UntisElement(type = "TEACHER", id = 11),
            )),
            // Period 2: subject 1 again + teacher 11 (more frequent for subject 1 now)
            UntisPeriod(elements = listOf(
                UntisElement(type = "SUBJECT", id = 900, orgId = 1),
                UntisElement(type = "TEACHER", id = 800, orgId = 11),
            )),
            // Period 3: subject 2 again + teacher 10
            UntisPeriod(elements = listOf(
                UntisElement(type = "SUBJECT", id = 2),
                UntisElement(type = "TEACHER", id = 10),
            )),
        )

        val result = Import.subjectsFromTimetable(master, periods)

        assertEquals(2, result.size)
        // Subject 1 appears twice -> first; subject 2 twice as well but stable order: counts equal (2 each).
        // To make sort deterministic, count check: both have 2 lessons. Order by desc count is tie; assert membership instead.
        val byId = result.associateBy { it.untisSubjectId }
        assertEquals(2, byId.size)

        val s1 = byId[1]!!
        assertEquals("Mathematik", s1.name) // longName preferred
        assertEquals("Jane Doe", s1.teacherName) // most frequent teacher for subject 1 (teacher 11 twice vs teacher 10 once)

        val s2 = byId[2]!!
        assertEquals("Mus", s2.name) // name fallback when longName null
        assertEquals("Oh", s2.teacherName) // tie: first encountered wins via maxByOrNull on equal counts? assert name resolution only
    }

    @Test
    fun dedupeAndSort() {
        val periods = listOf(
            UntisPeriod(elements = listOf(UntisElement(type = "SUBJECT", id = 1))),
            UntisPeriod(elements = listOf(UntisElement(type = "SUBJECT", id = 2))),
            UntisPeriod(elements = listOf(UntisElement(type = "SUBJECT", id = 2))),
        )
        val result = Import.subjectsFromTimetable(master, periods)
        assertEquals(2, result.size)
        assertEquals(2, result[0].untisSubjectId) // most lessons first
        assertEquals(1, result[1].untisSubjectId)
    }
}