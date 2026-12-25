package com.kael.notenapp.model

enum class Scale { POINTS_15, NOTES_6 }          // 1..15 points (Oberstufe) vs 1..6 (Mittel/Unterstufe)
enum class GradeType { WRITTEN, ORAL }
enum class HalfYear { H1, H2 }
enum class ExamSlot { NONE, P1, P2, P3, P4, P5 } // P1..P3 are Leistungskurse, P4..P5 Grundkurse

data class GradeEntry(
    val id: String,
    val subjectId: String,
    val type: GradeType,
    val value: Double,
    val halfYear: HalfYear,
    val timestamp: Long,
    /** Share within its category (written/oral, same half); siblings sum to 1. Default 0.5 = 50/50. */
    val weightPercent: Double = 0.5,
)

const val MAX_ENTRIES_PER_TYPE = 2

data class Subject(
    val id: String,
    val untisSubjectId: Int? = null,
    val name: String,
    val teacherName: String? = null,
    val scale: Scale = Scale.POINTS_15,
    val examSlot: ExamSlot = ExamSlot.NONE,
    val writtenPercentH1: Double = 0.4,
    val writtenPercentH2: Double = 0.4,
    val weight: Double = 1.0,
    val overrideH1: Double? = null,
    val overrideH2: Double? = null,
    val finaleOverride: Double? = null,
    /** Manually chosen icon; null = automatic by name/prefix. */
    val iconId: String? = null,
)

data class AppConfig(
    val defaultScale: Scale = Scale.POINTS_15,
    val slotMultipliers: Map<ExamSlot, Double> = mapOf(
        ExamSlot.NONE to 1.0, ExamSlot.P1 to 2.0, ExamSlot.P2 to 2.0,
        ExamSlot.P3 to 1.0, ExamSlot.P4 to 1.0, ExamSlot.P5 to 1.0,
    ),
    var untisSchool: String? = null,
    var untisUser: String? = null,
)

data class AppData(
    val subjects: MutableList<Subject> = mutableListOf(),
    val entries: MutableList<GradeEntry> = mutableListOf(),
    var config: AppConfig = AppConfig(),
    var entryHalf: HalfYear = HalfYear.H1,
)

fun Scale.label(): String = when (this) {
    Scale.POINTS_15 -> "Punkte (15-1)"
    Scale.NOTES_6 -> "Noten (1-6)"
}