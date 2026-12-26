package com.kael.notenapp.grade

import com.kael.notenapp.model.AppConfig
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.GradeEntry
import com.kael.notenapp.model.GradeType
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Scale
import com.kael.notenapp.model.Subject
import java.util.Locale

object GradeCalc {

    /** Weighted mean of written/oral for the given half-year; override for that half wins. Null if nothing qualifies. */
    fun halfFinal(subject: Subject, entries: List<GradeEntry>, halfYear: HalfYear): Double? {
        val override = if (halfYear == HalfYear.H1) subject.overrideH1 else subject.overrideH2
        if (override != null) return override
        val writtenPercent = if (halfYear == HalfYear.H1) subject.writtenPercentH1 else subject.writtenPercentH2
        val filtered = entries.filter { it.halfYear == halfYear }
        return combineAvg(mean(filtered.filter { it.type == GradeType.WRITTEN }), mean(filtered.filter { it.type == GradeType.ORAL }), writtenPercent)
    }

    /** Mean of the two half-year finals; per-subject finale override wins. Null if neither has one. */
    fun yearFinal(subject: Subject, entries: List<GradeEntry>): Double? =
        subject.finaleOverride ?: weightedAverage(listOf(halfFinal(subject, entries, HalfYear.H1), halfFinal(subject, entries, HalfYear.H2)).filterNotNull().map { it to 1.0 })

    /** Weighted mean ignoring overrides, using the half's weighting: what the entries compute to. Null if nothing qualifies. */
    fun computedHalf(subject: Subject, entries: List<GradeEntry>, halfYear: HalfYear): Double? {
        val writtenPercent = if (halfYear == HalfYear.H1) subject.writtenPercentH1 else subject.writtenPercentH2
        val filtered = entries.filter { it.halfYear == halfYear }
        return combineAvg(mean(filtered.filter { it.type == GradeType.WRITTEN }), mean(filtered.filter { it.type == GradeType.ORAL }), writtenPercent)
    }

    /** Year value ignoring overrides: mean of the computed halves. Null if neither half qualifies. */
    fun computedYear(subject: Subject, entries: List<GradeEntry>): Double? =
        weightedAverage(listOf(computedHalf(subject, entries, HalfYear.H1), computedHalf(subject, entries, HalfYear.H2)).filterNotNull().map { it to 1.0 })

    /** Legacy: computed half ignoring overrides using H1 weighting (kept for tests). */
    fun computedFinal(subject: Subject, entries: List<GradeEntry>): Double? =
        combineAvg(mean(entries.filter { it.type == GradeType.WRITTEN }), mean(entries.filter { it.type == GradeType.ORAL }), subject.writtenPercentH1)

    /** Weighted average of (value, weight) pairs; null if nothing qualifies. */
    fun weightedAverage(pairs: List<Pair<Double, Double?>>): Double? {
        var sumWeighted = 0.0
        var sumWeights = 0.0
        for ((value, weight) in pairs) {
            val w = weight ?: continue
            sumWeighted += value * w
            sumWeights += w
        }
        return if (sumWeights == 0.0) null else sumWeighted / sumWeights
    }

    /** Overall average across qualifying subjects (has a half-year final), weighted per subject. Null if none qualify. */
    fun overallAverage(subjects: List<Subject>, entries: List<GradeEntry>, config: AppConfig, halfYear: HalfYear?): Double? {
        val pairs = subjects.mapNotNull { s ->
            val final = if (halfYear == null) yearFinal(s, entries.filter { it.subjectId == s.id }) else halfFinal(s, entries.filter { it.subjectId == s.id }, halfYear)
            final?.let { s.weight to it }
        }
        return weightedAverage(pairs.map { it.second to it.first })
    }

    /** Overall shown for a mode: in Ende mode per-subject finale overrides feed yearFinal; half mode uses the selected half. */
    fun overallForMode(data: AppData, showEnde: Boolean): Double? =
        if (showEnde) overallAverage(data.subjects, data.entries, data.config, null)
        else overallAverage(data.subjects, data.entries, data.config, data.entryHalf)

    /** Official table: note = (17 - points) / 3, exact, no rounding. */
    fun pointsToNoteExact(points: Double): Double = (17.0 - points) / 3.0

