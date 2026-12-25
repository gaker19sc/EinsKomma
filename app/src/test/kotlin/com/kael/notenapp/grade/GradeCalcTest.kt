package com.kael.notenapp.grade

import com.kael.notenapp.model.AppConfig
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.GradeEntry
import com.kael.notenapp.model.GradeType
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Scale
import com.kael.notenapp.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradeCalcTest {

    @Test
    fun halfFinal_twoWritten_weightedSplit() {
        val subject = Subject(id = "math", name = "Mathematik")
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L, weightPercent = 0.6),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.WRITTEN, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L, weightPercent = 0.4),
        )
        assertEquals(12.4, GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!, 1e-9)
    }

    @Test
    fun halfFinal_bothTypes_usesPercentages() {
        val subject = Subject(id = "math", name = "Mathe", writtenPercentH1 = 0.4)
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val result = GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!
        assertEquals(0.4 * 14.0 + 0.6 * 10.0, result, 1e-6)
    }

    @Test
    fun halfFinal_onlyWritten() {
        val subject = Subject(id = "math", name = "Mathe")
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val result = GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!
        assertEquals(14.0, result, 1e-6)
    }

    @Test
    fun halfFinal_onlyOral() {
        val subject = Subject(id = "math", name = "Mathe")
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val result = GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!
        assertEquals(10.0, result, 1e-6)
    }

    @Test
    fun halfFinal_overrideWins() {
        val subject = Subject(id = "math", name = "Mathe", overrideH1 = 15.0)
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val result = GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!
        assertEquals(15.0, result, 1e-6)
    }

    @Test
    fun halfFinal_noOverrideUsesEntries() {
        val subject = Subject(id = "math", name = "Mathe")
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val result = GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!
        assertEquals(0.4 * 14.0 + 0.6 * 10.0, result, 1e-6)
    }

    @Test
    fun halfFinal_perHalfYearOverrides() {
        val subject = Subject(id = "math", name = "Mathe", overrideH1 = 13.0, overrideH2 = 15.0)
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H2, timestamp = 0L),
        )

        assertEquals(13.0, GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!, 1e-6)
        assertEquals(15.0, GradeCalc.halfFinal(subject, entries, HalfYear.H2)!!, 1e-6)
    }

    @Test
    fun yearFinal_averagesBothHalves() {
        val subject = Subject(id = "math", name = "Mathe")
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H2, timestamp = 0L),
        )

        val result = GradeCalc.yearFinal(subject, entries)!!
        assertEquals(12.0, result, 1e-6)
    }

    @Test
    fun yearFinal_onlyOneHalfCounts() {
        val subject = Subject(id = "math", name = "Mathe")
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val result = GradeCalc.yearFinal(subject, entries)!!
        assertEquals(14.0, result, 1e-6)
    }

    @Test
    fun yearFinal_nullWhenNoData() {
        val subject = Subject(id = "math", name = "Mathe")
        assertNull(GradeCalc.yearFinal(subject, emptyList()))
    }

    @Test
    fun overallAverage_weightedBySubjectWeight() {
        val subjectA = Subject(id = "a", name = "Mathe", weight = 2.0)
        val subjectB = Subject(id = "b", name = "Englisch")

        val entries = listOf(
            GradeEntry(id = "1", subjectId = "a", type = GradeType.WRITTEN, value = 13.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "b", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val config = AppConfig()
        val result = GradeCalc.overallAverage(listOf(subjectA, subjectB), entries, config, HalfYear.H1)!!
        // A: weight=2, final=13 -> 26; B: weight=1, final=10 -> 10; sum=36, weights=3 -> avg=12.0
        assertEquals(12.0, result, 1e-6)
    }

    @Test
    fun overallAverage_excludesSubjectsNoValue() {
        val subjectWithEntry = Subject(id = "a", name = "Mathe")
        val subjectWithoutEntry = Subject(id = "b", name = "Englisch")
        val subjectWithOverride = Subject(id = "c", name = "Kunst", overrideH1 = 15.0)

        val entries = listOf(
            GradeEntry(id = "1", subjectId = "a", type = GradeType.WRITTEN, value = 13.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val config = AppConfig()
        val result = GradeCalc.overallAverage(listOf(subjectWithEntry, subjectWithoutEntry, subjectWithOverride), entries, config, HalfYear.H1)!!
        // A: weight=1, final=13 -> 13; C override: weight=1, final=15 -> 15; sum=28, weights=2 -> avg=14.0
        assertEquals(14.0, result, 1e-6)
    }

    @Test
    fun overallAverage_nullWhenNoQualifyingSubjects() {
        val subjectWithEntry = Subject(id = "a", name = "Mathe")
        val subjectWithoutEntry = Subject(id = "b", name = "Englisch")

        val entries = emptyList<GradeEntry>()
        val config = AppConfig()
        assertNull(GradeCalc.overallAverage(listOf(subjectWithEntry, subjectWithoutEntry), entries, config, HalfYear.H1))
    }

    @Test
    fun overallAverage_endeMode_yearAverages() {
        val subjectA = Subject(id = "a", name = "Mathe", weight = 2.0)
        val subjectB = Subject(id = "b", name = "Englisch")

        val entries = listOf(
            GradeEntry(id = "1", subjectId = "a", type = GradeType.WRITTEN, value = 13.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "b", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        val config = AppConfig()
        val result = GradeCalc.overallAverage(listOf(subjectA, subjectB), entries, config, null)!!
        // yearFinal: A=13, B=10; weighted avg with weights 2 and 1 -> (26+10)/3 = 12.0
        assertEquals(12.0, result, 1e-6)
    }

    @Test
    fun pointsToNoteExact_officialTable() {
        assertEquals(0.67, GradeCalc.pointsToNoteExact(15.0), 0.005)
        assertEquals(1.67, GradeCalc.pointsToNoteExact(12.0), 0.005)
        assertEquals(3.0, GradeCalc.pointsToNoteExact(8.0), 0.005)
        assertEquals(5.33, GradeCalc.pointsToNoteExact(1.0), 0.005)
    }

    @Test
    fun halfFinal_perHalfYearWeightings() {
        val subject = Subject(id = "math", name = "Mathe", writtenPercentH1 = 0.6, writtenPercentH2 = 0.5)
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "3", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H2, timestamp = 0L),
            GradeEntry(id = "4", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H2, timestamp = 0L),
        )

        assertEquals(0.6 * 14.0 + 0.4 * 10.0, GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!, 1e-6)
        assertEquals(0.5 * 14.0 + 0.5 * 10.0, GradeCalc.halfFinal(subject, entries, HalfYear.H2)!!, 1e-6)
    }

    @Test
    fun yearFinal_usesBothWeightings() {
        val subject = Subject(id = "math", name = "Mathe", writtenPercentH1 = 0.6, writtenPercentH2 = 0.5)
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "3", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H2, timestamp = 0L),
            GradeEntry(id = "4", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H2, timestamp = 0L),
        )

        val result = GradeCalc.yearFinal(subject, entries)!!
        assertEquals((0.6 * 14.0 + 0.4 * 10.0 + 0.5 * 14.0 + 0.5 * 10.0) / 2.0, result, 1e-6)
    }

    @Test
    fun computedFinal_ignoresOverrides() {
        val subject = Subject(id = "math", name = "Mathe", overrideH1 = 15.0)
        val entries = listOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H1, timestamp = 0L),
        )

        assertEquals(15.0, GradeCalc.halfFinal(subject, entries, HalfYear.H1)!!, 1e-6)
        assertEquals(0.4 * 14.0 + 0.6 * 10.0, GradeCalc.computedFinal(subject, entries)!!, 1e-6)
    }

    @Test
    fun format_points15_oneDecimal() {
        assertEquals("13,4", GradeCalc.format(13.4, Scale.POINTS_15))
    }

    @Test
    fun format_notes6_wholeOrOneDecimal() {
        assertEquals("2", GradeCalc.format(2.0, Scale.NOTES_6))
        assertEquals("1,5", GradeCalc.format(1.5, Scale.NOTES_6))
    }

    @Test
    fun formatOverall_pointsWithNoteInParentheses() {
        assertEquals("13,2 (1,27)", GradeCalc.formatOverall(13.2))
    }

    @Test
    fun overallForMode_endeMode_overrideWins() {
        val subject = Subject(id = "math", name = "Mathe", finaleOverride = 13.0)
        val entries = mutableListOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H2, timestamp = 0L),
        )
        val data = AppData(subjects = mutableListOf(subject), entries = entries)

        assertEquals(13.0, GradeCalc.overallForMode(data, true)!!, 1e-6)
    }

    @Test
    fun overallForMode_endeMode_nullOverrideFallsBackToYearAverage() {
        val subject = Subject(id = "math", name = "Mathe")
        val entries = mutableListOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
            GradeEntry(id = "2", subjectId = "math", type = GradeType.ORAL, value = 10.0, halfYear = HalfYear.H2, timestamp = 0L),
        )
        val data = AppData(subjects = mutableListOf(subject), entries = entries)

        assertEquals(12.0, GradeCalc.overallForMode(data, true)!!, 1e-6)
    }

    @Test
    fun overallForMode_halfMode_ignoresFinaleOverride() {
        val subject = Subject(id = "math", name = "Mathe", finaleOverride = 13.0)
        val entries = mutableListOf(
            GradeEntry(id = "1", subjectId = "math", type = GradeType.WRITTEN, value = 14.0, halfYear = HalfYear.H1, timestamp = 0L),
        )
        val data = AppData(subjects = mutableListOf(subject), entries = entries)

        assertEquals(14.0, GradeCalc.overallForMode(data, false)!!, 1e-6)
    }
}