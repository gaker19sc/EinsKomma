package com.kael.notenapp.storage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.Scale
import java.io.File

/**
 * Storage supports multiple school years (11-13). File format:
 * {"activeYear": 13, "years": {"11": AppData, "12": AppData, ...}}
 * Legacy files (plain AppData JSON) are treated as the data of [DEFAULT_YEAR].
 */
object GradeStore {

    private val gson: Gson = GsonBuilder().create()

    const val DEFAULT_YEAR = 13
    val YEARS = listOf(5, 6, 7, 8, 9, 10, 11, 12, 13)

    /** Years 5-10 use the 1-6 note system, years 11-13 the 0-15 points system. */
    fun scaleFor(year: Int): Scale = if (year <= 10) Scale.NOTES_6 else Scale.POINTS_15

    private fun file(context: Context): File = File(context.filesDir, "noten.json")

    private fun root(context: Context): JsonElement? {
        val f = file(context)
        if (!f.exists()) return null
        return runCatching { gson.fromJson(f.readText(), JsonElement::class.java) }.getOrNull()
    }

    private fun isLegacy(root: JsonElement): Boolean = root.isJsonObject && !root.asJsonObject.has("years")

    fun isLegacyFile(context: Context): Boolean {
        val root = root(context) ?: return false
        return isLegacy(root)
    }

    fun assignLegacyYear(context: Context, year: Int) {
        val root = root(context) ?: return
        if (!isLegacy(root)) return
        val legacy = gson.fromJson(root, AppData::class.java)
        saveYear(context, year, legacy)
    }

    fun activeYear(context: Context): Int {
        val root = root(context) ?: return DEFAULT_YEAR
        if (isLegacy(root)) return DEFAULT_YEAR
        return root.asJsonObject.get("activeYear")?.asInt ?: DEFAULT_YEAR
    }

    fun load(context: Context): AppData = loadYear(context, activeYear(context))

    fun loadYear(context: Context, year: Int): AppData {
        val root = root(context) ?: return AppData()
        val element: JsonElement = if (isLegacy(root)) {
            root
        } else {
            root.asJsonObject.getAsJsonObject("years")?.get(year.toString()) ?: return AppData()
        }
        if (element.isJsonNull) return AppData()
        val data = runCatching { gson.fromJson(element, AppData::class.java) }.getOrNull() ?: AppData()
        migrateOverrides(data, element)
        migrateWrittenPercent(data, element)
        migrateEntryWeights(data, element)
        if (year <= 10) {
            val scale = scaleFor(year)
            data.subjects.replaceAll { it.copy(scale = scale) }
            data.config = data.config.copy(defaultScale = scale)
        }
        return data
    }

    fun save(context: Context, data: AppData) = saveYear(context, activeYear(context), data)

    /** Switches the active year in the file without touching the year data (widget reads this immediately). */
    fun setActiveYear(context: Context, year: Int) = synchronized(this) {
        val root = root(context) ?: return
        if (isLegacy(root)) return
        val years = root.asJsonObject.getAsJsonObject("years")
        val store = mutableMapOf<String, Any>("activeYear" to year, "years" to years)
        file(context).writeText(gson.toJson(store))
    }

    fun saveYear(context: Context, year: Int, data: AppData) = synchronized(this) {
        val f = file(context)
        val years = mutableMapOf<String, AppData>()
        val oldRoot = root(context)
        if (oldRoot != null && !isLegacy(oldRoot)) {
            oldRoot.asJsonObject.getAsJsonObject("years")?.entrySet()?.forEach { (key, value) ->
                if (key != year.toString() && !value.isJsonNull) {
                    runCatching { gson.fromJson(value, AppData::class.java) }.getOrNull()?.let { years[key] = it }
                }
            }
        }
        years[year.toString()] = data
        val store = mutableMapOf<String, Any>("activeYear" to year, "years" to years)
        f.writeText(gson.toJson(store))
    }

    /** Mutates and saves the data of the active year. */
    fun update(context: Context, mutate: (AppData) -> Unit) {
        val year = activeYear(context)
        val data = loadYear(context, year)
        mutate(data)
        saveYear(context, year, data)
    }

    /** Entries without weightPercent (pre-Stage-17) default to 0.5 = 50/50.
     *  Also fixes groups where every entry is 0.0 (legacy saves wrote explicit 0.0). */
    private fun migrateEntryWeights(data: AppData, element: JsonElement) {
        if (!element.isJsonObject) return
        val entries = element.asJsonObject.getAsJsonArray("entries") ?: return
        for (e in entries) {
            val obj = e.asJsonObject
            if (obj.has("weightPercent")) continue
            val id = obj.get("id").asString
            data.entries.replaceAll { if (it.id == id) it.copy(weightPercent = 0.5) else it }
        }
        val byGroup = data.entries.groupBy { "${it.subjectId}|${it.type}|${it.halfYear}" }
        for ((_, group) in byGroup) {
            val sum = group.sumOf { it.weightPercent }
            if (kotlin.math.abs(sum - 1.0) > 1e-6) {
                val ids = group.map { it.id }.toSet()
                data.entries.replaceAll { if (it.id in ids) it.copy(weightPercent = 0.5) else it }
            }
        }
    }

    /** Old writtenPercent field -> writtenPercentH1/H2; removed from JSON by re-save. */
    private fun migrateWrittenPercent(data: AppData, element: JsonElement) {
        if (!element.isJsonObject) return
        val subjects = element.asJsonObject.getAsJsonArray("subjects") ?: return
        for (s in subjects) {
            val obj = s.asJsonObject
            if (!obj.has("writtenPercent")) continue
            val percent = obj.get("writtenPercent").asDouble
            data.subjects.replaceAll { if (it.id == obj.get("id").asString) it.copy(writtenPercentH1 = percent, writtenPercentH2 = percent) else it }
        }
    }

    /** Old overrideActive/overrideValue fields -> overrideH1/overrideH2; removed from JSON by re-save. */
    private fun migrateOverrides(data: AppData, element: JsonElement) {
        if (!element.isJsonObject) return
        val subjects = element.asJsonObject.getAsJsonArray("subjects") ?: return
        for (s in subjects) {
            val obj = s.asJsonObject
            if (!obj.has("overrideActive")) continue
            val active = obj.get("overrideActive").asBoolean
            val value = obj.get("overrideValue")?.takeIf { !it.isJsonNull }?.asDouble
            if (active && value != null) {
                data.subjects.replaceAll { if (it.id == obj.get("id").asString) it.copy(overrideH1 = value, overrideH2 = value) else it }
            }
        }
    }
}