    /** NOTES_6 steps (lower = better): n+ = n - 1/3, n = n, n- = n + 1/3, plus 6. Ascending order. */
    val NOTES6_STEPS: List<Pair<Double, String>> = buildList {
        for (n in 1..5) {
            add(n - 1.0 / 3.0 to "${n}+")
            add(n.toDouble() to "$n")
            add(n + 1.0 / 3.0 to "${n}-")
        }
        add(6.0 to "6")
    }

    /** Picker steps for POINTS_15: 15 down to 0. Ascending list order = descending points; the lone 0 sits centered. */
    val POINTS15_STEPS: List<Pair<Double, String>> = (15 downTo 0).map { it.toDouble() to it.toString() }

    /** Nearest NOTES_6 step label for a value, e.g. 3.33 -> "3-", 0.67 -> "1+". */
    fun noteLabel(value: Double): String {
        var best = NOTES6_STEPS[0]
        var bestDist = Double.MAX_VALUE
        for (step in NOTES6_STEPS) {
            val dist = Math.abs(step.first - value)
            if (dist < bestDist) { bestDist = dist; best = step }
        }
        return best.second
    }

    /** Note decimal: one decimal when the value is a multiple of 0.1 ("1,0"), else two ("0,67", "3,33"). */
    fun formatNoteDecimal(value: Double): String {
        val rounded2 = Math.round(value * 100.0) / 100.0
        val rounded1 = Math.round(value * 10.0) / 10.0
        return if (Math.abs(rounded2 - rounded1) < 1e-9) String.format(Locale.GERMANY, "%.1f", rounded1)
        else String.format(Locale.GERMANY, "%.2f", rounded2)
    }

    /** Subject-facing main value: NOTES_6 -> step label, POINTS_15 -> points format. */
    fun formatNote(value: Double, scale: Scale): String =
        if (scale == Scale.NOTES_6) noteLabel(value) else format(value, Scale.POINTS_15)

    /** Subject final line: NOTES_6 -> "3- (3,33)", POINTS_15 -> "14,0 (1,0)" (unchanged). */
    fun formatSubjectFinal(value: Double, scale: Scale): String =
        if (scale == Scale.NOTES_6) "${noteLabel(value)} (${formatNoteDecimal(value)})" else formatOverall(value)

    /** Overall/schnitt line: NOTES_6 -> decimal only, POINTS_15 -> unchanged. */
    fun formatOverallForScale(value: Double, scale: Scale): String =
        if (scale == Scale.NOTES_6) formatNoteDecimal(value) else formatOverall(value)

    /** German-style formatting: POINTS_15 -> one decimal, NOTES_6 -> whole or one decimal. */
    fun format(value: Double, scale: Scale): String {
        return when (scale) {
            Scale.POINTS_15 -> String.format(Locale.GERMANY, "%.1f", value)
            Scale.NOTES_6 -> {
                val rounded = Math.round(value * 10.0) / 10.0
                if (rounded % 1.0 == 0.0) rounded.toInt().toString()
                else String.format(Locale.GERMANY, "%.1f", rounded)
            }
        }
    }

    /** Points with exact note in parentheses: "13,2 (1,57)". Only for overall/schnitt displays. */
    fun formatOverall(points: Double): String {
        return "${format(points, Scale.POINTS_15)} (${String.format(Locale.GERMANY, "%.2f", pointsToNoteExact(points))})"
    }

    /** Weighted mean within a category using weightPercent (normalized); equal fallback if all weights are 0. */
    private fun mean(entries: List<GradeEntry>): Double? {
        if (entries.isEmpty()) return null
        val totalWeight = entries.sumOf { it.weightPercent.coerceAtLeast(0.0) }
        return if (totalWeight > 0.0) entries.sumOf { it.value * it.weightPercent } / totalWeight
        else entries.sumOf { it.value } / entries.size
    }

    private fun combineAvg(writtenAvg: Double?, oralAvg: Double?, writtenPercent: Double): Double? {
        if (writtenAvg == null && oralAvg == null) return null
        if (writtenAvg == null) return oralAvg!!
        if (oralAvg == null) return writtenAvg
        return writtenPercent * writtenAvg + (1.0 - writtenPercent) * oralAvg
    }
}
