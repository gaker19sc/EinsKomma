package com.kael.notenapp.ui

import android.content.Intent
import android.net.Uri

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kael.notenapp.export.PdfExport
import com.kael.notenapp.sync.SyncStore
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SettingsScreen(vm: NotenViewModel, onBack: () -> Unit, onOpenLogin: () -> Unit) {
    val data by vm.data.collectAsState()
    val state by vm.state.collectAsState()
    val syncState by vm.sync.collectAsState()
    val session = state.session
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val gson = remember { GsonBuilder().create() }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val bytes = PdfExport.buildBytes(context, vm.load())
                val out = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
                out.use { it.write(bytes) }
                true
            }.getOrDefault(false)
            snackbarHostState.showSnackbar(if (ok) "PDF exportiert" else "PDF-Export fehlgeschlagen")
        }
    }

    var showSyncDialog by remember { mutableStateOf(false) }
    var syncMode by remember { mutableStateOf("in") }
    var syncMail by remember { mutableStateOf("") }
    var syncPass by remember { mutableStateOf("") }
    var syncPass2 by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(gson.toJson(vm.load()).toByteArray()) } != null }.getOrDefault(false)
            snackbarHostState.showSnackbar(if (ok) "Exportiert" else "Export fehlgeschlagen")
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val json = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            val result = if (json.isNullOrBlank()) null else runCatching { vm.importFromJson(json) }.getOrNull()
            snackbarHostState.showSnackbar(
                if (result != null) "Importiert: ${result.subjects} Fächer, ${result.entries} Noten" else "Import fehlgeschlagen"
            )
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
            Text("Einstellungen", style = MaterialTheme.typography.headlineMedium)
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
            Text("v" + com.kael.notenapp.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        EKCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Untis-Konto", style = MaterialTheme.typography.titleMedium)
                if (session == null) {
                    Text("Nicht verbunden")
                    Button(onClick = onOpenLogin, modifier = Modifier.fillMaxWidth()) { Text("Anmelden") }
                } else {
                    Text("${session.host} · ${session.user}")
                    Button(onClick = { vm.reimportFromUntis() }, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.loading) "Importiere..." else "Aus Untis importieren")
                    }
                    OutlinedButton(onClick = { vm.logoutUntis() }, modifier = Modifier.fillMaxWidth()) { Text("Abmelden") }
                }
                if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }

        EKCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Konto & Sync (Cloud)", style = MaterialTheme.typography.titleMedium)
                if (syncState.email == null) {
                    Text("Nicht angemeldet. Noten bleiben nur lokal auf dem Gerät.")
                    Button(onClick = { syncMode = "in"; showSyncDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Anmelden") }
                } else {
                    Text(syncState.email!!)
                    val lp = SyncStore.lastPush(context)
                    Text(if (lp > 0) "Zuletzt synchronisiert: " + SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY).format(java.util.Date(lp)) else "Noch nicht synchronisiert")
                    Button(onClick = { vm.syncNow() }, enabled = !syncState.busy, modifier = Modifier.fillMaxWidth()) { Text(if (syncState.busy) "Synchronisiere..." else "Jetzt synchronisieren") }
                    OutlinedButton(onClick = { vm.logoutSync() }, modifier = Modifier.fillMaxWidth()) { Text("Abmelden") }
                }
                syncState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }

        if (showSyncDialog) {
            val emailOk = android.util.Patterns.EMAIL_ADDRESS.matcher(syncMail.trim()).matches()
            val passOk = syncPass.length >= 6
            val upOk = emailOk && passOk && syncPass == syncPass2
            AlertDialog(
                onDismissRequest = { showSyncDialog = false },
                title = { Text(if (syncMode == "in") "Anmelden" else "Registrieren") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (syncMode == "in") "Noten werden dann online gespeichert und zwischen Web und Android synchronisiert. Ohne Konto bleibt alles nur lokal."
                            else "Konto erstellen. Passwort bitte zur Sicherheit zweimal eingeben.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(value = syncMail, onValueChange = { syncMail = it }, label = { Text("E-Mail") }, singleLine = true, isError = syncMail.isNotEmpty() && !emailOk)
                        OutlinedTextField(value = syncPass, onValueChange = { syncPass = it }, label = { Text("Passwort") }, singleLine = true, isError = syncPass.isNotEmpty() && !passOk, visualTransformation = PasswordVisualTransformation())
                        if (syncMode == "up") {
                            OutlinedTextField(value = syncPass2, onValueChange = { syncPass2 = it }, label = { Text("Passwort wiederholen") }, singleLine = true, isError = syncPass2.isNotEmpty() && syncPass != syncPass2, visualTransformation = PasswordVisualTransformation())
                        }
                        if (syncMail.isNotEmpty() && !emailOk) Text("Bitte eine gültige E-Mail-Adresse eingeben", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        if (syncMode == "up" && syncPass.isNotEmpty() && !passOk) Text("Passwort bitte mindestens 6 Zeichen", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        if (syncMode == "up" && syncPass2.isNotEmpty() && syncPass != syncPass2) Text("Die Passwörter sind nicht gleich", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (syncMode == "in") {
                            if (!emailOk || !passOk) return@Button
                            showSyncDialog = false
                            vm.loginSync(syncMail.trim(), syncPass)
                        } else {
                            if (!upOk) return@Button
                            showSyncDialog = false
                            vm.signupSync(syncMail.trim(), syncPass)
                        }
                    }, enabled = !syncState.busy) { Text(if (syncMode == "in") "Login" else "Registrieren") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { syncMode = if (syncMode == "in") "up" else "in" }) {
                            Text(if (syncMode == "in") "Registrieren" else "Zu Login")
                        }
                        TextButton(onClick = { showSyncDialog = false }) { Text("Abbrechen") }
                    }
                },
            )
        }

        EKCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Daten", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { exportLauncher.launch("noten-export.json") }, modifier = Modifier.fillMaxWidth()) { Text("Exportieren") }
                Button(onClick = { pdfLauncher.launch("notenuebersicht.pdf") }, modifier = Modifier.fillMaxWidth()) { Text("Als PDF exportieren") }
                Button(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Importieren") }
            }
        }

        EKCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Unterstützung", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/gaker19/"))) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Kauf mir einen Kaffee") }
            }
        }

            }
        }
    }
}
