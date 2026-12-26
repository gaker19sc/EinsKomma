package com.kael.notenapp.model

import com.kael.notenapp.R

/** All manually selectable icons (Solar Linear set, bundled as VectorDrawables). */
val SUBJECT_ICON_IDS = listOf(
    "calc", "book", "pen", "letter", "earth", "atom", "flask", "dna", "history", "map",
    "palette", "music", "ball", "code", "chart", "hammer", "backpack", "star", "clock", "wallet", "dumbbell",
)

fun subjectIconRes(iconId: String?): Int = when (iconId) {
    "calc" -> R.drawable.ic_subj_calc
    "book" -> R.drawable.ic_subj_book
    "pen" -> R.drawable.ic_subj_pen
    "earth" -> R.drawable.ic_subj_earth
    "atom" -> R.drawable.ic_subj_atom
    "flask" -> R.drawable.ic_subj_flask
    "dna" -> R.drawable.ic_subj_dna
    "history" -> R.drawable.ic_subj_history
    "map" -> R.drawable.ic_subj_map
    "palette" -> R.drawable.ic_subj_palette
    "music" -> R.drawable.ic_subj_music
    "ball" -> R.drawable.ic_subj_ball
    "code" -> R.drawable.ic_subj_code
    "chart" -> R.drawable.ic_subj_chart
    "hammer" -> R.drawable.ic_subj_hammer
    "star" -> R.drawable.ic_subj_star
    "letter" -> R.drawable.ic_subj_letter
    "clock" -> R.drawable.ic_subj_clock
    "wallet" -> R.drawable.ic_subj_wallet
    "dumbbell" -> R.drawable.ic_subj_dumbbell
    else -> R.drawable.ic_subj_backpack
}

/**
 * Automatic icon from subject name/prefix (Untis uses short codes, e.g. "ma" for Mathematik).
 * Order matters: specific prefixes before generic ones.
 */
fun autoIconId(name: String): String {
    val n = name.lowercase().filter { it.isLetter() }
    if (n.startsWith("ma") || n.contains("mathe") || n.contains("math")) return "calc"
    if (n.startsWith("de") || n.contains("deutsch")) return "pen"
    if (n.startsWith("en") || n.contains("engl")) return "letter"
    if (n.startsWith("fr") || n.contains("franz")) return "letter"
    if (n.startsWith("la") || n.contains("latein")) return "letter"
    if (n.startsWith("spd") || n.contains("span")) return "letter"
    if (n.startsWith("ph") || n.contains("phys")) return "atom"
    if (n.startsWith("ch") || n.contains("chem")) return "flask"
    if (n.startsWith("bi") || n.contains("bio")) return "dna"
    if (n.startsWith("geo") || n.contains("erde") || n.contains("erdkunde") || n.contains("geografie")) return "earth"
    if (n.startsWith("ek")) return "earth"
    if (n.startsWith("ge") || n.contains("gesch")) return "history"
    if (n.startsWith("ku") || n.contains("kunst")) return "palette"
    if (n.startsWith("mu") || n.contains("musik")) return "music"
    if (n.startsWith("spd") || n.startsWith("sp") || n.contains("sport")) return "ball"
    if (n.startsWith("in") || n.contains("info")) return "code"
    if (n.startsWith("wi") || n.contains("wirt")) return "chart"
    if (n.startsWith("te") || n.contains("tech")) return "hammer"
    if (n.startsWith("re") || n.startsWith("ev") || n.contains("ethik") || n.contains("rel")) return "letter"
    if (n.contains("wk") || n.contains("work")) return "hammer"
    return "backpack"
}

/** Icon actually used for a subject: manual choice wins, else auto by name. */
fun effectiveIconId(subject: Subject): String = subject.iconId ?: autoIconId(subject.name)