package com.kael.notenapp

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.kael.notenapp.BuildConfig
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.storage.GradeStore
import com.kael.notenapp.ui.HomeScreen
import com.kael.notenapp.ui.LoginScreen
import com.kael.notenapp.ui.LoginViewModel
import com.kael.notenapp.ui.NotenViewModel
import com.kael.notenapp.ui.SettingsScreen
import com.kael.notenapp.ui.SubjectDetailScreen
import com.kael.notenapp.untis.SessionStore
import com.kael.notenapp.update.UpdateChecker
import com.kael.notenapp.update.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        applyWidgetYear(intent)
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(
                colorScheme = if (dark) darkColorScheme(
                    background = Color(0xFF1C1B1F),
                    surface = Color(0xFF232128),
                    surfaceContainer = Color(0xFF232128),
                    surfaceContainerHigh = Color(0xFF2E2B33),
                    outline = Color(0xFF4A4458),
                ) else lightColorScheme(
                    background = Color(0xFFFFFBFE),
                    surface = Color(0xFFF3EDF7),
                ),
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

                // Auto-Update: beim Start nach GitHub-Release schauen, APK laden, selbst installieren
                val scope = rememberCoroutineScope()
                val syncState by notenVm.sync.collectAsState()
                LaunchedEffect(Unit) { notenVm.restoreSession() }
                LaunchedEffect(syncState.message) {
                    val m = syncState.message
                    if (m != null) {
                        Toast.makeText(applicationContext, m, Toast.LENGTH_SHORT).show()
                        notenVm.clearSyncMessage()
                    }
                }
                var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
                var updateDismissed by remember { mutableStateOf(false) }
                var downloadProgress by remember { mutableStateOf<Float?>(null) }
                LaunchedEffect(Unit) {
                    val latest = withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() }
                    if (latest != null && UpdateChecker.isNewer(latest.versionName, BuildConfig.VERSION_NAME)) {
                        updateInfo = latest
                    }
                }
                if (updateInfo != null && !updateDismissed) {
                    val progress = downloadProgress
                    if (progress == null) {
                        AlertDialog(
                            onDismissRequest = { updateDismissed = true },
                            title = { Text("Update verfügbar") },
                            text = { Text("Version ${updateInfo!!.versionName} ist da. Die App lädt das Update herunter und installiert es direkt auf deinem Handy.") },
                            confirmButton = {
                                Button(onClick = {
                                    val info = updateInfo!!
                                    scope.launch {
                                        downloadProgress = 0f
                                        try {
                                            val file = withContext(Dispatchers.IO) { UpdateChecker.download(applicationContext, info) { downloadProgress = it } }
                                            val uri: Uri = FileProvider.getUriForFile(applicationContext, "com.kael.notenapp.fileprovider", file)
                                            val install = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/vnd.android.package-archive")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            updateDismissed = true
                                            startActivity(install)
                                        } catch (e: Exception) {
                                            downloadProgress = null
                                            updateDismissed = true
                                            Toast.makeText(applicationContext, "Update fehlgeschlagen: ${e.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }) { Text("Update") }
                            },
                            dismissButton = {
                                TextButton(onClick = { updateDismissed = true }) { Text("Später") }
                            },
                        )
                    } else {
                        AlertDialog(
                            onDismissRequest = { },
                            title = { Text("Update wird geladen") },
                            text = { Text("Version ${updateInfo!!.versionName} wird heruntergeladen…") },
                            confirmButton = { Button(enabled = false, onClick = {}) { Text("Lädt…") } },
                        )
                    }
                }

                // Konflikt-Dialog: lokal vs cloud beim Login
                val conflict = syncState.conflict
                if (conflict != null) {
                    var choice by remember(conflict) { mutableStateOf(if (conflict.cloudMs >= conflict.localMs) "cloud" else "local") }
                    val fmt = java.text.SimpleDateFormat("dd.MM. HH:mm", java.util.Locale.GERMANY)
                    AlertDialog(
                        onDismissRequest = { notenVm.resolveConflict(choice == "cloud") },
                        title = { Text("Welche Noten sollen gelten?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Lokal und Cloud sind unterschiedlich. Wähle, was gelten soll – die andere Seite wird überschrieben.", style = MaterialTheme.typography.bodySmall)
                                SyncOption(
                                    label = "Lokal: ${conflict.localN} Fächer, Stand ${if (conflict.localMs > 0) fmt.format(java.util.Date(conflict.localMs)) else "nie"}",
                                    selected = choice == "local",
                                    onClick = { choice = "local" },
                                )
                                SyncOption(
                                    label = "Cloud: ${conflict.remoteN} Fächer, Stand ${fmt.format(java.util.Date(conflict.cloudMs))}",
                                    selected = choice == "cloud",
                                    onClick = { choice = "cloud" },
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = { notenVm.resolveConflict(choice == "cloud") }) { Text("Übernehmen") }
                        },
                        dismissButton = { TextButton(onClick = { notenVm.resolveConflict(false) }) { Text("Lokal behalten") } },
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}