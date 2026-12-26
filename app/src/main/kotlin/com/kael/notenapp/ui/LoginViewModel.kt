package com.kael.notenapp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.Subject
import com.kael.notenapp.storage.GradeStore
import com.kael.notenapp.untis.Import
import com.kael.notenapp.untis.QrCredentials
import com.kael.notenapp.untis.QrLogin
import com.kael.notenapp.untis.SessionStore
import com.kael.notenapp.untis.UntisApi
import com.kael.notenapp.untis.UntisApiException
import com.kael.notenapp.untis.UntisSchool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class LoginMode { QR, MANUAL }

data class LoginUiState(
    val mode: LoginMode = LoginMode.QR,
    val loading: Boolean = false,
    val error: String? = null,
    val qrParsed: QrCredentials? = null,
    val twoFaNeeded: Boolean = false,
    val loggedIn: Boolean = false,
    val askClass: Boolean = false,
    val pendingSubjects: List<Subject> = emptyList(),
)

class LoginViewModel(private val context: Context) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun setMode(mode: LoginMode) {
        _state.value = _state.value.copy(mode = mode, error = null, twoFaNeeded = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun performQrLogin(raw: String) {
        val parsed = QrLogin.parse(raw)
        if (parsed == null) {
            _state.value = _state.value.copy(error = "QR-Code nicht erkannt (untis://setschool erwartet)")
            return
        }
        _state.value = _state.value.copy(qrParsed = parsed, error = null)
        launchLogin {
            val schools = UntisApi.searchSchool(parsed.school)
            val school = pickSchool(schools, parsed.school, parsed.school)
                ?: throw UntisApiException(-1, "Mehrere Schulen gefunden, präzisieren")
            val host = UntisApi.hostFor(school)
            val secret = if (!parsed.key.isNullOrBlank()) {
                parsed.key!!
            } else {
                sharedSecretWith2fa(host, school.loginName ?: parsed.school, parsed.user, "")
            }
            completeLoginFlow(host, school.loginName ?: parsed.school, parsed.user, secret)
        }
    }

    fun performManualLogin(school: String, user: String, password: String, token: String? = null) {
        _state.value = _state.value.copy(error = null, twoFaNeeded = false)
        launchLogin {
            val schools = UntisApi.searchSchool(school)
            if (schools.isEmpty()) throw UntisApiException(-1, "Schule nicht gefunden")
            val chosen = pickSchool(schools, school, school)
                ?: throw UntisApiException(-1, "Mehrere Schulen gefunden, präzisieren")
            val host = UntisApi.hostFor(chosen)
            val loginName = chosen.loginName ?: school
            val secret = sharedSecretWith2fa(host, loginName, user, password, token)
            completeLoginFlow(host, loginName, user, secret)
        }
    }

    private fun pickSchool(schools: List<UntisSchool>, query: String, loginName: String): UntisSchool? {
        if (schools.size == 1) return schools[0]
        val matches = schools.filter {
            it.loginName.equals(loginName, ignoreCase = true) ||
                it.schoolId.equals(query, ignoreCase = true) ||
                it.displayName.equals(query, ignoreCase = true)
        }
        return if (matches.size == 1) matches[0] else null
    }

    private fun sharedSecretWith2fa(host: String, loginName: String, user: String, password: String, token: String? = null): String {
        return try {
            UntisApi.sharedSecret(host, loginName, user, password, token)
        } catch (e: UntisApiException) {
            if (e.is2fa && token == null) {
                _state.value = _state.value.copy(twoFaNeeded = true)
                throw e
            }
            throw e
        }
    }

    private fun completeLoginFlow(host: String, loginName: String, user: String, secret: String) {
        val (userData, master) = UntisApi.userData(host, loginName, user, secret)
        SessionStore.save(context, com.kael.notenapp.untis.UntisSession(host, loginName, user, secret))

        val year = LocalDate.now().year
        val month = LocalDate.now().monthValue
        val (start, end) = if (month >= 7) "$year-08-01" to "${year + 1}-07-31" else "${year - 1}-08-01" to "$year-07-31"

        val elemId = userData.elemId ?: throw UntisApiException(-1, "Kein Element gefunden")
        val timetable = UntisApi.timetable(host, loginName, user, secret, elemId, "STUDENT", start, end)
        val subjects = Import.subjectsFromTimetable(master, timetable)

        GradeStore.update(context) { data ->
            data.config = data.config.copy(untisSchool = loginName, untisUser = user)
        }

        _state.value = _state.value.copy(loggedIn = true, askClass = true, pendingSubjects = subjects, loading = false, error = null)
    }

    fun confirmClass(year: Int) {
        GradeStore.setActiveYear(context, year)
        val subjects = _state.value.pendingSubjects
        if (subjects.isNotEmpty()) {
            GradeStore.update(context) { data ->
                val existingIds = data.subjects.mapNotNull { it.untisSubjectId }.toSet()
                for (s in subjects) {
                    if (s.untisSubjectId != null && s.untisSubjectId !in existingIds) data.subjects.add(s)
                }
            }
        }
        _state.value = _state.value.copy(askClass = false)
    }

    private fun launchLogin(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: UntisApiException) {
                _state.value = _state.value.copy(loading = false, error = "Fehler ${e.code}: ${e.message}")
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = "Verbindung fehlgeschlagen")
            }
        }
    }
}