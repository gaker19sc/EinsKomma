package com.kael.notenapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.storage.GradeStore
import com.kael.notenapp.ui.HomeScreen
import com.kael.notenapp.ui.LoginScreen
import com.kael.notenapp.ui.LoginViewModel
import com.kael.notenapp.ui.NotenViewModel
import com.kael.notenapp.ui.SettingsScreen
import com.kael.notenapp.ui.SubjectDetailScreen
import com.kael.notenapp.untis.SessionStore

class MainActivity : ComponentActivity() {
    private val notenVm by lazy { NotenViewModel(applicationContext) }

    override fun onPause() {
        super.onPause()
        notenVm.flushSaves()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyWidgetYear(intent)
    }

    private fun applyWidgetYear(intent: Intent) {
        val year = intent.getIntExtra("widget_year", -1)
        if (year in GradeStore.YEARS) notenVm.selectYear(year)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyWidgetYear(intent)
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(
                colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
            ) {
                var screen by remember { mutableStateOf(if (SessionStore.load(applicationContext) != null) "home" else "login") }
                var selectedSubjectId by remember { mutableStateOf<String?>(null) }
                // null = Ende-Modus; bleibt bei Navigation zum Fach-Detail erhalten
                var selectedHalf by rememberSaveable { mutableStateOf<HalfYear?>(HalfYear.H1) }
                var showSettings by remember { mutableStateOf(false) }
                val loginVm = remember { LoginViewModel(applicationContext) }
                val data by notenVm.data.collectAsState()
                LaunchedEffect(Unit) { if (data.entryHalf != selectedHalf) selectedHalf = data.entryHalf }

                // Auf dem Home-Screen (kein Settings/Detail offen) nicht abfangen:
                // Back geht dann an das System und beendet die App.
                BackHandler(enabled = showSettings || selectedSubjectId != null) {
                    when {
                        showSettings -> showSettings = false
                        selectedSubjectId != null -> selectedSubjectId = null
                    }
                }

                when (screen) {
                    "home" -> {
                        val subjectId = selectedSubjectId
                        if (showSettings) {
                            SettingsScreen(notenVm, onBack = { showSettings = false }, onOpenLogin = { screen = "login" })
                        } else if (subjectId != null) {
                            SubjectDetailScreen(notenVm, subjectId, entryHalf = selectedHalf, onBack = { selectedSubjectId = null })
                        } else {
                            HomeScreen(notenVm, selectedHalf, onHalfChange = { selectedHalf = it }, onOpenSubject = { id, _ -> selectedSubjectId = id }, onOpenSettings = { showSettings = true }, onImportUntis = { if (SessionStore.load(applicationContext) != null) notenVm.reimportFromUntis() else screen = "login" })
                        }
                    }
                    else -> LoginScreen(loginVm, onLoggedIn = { notenVm.refreshFromStore(); screen = "home" })
                }
            }
        }
    }
}