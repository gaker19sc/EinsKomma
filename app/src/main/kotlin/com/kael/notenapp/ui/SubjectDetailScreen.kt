package com.kael.notenapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kael.notenapp.grade.GradeCalc
import com.kael.notenapp.model.GradeType
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Scale
import com.kael.notenapp.model.effectiveIconId
import com.kael.notenapp.model.subjectIconRes
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(vm: NotenViewModel, subjectId: String, entryHalf: HalfYear?, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val subject = data.subjects.find { it.id == subjectId } ?: return
    val entries = data.entries.filter { e -> e.subjectId == subjectId }
    val dark = isSystemInDarkTheme()
    val ende = entryHalf == null
    val notes6 = subject.scale == Scale.NOTES_6

    var showAddEntryDialog by remember { mutableStateOf(false) }
    var entryType by remember { mutableStateOf(GradeType.WRITTEN) }
    var entryValue by remember { mutableStateOf<Double?>(null) }
    var showOverrideDialog by remember { mutableStateOf(false) }
    var overrideValue by remember { mutableStateOf<Double?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFinaleDialog by remember { mutableStateOf(false) }
    var finaleValue by remember { mutableStateOf<Double?>(null) }
    var showEditSubjectDialog by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var editTeacher by remember { mutableStateOf("") }
    var editIconId by remember { mutableStateOf<String?>(null) }
    var editEntryId by remember { mutableStateOf<String?>(null) }
    var editEntryValue by remember { mutableStateOf<Double?>(null) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                Image(
                    painter = painterResource(subjectIconRes(effectiveIconId(subject))),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    colorFilter = ColorFilter.tint(if (dark) Color(0xFFEAEAEA) else Color(0xFF1A1A1A)),
                )
                Text(subject.name, style = MaterialTheme.typography.headlineSmall)
                subject.teacherName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    editName = subject.name; editTeacher = subject.teacherName ?: ""; editIconId = subject.iconId
                    showEditSubjectDialog = true
                }) { Icon(Icons.Default.Edit, contentDescription = "Fach bearbeiten") }
                IconButton(onClick = { showDeleteDialog = true }) { Icon(Icons.Default.Delete, contentDescription = "Fach löschen") }
            }

            if (ende) {
                // Ende mode: only the finale override is shown/set, no entries or weightings.
                val final = GradeCalc.yearFinal(subject, entries)
                val computed = GradeCalc.computedYear(subject, entries)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Endnote", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val finalColor = final?.let { gradeColor(it, dark, subject.scale) } ?: Color.Unspecified
                            Text(final?.let { GradeCalc.formatNote(it, subject.scale) } ?: "-", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = finalColor)
                            if (notes6 || subject.finaleOverride != null) {
                                computed?.let { Text(" (${if (notes6) GradeCalc.formatNoteDecimal(it) else GradeCalc.format(it, subject.scale)})", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (subject.finaleOverride == null) {
                        OutlinedButton(onClick = { finaleValue = null; showFinaleDialog = true }) { Text("Endnote setzen") }
                    } else {
                        OutlinedButton(onClick = { vm.setFinaleOverride(subjectId, null) }) { Text("Endnote entfernen") }
                    }
                }
            } else {
                val half = entryHalf!!
                val currentOverride = if (half == HalfYear.H1) subject.overrideH1 else subject.overrideH2
                val final = GradeCalc.halfFinal(subject, entries, half)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(if (half == HalfYear.H1) "Endnote Halbjahr 1" else "Endnote Halbjahr 2", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val finalColor = final?.let { gradeColor(it, dark, subject.scale) } ?: Color.Unspecified
                            Text(final?.let { GradeCalc.formatNote(it, subject.scale) } ?: "-", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = finalColor)
                            if (notes6 || currentOverride != null) {
                                GradeCalc.computedHalf(subject, entries, half)?.let {
                                    Text(" (${if (notes6) GradeCalc.formatNoteDecimal(it) else GradeCalc.format(it, subject.scale)})", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (half == HalfYear.H1) "Gewichtung Halbjahr 1" else "Gewichtung Halbjahr 2", style = MaterialTheme.typography.titleMedium)
                        val writtenPercent = if (half == HalfYear.H1) subject.writtenPercentH1 else subject.writtenPercentH2
                        val writtenInt = Math.round(writtenPercent * 100).toInt()
                        val oralInt = 100 - writtenInt
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Schriftlich $writtenInt%", modifier = Modifier.weight(1f))
                            Slider(
                                value = writtenInt / 100f,
                                onValueChange = { vm.setWrittenPercent(subjectId, half, Math.round(it * 100) / 100.0) },
                                valueRange = 0f..1f,
                                steps = 19,
                                modifier = Modifier.weight(2f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Mündlich $oralInt%", modifier = Modifier.weight(1f))
                            Slider(
                                value = oralInt / 100f,
                                onValueChange = { vm.setWrittenPercent(subjectId, half, 1.0 - Math.round(it * 100) / 100.0) },
                                valueRange = 0f..1f,
                                steps = 19,
                                modifier = Modifier.weight(2f)
                            )
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Gewichtung für den Schnitt", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = subject.weight.toFloat(),
                            onValueChange = { vm.setSubjectWeight(subjectId, it.toDouble()) },
                            valueRange = 0f..2f,
                            steps = 3,
                        )
                        Text("Gewichtung: ${String.format(Locale.GERMAN, "%.1f", subject.weight)}x", style = MaterialTheme.typography.bodySmall)
                    }
                }

                for (type in listOf(GradeType.WRITTEN, GradeType.ORAL)) {
                    val typeEntries = entries.filter { it.halfYear == half && it.type == type }.sortedBy { it.timestamp }
                    if (typeEntries.isEmpty()) continue
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (type == GradeType.WRITTEN) "Schriftlich" else "Mündlich", style = MaterialTheme.typography.titleSmall)
                            for (e in typeEntries) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(GradeCalc.formatNote(e.value, subject.scale), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { editEntryId = e.id; editEntryValue = if (notes6) nearestStepValue(e.value) else e.value; }) { Icon(Icons.Default.Edit, contentDescription = "Note bearbeiten") }
                                    IconButton(onClick = { vm.deleteEntry(e.id) }) { Icon(Icons.Default.Delete, contentDescription = "Löschen") }
                                }
                            }
                            if (typeEntries.size == 2) {
                                val first = typeEntries[0]
                                val percent = Math.round(first.weightPercent * 100).toInt()
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("$percent% / ${100 - percent}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Slider(
                                        value = percent / 100f,
                                        onValueChange = { vm.setEntryWeight(first.id, Math.round(it * 100) / 100.0) },
                                        valueRange = 0f..1f,
                                        steps = 19,
                                        modifier = Modifier.weight(2f)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { entryValue = null; showAddEntryDialog = true }) { Text("Note hinzufügen") }
                    if (currentOverride == null) {
                        OutlinedButton(onClick = { overrideValue = null; showOverrideDialog = true }) { Text("Endnote setzen") }
                    } else {
                        OutlinedButton(onClick = { vm.setOverride(subjectId, half, null) }) { Text("Endnote entfernen") }
                    }
                }
            }
        }
    }

    if (showAddEntryDialog && !ende) {
        AlertDialog(
            onDismissRequest = { showAddEntryDialog = false },
            title = { Text("Note hinzufügen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (entryType == GradeType.WRITTEN) Button(onClick = { entryType = GradeType.WRITTEN }) { Text("Schriftlich") }
                        else OutlinedButton(onClick = { entryType = GradeType.WRITTEN }) { Text("Schriftlich") }
                        if (entryType == GradeType.ORAL) Button(onClick = { entryType = GradeType.ORAL }) { Text("Mündlich") }
                        else OutlinedButton(onClick = { entryType = GradeType.ORAL }) { Text("Mündlich") }
                    }
                    if (notes6) NotePicker(entryValue) { entryValue = it }
                    else OutlinedTextField(
                        value = entryValue?.let { GradeCalc.format(it, Scale.POINTS_15) } ?: "", onValueChange = { entryValue = it.replace(',', '.').toDoubleOrNull() }, label = { Text("Punkte (0..15)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            },
            confirmButton = {
                val value = entryValue
                val full = vm.isCategoryFull(subjectId, entryType, entryHalf!!, data)
                Button(
                    onClick = { vm.addEntry(subjectId, entryType, value ?: 0.0, entryHalf!!); showAddEntryDialog = false },
                    enabled = value != null && (notes6 || (value >= 0.0 && value <= 15.0)) && !full
                ) { Text(if (full) "Maximal 2" else "Hinzufügen") }
            },
            dismissButton = { TextButton(onClick = { showAddEntryDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (showOverrideDialog && !ende) {
        val half = entryHalf!!
        AlertDialog(
            onDismissRequest = { showOverrideDialog = false },
            title = { Text("Endnote setzen") },
            text = {
                if (notes6) NotePicker(overrideValue) { overrideValue = it }
                else OutlinedTextField(
                    value = overrideValue?.let { GradeCalc.format(it, Scale.POINTS_15) } ?: "", onValueChange = { overrideValue = it.replace(',', '.').toDoubleOrNull() }, label = { Text("Punkte (0..15)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                val value = overrideValue
                Button(
                    onClick = { vm.setOverride(subjectId, half, value); showOverrideDialog = false },
                    enabled = value != null && (notes6 || (value >= 0.0 && value <= 15.0))
                ) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { showOverrideDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (showFinaleDialog) {
        AlertDialog(
            onDismissRequest = { showFinaleDialog = false },
            title = { Text("Endnote setzen") },
            text = {
                if (notes6) NotePicker(finaleValue) { finaleValue = it }
                else OutlinedTextField(
                    value = finaleValue?.let { GradeCalc.format(it, Scale.POINTS_15) } ?: "", onValueChange = { finaleValue = it.replace(',', '.').toDoubleOrNull() }, label = { Text("Punkte (0..15)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                val value = finaleValue
                Button(
                    onClick = { vm.setFinaleOverride(subjectId, value); showFinaleDialog = false },
                    enabled = value != null && (notes6 || (value >= 0.0 && value <= 15.0))
                ) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { showFinaleDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (showEditSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showEditSubjectDialog = false },
            title = { Text("Fach bearbeiten") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Name") })
                    OutlinedTextField(value = editTeacher, onValueChange = { editTeacher = it }, label = { Text("Lehrer (optional)") })
                    SubjectIconRow(editName, editIconId) { editIconId = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.updateSubject(subjectId, editName, editTeacher)
                    vm.setSubjectIcon(subjectId, editIconId)
                    showEditSubjectDialog = false
                }, enabled = editName.isNotBlank()) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { showEditSubjectDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (editEntryId != null) {
        AlertDialog(
            onDismissRequest = { editEntryId = null },
            title = { Text("Note bearbeiten") },
            text = {
                if (notes6) NotePicker(editEntryValue) { editEntryValue = it }
                else OutlinedTextField(
                    value = editEntryValue?.let { GradeCalc.format(it, Scale.POINTS_15) } ?: "", onValueChange = { editEntryValue = it.replace(',', '.').toDoubleOrNull() }, label = { Text("Punkte (0..15)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                val value = editEntryValue
                Button(
                    onClick = { vm.updateEntryValue(editEntryId!!, value ?: 0.0); editEntryId = null },
                    enabled = value != null && (notes6 || (value >= 0.0 && value <= 15.0))
                ) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { editEntryId = null }) { Text("Abbrechen") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Fach löschen?") },
            text = { Text("Fach '${subject.name}' wirklich löschen? Wird für alle Halbjahre gelöscht (Noten + Gewichtungen + Override).") },
            confirmButton = { Button(onClick = { vm.deleteSubject(subjectId); showDeleteDialog = false; onBack() }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Abbrechen") } }
        )
    }
}

/** Nearest NOTES_6 step value to a stored double (for opening the edit dialog). */
private fun nearestStepValue(value: Double): Double {
    var best = GradeCalc.NOTES6_STEPS[0].first
    var bestDist = Double.MAX_VALUE
    for ((v, _) in GradeCalc.NOTES6_STEPS) {
        val d = Math.abs(v - value)
        if (d < bestDist) { bestDist = d; best = v }
    }
    return best
}

/** 3-column grid of the 16 NOTES_6 steps (1+ 1 1-, 2+ 2 2-, …); the lone 6 sits centered under the 5. */
@Composable
private fun NotePicker(selected: Double?, onSelect: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GradeCalc.NOTES6_STEPS.chunked(3).forEach { rowSteps ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rowSteps.size < 3) Spacer(modifier = Modifier.weight(1f))
                for ((value, label) in rowSteps) {
                    val isSel = selected != null && Math.abs(selected - value) < 1e-6
                    val mod = Modifier.weight(1f)
                    if (isSel) Button(onClick = { onSelect(value) }, modifier = mod) { Text(label) }
                    else OutlinedButton(onClick = { onSelect(value) }, modifier = mod) { Text(label) }
                }
                if (rowSteps.size < 3) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}