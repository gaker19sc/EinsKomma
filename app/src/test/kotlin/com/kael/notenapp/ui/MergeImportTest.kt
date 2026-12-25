package com.kael.notenapp.ui

import com.kael.notenapp.model.AppConfig
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.GradeEntry
import com.kael.notenapp.model.GradeType
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Scale
import com.kael.notenapp.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Test

class MergeImportTest {
    private fun entry(id: String, subjectId: String, value: Double) =
        GradeEntry(id, subjectId, GradeType.WRITTEN, value, HalfYear.H1, 0L)

    @Test
    fun matchedByUntisIdKeepsExistingIdAndReplacesEntries() {
        val existing = AppData(
            subjects = mutableListOf(Subject(id = "old-id", untisSubjectId = 42, name = "Mathematik")),
            entries = mutableListOf(entry("e1", "old-id", 3.0)),
        )
        val imported = AppData(
            subjects = mutableListOf(Subject(id = "new-id", untisSubjectId = 42, name = "Mathe")),
            entries = mutableListOf(entry("e2", "new-id", 5.0)),
        )
        val result = mergeImported(existing, imported)
        assertEquals(1, result.subjects)
        assertEquals(1, result.entries)
        assertEquals(1, existing.subjects.size)
        assertEquals("old-id", existing.subjects[0].id)
        assertEquals(listOf("e2"), existing.entries.map { it.id })
        assertEquals("old-id", existing.entries[0].subjectId)
    }

    @Test
    fun nameMatchIsCaseInsensitiveAndUnmatchedSubjectIsAdded() {
        val existing = AppData(subjects = mutableListOf(Subject(id = "a", name = "Deutsch")))
        val imported = AppData(
            subjects = mutableListOf(
                Subject(id = "b", name = "deutsch"),
                Subject(id = "c", name = "Englisch"),
            ),
            entries = mutableListOf(entry("e1", "b", 4.0), entry("e2", "c", 2.0)),
        )
        val result = mergeImported(existing, imported)
        assertEquals(2, result.subjects)
        assertEquals(2, existing.subjects.size)
        assertEquals("a", existing.subjects[0].id) // matched by name, id kept
        assertEquals(2, existing.entries.size)
    }

    @Test
    fun configIsReplaced() {
        val existing = AppData(config = AppConfig(defaultScale = Scale.NOTES_6))
        val imported = AppData(config = AppConfig(defaultScale = Scale.POINTS_15))
        mergeImported(existing, imported)
        assertEquals(Scale.POINTS_15, existing.config.defaultScale)
    }
}