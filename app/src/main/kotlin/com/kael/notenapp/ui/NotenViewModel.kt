package com.kael.notenapp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.GsonBuilder
import com.kael.notenapp.grade.GradeCalc
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.ExamSlot
import com.kael.notenapp.model.GradeEntry
import com.kael.notenapp.model.GradeType
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.MAX_ENTRIES_PER_TYPE
import com.kael.notenapp.model.Scale
import com.kael.notenapp.model.Subject
import com.kael.notenapp.storage.GradeStore
import com.kael.notenapp.widget.WidgetUpdater
import com.kael.notenapp.untis.Import
import com.kael.notenapp.untis.SessionStore
import com.kael.notenapp.untis.UntisApi
import com.kael.notenapp.untis.UntisApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

data class SettingsUiState(
    val session: com.kael.notenapp.untis.UntisSession? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

data class MergeResult(val subjects: Int, val entries: Int)

/** Match by untisSubjectId, else by name (case-insensitive): matched subject keeps its id, entries replaced; unmatched added; config replaced. */
internal fun mergeImported(d: AppData, imported: AppData): MergeResult {
    val bySubject = imported.entries.groupBy { it.subjectId }
    for (s in imported.subjects) {
        val match = d.subjects.firstOrNull { e ->
            (s.untisSubjectId != null && e.untisSubjectId == s.untisSubjectId) || e.name.equals(s.name, ignoreCase = true)
        }
        val entries = bySubject[s.id].orEmpty()
        if (match != null) {
            d.entries.removeAll { it.subjectId == match.id }
            d.entries.addAll(entries.map { it.copy(subjectId = match.id) })
        } else {
            d.subjects.add(s)
            d.entries.addAll(entries)
        }
    }
    d.config = imported.config
    return MergeResult(imported.subjects.size, imported.entries.size)
}

class NotenViewModel(private val context: Context) : ViewModel() {
    private var activeYear: Int = GradeStore.activeYear(context)
    private var currentData: AppData = GradeStore.loadYear(context, activeYear)
    private val _data = MutableStateFlow(currentData)
    val data: StateFlow<AppData> = _data.asStateFlow()
    private val _year = MutableStateFlow(activeYear)
    val year: StateFlow<Int> = _year.asStateFlow()
    private val gson = GsonBuilder().create()
    private val _state = MutableStateFlow(SettingsUiState(session = SessionStore.load(context)))
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun load(): AppData = currentData

    /** Reloads from disk and emits a fresh copy: subjects, grades and login status update without an app restart. */
    fun refreshFromStore() {
        viewModelScope.launch {
            val (loaded, session) = withContext(Dispatchers.IO) {
                GradeStore.loadYear(context, activeYear) to SessionStore.load(context)
            }
            currentData = loaded
            _data.value = AppData(loaded.subjects.toMutableList(), loaded.entries.toMutableList(), loaded.config.copy(), loaded.entryHalf)
            _year.value = activeYear
            _state.value = _state.value.copy(session = session)
        }
    }

    /** Re-reads the active year from the file (after an external change, e.g. legacy year assignment). */
    fun reloadFromStore() {
        activeYear = GradeStore.activeYear(context)
        refreshFromStore()
    }

    /** Switches the active school year: current data is saved for the old year, the new year's data is loaded. */
    fun selectYear(year: Int) {
        if (year == activeYear || year !in GradeStore.YEARS) return
        GradeStore.saveYear(context, activeYear, currentData)
        activeYear = year
        GradeStore.setActiveYear(context, year)
        currentData = GradeStore.loadYear(context, year)
        _year.value = year
        _data.value = AppData(currentData.subjects.toMutableList(), currentData.entries.toMutableList(), currentData.config.copy(), currentData.entryHalf)
        WidgetUpdater.updateAll(context)
    }

    private fun mutate(block: (AppData) -> Unit) {
        // Copy first: currentData must never share its lists with the emitted value (LazyColumn reads stale indices).
        val copy = AppData(currentData.subjects.toMutableList(), currentData.entries.toMutableList(), currentData.config.copy(), currentData.entryHalf)
        block(copy)
        currentData = copy
        _data.value = copy
        schedulePersist()
    }

    private var saveJob: Job? = null
    private var widgetJob: Job? = null

    /** Persists and refreshes the widget off the main thread, coalescing rapid changes (e.g. slider drags). */
    private fun schedulePersist() {
        saveJob?.cancel()
        val snapshot = currentData
        saveJob = viewModelScope.launch {
            delay(400)
            withContext(Dispatchers.IO) { GradeStore.saveYear(context, activeYear, snapshot) }
        }
        widgetJob?.cancel()
        widgetJob = viewModelScope.launch {
            delay(800)
            WidgetUpdater.updateAll(context)
        }
    }

    /** Writes pending changes synchronously so nothing is lost when the app leaves the foreground. */
    fun flushSaves() {
        saveJob?.cancel()
        widgetJob?.cancel()
        GradeStore.saveYear(context, activeYear, currentData)
    }

    fun addSubject(name: String, teacher: String?) {
        mutate { it.subjects.add(Subject(UUID.randomUUID().toString(), name = name, teacherName = teacher?.takeIf { t -> t.isNotBlank() }, scale = Scale.POINTS_15)) }
    }

    fun updateSubject(subjectId: String, name: String, teacher: String?) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(name = name.trim().ifBlank { it.name }, teacherName = teacher?.trim()?.takeIf { t -> t.isNotBlank() }) else it } }
    }

    fun setSubjectIcon(subjectId: String, iconId: String?) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(iconId = iconId) else it } }
    }

    fun updateEntryValue(entryId: String, value: Double) {
        mutate { d -> d.entries.replaceAll { if (it.id == entryId) it.copy(value = value) else it } }
    }

    /** Sets the weight of one entry; its sibling of same type+half gets the remainder (sums to 1). */
    fun setEntryWeight(entryId: String, percent: Double) {
        val p = percent.coerceIn(0.0, 1.0)
        mutate { d ->
            val target = d.entries.firstOrNull { it.id == entryId } ?: return@mutate
            val sibling = d.entries.firstOrNull { it.id != entryId && it.type == target.type && it.halfYear == target.halfYear && it.subjectId == target.subjectId }
            d.entries.replaceAll {
                when (it.id) {
                    entryId -> it.copy(weightPercent = p)
                    sibling?.id -> it.copy(weightPercent = 1.0 - p)
                    else -> it
                }
            }
        }
    }

    fun deleteSubject(subjectId: String) {
        mutate { d ->
            d.subjects.removeAll { it.id == subjectId }
            d.entries.removeAll { it.subjectId == subjectId }
        }
    }

    fun updateExamSlot(subjectId: String, slot: ExamSlot) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(examSlot = slot) else it } }
    }

    fun setOverride(subjectId: String, half: HalfYear, value: Double?) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(overrideH1 = if (half == HalfYear.H1) value else it.overrideH1, overrideH2 = if (half == HalfYear.H2) value else it.overrideH2) else it } }
    }

    /** Adds an entry; silently ignores when the category (type+half) already has MAX_ENTRIES_PER_TYPE entries. */
    fun addEntry(subjectId: String, type: GradeType, value: Double, halfYear: HalfYear) {
        mutate { d ->
            if (d.entries.count { it.subjectId == subjectId && it.type == type && it.halfYear == halfYear } >= MAX_ENTRIES_PER_TYPE) return@mutate
            d.entries.add(GradeEntry(UUID.randomUUID().toString(), subjectId, type, value, halfYear, System.currentTimeMillis()))
        }
    }

    /** Whether the category (type+half) for a subject is already full. */
    fun isCategoryFull(subjectId: String, type: GradeType, halfYear: HalfYear, data: AppData): Boolean =
        data.entries.count { it.subjectId == subjectId && it.type == type && it.halfYear == halfYear } >= MAX_ENTRIES_PER_TYPE

    fun deleteEntry(entryId: String) {
        mutate { d -> d.entries.removeAll { it.id == entryId } }
    }

    fun setSubjectWeight(subjectId: String, value: Double) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(weight = value) else it } }
    }

    fun setWrittenPercent(subjectId: String, half: HalfYear, percent: Double) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(writtenPercentH1 = if (half == HalfYear.H1) percent else it.writtenPercentH1, writtenPercentH2 = if (half == HalfYear.H2) percent else it.writtenPercentH2) else it } }
    }

    fun setSlotMultiplier(slot: ExamSlot, value: Double) {
        mutate { d -> d.config = d.config.copy(slotMultipliers = d.config.slotMultipliers + (slot to value)) }
    }

    /** Overall shown for a mode: in Ende mode per-subject finale overrides feed yearFinal. */
    fun overallForMode(data: AppData, showEnde: Boolean): Double? =
        if (showEnde) GradeCalc.overallAverage(data.subjects, data.entries, data.config, null)
        else GradeCalc.overallAverage(data.subjects, data.entries, data.config, data.entryHalf)

    fun setEntryHalf(half: HalfYear) {
        mutate { it.entryHalf = half }
    }

    fun setFinaleOverride(subjectId: String, value: Double?) {
        mutate { d -> d.subjects.replaceAll { if (it.id == subjectId) it.copy(finaleOverride = value) else it } }
    }

    /** Parses exported JSON and merges it into current data; throws on invalid input. */
    fun importFromJson(json: String): MergeResult {
        val imported = gson.fromJson(json, AppData::class.java) ?: throw IllegalArgumentException("Keine Daten")
        lateinit var result: MergeResult
        mutate { d -> result = mergeImported(d, imported) }
        return result
    }

    /** Reruns the stage 1c import flow using the stored session; merges by untisSubjectId. */
    fun reimportFromUntis() {
        val session = SessionStore.load(context) ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                withContext(Dispatchers.IO) { runImport(session) }
                _state.value = _state.value.copy(loading = false)
            } catch (e: UntisApiException) {
                _state.value = _state.value.copy(loading = false, error = "Fehler ${e.code}: ${e.message}")
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = "Verbindung fehlgeschlagen")
            }
        }
    }

    private fun runImport(session: com.kael.notenapp.untis.UntisSession) {
        val (userData, master) = UntisApi.userData(session.host, session.loginName, session.user, session.secret)
        val year = LocalDate.now().year
        val month = LocalDate.now().monthValue
        val (start, end) = if (month >= 7) "$year-08-01" to "${year + 1}-07-31" else "${year - 1}-08-01" to "$year-07-31"
        val elemId = userData.elemId ?: throw UntisApiException(-1, "Kein Element gefunden")
        val timetable = UntisApi.timetable(session.host, session.loginName, session.user, session.secret, elemId, "STUDENT", start, end)
        val subjects = Import.subjectsFromTimetable(master, timetable)

        GradeStore.update(context) { d ->
            val existingIds = d.subjects.mapNotNull { it.untisSubjectId }.toSet()
            for (s in subjects) {
                if (s.untisSubjectId != null && s.untisSubjectId !in existingIds) d.subjects.add(s)
            }
        }
        currentData = GradeStore.loadYear(context, activeYear)
        _data.value = AppData(currentData.subjects.toMutableList(), currentData.entries.toMutableList(), currentData.config.copy(), currentData.entryHalf)
        _state.value = _state.value.copy(session = SessionStore.load(context))
        WidgetUpdater.updateAll(context)
    }

    fun logoutUntis() {
        SessionStore.clear(context)
        mutate { d -> d.config = d.config.copy(untisSchool = null, untisUser = null) }
        _state.value = _state.value.copy(session = null, error = null)
    }
}
