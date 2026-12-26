package com.kael.notenapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kael.notenapp.grade.GradeCalc
import com.kael.notenapp.model.GradeEntry
import com.kael.notenapp.model.GradeType
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Subject
import com.kael.notenapp.model.Scale
import com.kael.notenapp.model.effectiveIconId
import com.kael.notenapp.model.subjectIconRes
import com.kael.notenapp.storage.GradeStore

private val SORT_MODES = listOf("az" to "A–Z", "za" to "Z–A", "gAsc" to "Note ↑", "gDesc" to "Note ↓")

@Composable
private fun SegmentItem(modifier: Modifier, selected: Boolean, label: String, onClick: () -> Unit) {
    Box(
        modifier = modifier.background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent).clickable(onClick = onClick).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun EKCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        content = content,
    )
}

@Composable
fun HomeScreen(vm: NotenViewModel, selectedHalf: HalfYear?, onHalfChange: (HalfYear?) -> Unit, onOpenSubject: (String, HalfYear?) -> Unit, onOpenSettings: () -> Unit, onImportUntis: () -> Unit) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshFromStore() }
    val data by vm.data.collectAsState()
    val activeYear by vm.year.collectAsState()
    val state by vm.state.collectAsState()
    val subjects = data.subjects
    // Entries grouped once per data change instead of filtering per visible item.
    val entriesBySubject = remember(data.entries) { data.entries.groupBy { it.subjectId } }
    val showEnde = selectedHalf == null
    val dark = isSystemInDarkTheme()

    var showAddDialog by remember { mutableStateOf(false) }
    var addName by remember { mutableStateOf("") }
    var addTeacher by remember { mutableStateOf("") }
    var showSchnittDetails by remember { mutableStateOf(false) }
    var detailsHalf by remember { mutableStateOf<HalfYear?>(HalfYear.H1) }
    var deleteSubjectId by remember { mutableStateOf<String?>(null) }
    var contextMenuSubjectId by remember { mutableStateOf<String?>(null) }
    var editSubjectId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editTeacher by remember { mutableStateOf("") }
    var editIconId by remember { mutableStateOf<String?>(null) }
    var yearMenuOpen by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var legacyYearChoice by remember { mutableStateOf(GradeStore.isLegacyFile(ctx)) }
    val sortPrefs = ctx.getSharedPreferences("ek_sort", android.content.Context.MODE_PRIVATE)
    var sortMode by remember { mutableStateOf(sortPrefs.getString("sortMode", "az") ?: "az") }
    var sortMenuOpen by remember { mutableStateOf(false) }

    // Pager: Seite 0 = H1, 1 = H2, 2 = Ende; Wischen wechselt das Halbjahr.
    // Startet direkt auf der aktiven Seite: kein Flash des anderen Halbjahrs beim Re-Entry.
    val pagerState = rememberPagerState(
        pageCount = { 3 },
        initialPage = when (selectedHalf) { HalfYear.H1 -> 0; HalfYear.H2 -> 1; else -> 2 },
    )
    LaunchedEffect(selectedHalf) {
        val target = when (selectedHalf) { HalfYear.H1 -> 0; HalfYear.H2 -> 1; null -> 2 }
        if (pagerState.settledPage != target) {
            pagerState.animateScrollToPage(
                target,
                animationSpec = tween(350, easing = FastOutSlowInEasing),
            )
        }
    }
    val currentHalfState = rememberUpdatedState(selectedHalf)
    val currentChange = rememberUpdatedState(onHalfChange)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.drop(1).collect { page ->
            val half = when (page) { 0 -> HalfYear.H1; 1 -> HalfYear.H2; else -> null }
            if (half != currentHalfState.value) {
                currentChange.value(half)
                if (half != null) vm.setEntryHalf(half)
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Jahrgang $activeYear", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Box {
                    IconButton(onClick = { yearMenuOpen = true }) { Icon(Icons.Default.ArrowDropDown, contentDescription = "Jahrgangsstufe wählen") }
                    DropdownMenu(expanded = yearMenuOpen, onDismissRequest = { yearMenuOpen = false }) {
                        for (y in GradeStore.YEARS) {
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("$y", modifier = Modifier.weight(1f))
                                        if (y == activeYear) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = { vm.selectYear(y); yearMenuOpen = false },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onOpenSettings() }) { Icon(Icons.Default.Settings, contentDescription = "Einstellungen") }
            }

            if (legacyYearChoice) {
                AlertDialog(
                    onDismissRequest = { },
                    title = { Text("Jahrgangsstufe") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Zu welchem Jahrgang gehören deine bisherigen Noten? Sie werden diesem Jahrgang zugeordnet.")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (y in GradeStore.YEARS) {
                                    Button(onClick = {
                                        GradeStore.assignLegacyYear(ctx, y)
                                        legacyYearChoice = false
                                        vm.reloadFromStore()
                                    }) { Text("$y") }
                                }
                            }
                        }
                    },
                    confirmButton = { }
                )
            }

            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().weight(1f)) { page ->
                val half = when (page) { 0 -> HalfYear.H1; 1 -> HalfYear.H2; else -> null }
                val pageEnde = half == null
                val pageOverall = GradeCalc.overallAverage(data.subjects, data.entries, data.config, half)
                val pageScale = GradeStore.scaleFor(activeYear)
                val pageOverallColor = pageOverall?.let { gradeColor(it, dark, pageScale) } ?: Color.Unspecified
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val listState = rememberLazyListState()
                LaunchedEffect(sortMode) { listState.scrollToItem(0) }
                LaunchedEffect(Unit) { val saved = vm.homeScrolls[page] ?: 0; if (saved > 0) listState.scrollToItem(saved) }
                LaunchedEffect(Unit) { snapshotFlow { listState.firstVisibleItemIndex }.collect { vm.homeScrolls[page] = it } }
                EKCard(modifier = Modifier.fillMaxWidth().clickable { detailsHalf = half; showSchnittDetails = true }, shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(if (pageEnde) "Jahresschnitt" else if (half == HalfYear.H1) "Halbjahr 1" else "Halbjahr 2", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(pageOverall?.let { GradeCalc.formatOverallForScale(it, pageScale) } ?: "-", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = pageOverallColor, modifier = Modifier.weight(1f))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Row(
                            modifier = Modifier.padding(horizontal = 2.dp).clickable { sortMenuOpen = true },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(SORT_MODES.first { it.first == sortMode }.second, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Sortierung wählen", modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            for ((mode, label) in SORT_MODES) {
                                DropdownMenuItem(
                                    text = { Row(verticalAlignment = Alignment.CenterVertically) { Text(label, modifier = Modifier.weight(1f)); if (mode == sortMode) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) } },
                                    onClick = { sortMode = mode; sortMenuOpen = false; sortPrefs.edit().putString("sortMode", mode).apply() },
                                )
                            }
                        }
                    }
                }
                val displayValue = { s: Subject ->
                    val es = entriesBySubject[s.id].orEmpty()
                    val f = if (pageEnde) GradeCalc.yearFinal(s, es) else GradeCalc.halfFinal(s, es, half)
                    val ov = if (pageEnde) s.finaleOverride else if (half == HalfYear.H1) s.overrideH1 else s.overrideH2
                    ov ?: f
                }
                val quality = { s: Subject -> displayValue(s)?.let { v -> if (pageScale == Scale.NOTES_6) -v else v } }
                val sortedSubjects = when (sortMode) {
                    "az" -> subjects.sortedBy { it.name.lowercase() }
                    "za" -> subjects.sortedByDescending { it.name.lowercase() }
                    "gAsc" -> subjects.sortedWith(compareBy({ quality(it) == null }, { quality(it) ?: 0.0 }))
                    "gDesc" -> subjects.sortedWith(compareBy({ quality(it) == null }, { -(quality(it) ?: 0.0) }))
                    else -> subjects.sortedBy { it.name.lowercase() }
                }

                if (subjects.isEmpty()) {
                    Button(onClick = onImportUntis, enabled = !state.loading, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(if (state.loading) "Importiere..." else "Aus Untis importieren")
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sortedSubjects, key = { it.id }) { subject ->
                        val entries = entriesBySubject[subject.id].orEmpty()
                        val final = if (pageEnde) GradeCalc.yearFinal(subject, entries) else GradeCalc.halfFinal(subject, entries, half)
                        EKCard(modifier = Modifier.fillMaxWidth()
                            .combinedClickable(
                                onClick = { onOpenSubject(subject.id, selectedHalf) },
                                onLongClick = { contextMenuSubjectId = subject.id },
                            ), shape = RoundedCornerShape(20.dp)) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(
                                    painter = painterResource(subjectIconRes(effectiveIconId(subject))),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    colorFilter = ColorFilter.tint(if (dark) Color(0xFFEAEAEA) else Color(0xFF1A1A1A)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(subject.name, style = MaterialTheme.typography.titleMedium)
                                    subject.teacherName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                }
                                val override = if (pageEnde) subject.finaleOverride else if (half == HalfYear.H1) subject.overrideH1 else subject.overrideH2
                                val computed = if (pageEnde) GradeCalc.computedYear(subject, entries) else GradeCalc.computedHalf(subject, entries, half)
                                val notes6 = subject.scale == Scale.NOTES_6
                                Column(horizontalAlignment = Alignment.End) {
                                    val displayValue = override ?: final
                                    val subjectColor = displayValue?.let { gradeColor(it, dark, subject.scale) } ?: Color.Unspecified
                                    Text(displayValue?.let { GradeCalc.formatNote(it, subject.scale) } ?: "-", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = subjectColor)
                                    val smallText = if (notes6) computed else if (override != null) computed else null
                                    if (smallText != null) {
                                        Text(if (notes6) "(${GradeCalc.formatNoteDecimal(smallText)})" else "(${GradeCalc.format(smallText, Scale.POINTS_15)})", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clip(CircleShape),
                ) {
                    SegmentItem(modifier = Modifier.weight(1f), selected = !showEnde && selectedHalf == HalfYear.H1, label = "H1", onClick = { onHalfChange(HalfYear.H1); vm.setEntryHalf(HalfYear.H1) })
                    Box(Modifier.width(0.5.dp).height(44.dp).background(MaterialTheme.colorScheme.outline))
                    SegmentItem(modifier = Modifier.weight(1f), selected = !showEnde && selectedHalf == HalfYear.H2, label = "H2", onClick = { onHalfChange(HalfYear.H2); vm.setEntryHalf(HalfYear.H2) })
                    Box(Modifier.width(0.5.dp).height(44.dp).background(MaterialTheme.colorScheme.outline))
                    SegmentItem(modifier = Modifier.weight(1f), selected = showEnde, label = "Ende", onClick = { onHalfChange(null) })
                }
                if (!showEnde) {
                    FloatingActionButton(onClick = { addName = ""; addTeacher = ""; showAddDialog = true }) { Icon(Icons.Default.Add, contentDescription = "Fach hinzufügen") }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Fach hinzufügen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = addName, onValueChange = { addName = it }, label = { Text("Name") })
                    OutlinedTextField(value = addTeacher, onValueChange = { addTeacher = it }, label = { Text("Lehrer (optional)") })
                }
            },
            confirmButton = { Button(onClick = { vm.addSubject(addName, addTeacher); addName = ""; addTeacher = ""; showAddDialog = false }) { Text("Hinzufügen") } },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (contextMenuSubjectId != null) {
        val subject = subjects.find { it.id == contextMenuSubjectId }
        if (subject != null) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { contextMenuSubjectId = null }, contentAlignment = Alignment.Center) {
                Surface(modifier = Modifier.width(300.dp), shape = RoundedCornerShape(20.dp), tonalElevation = 2.dp, shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(subject.name, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.clickable { contextMenuSubjectId = null; editSubjectId = subject.id; editName = subject.name; editTeacher = subject.teacherName ?: ""; editIconId = subject.iconId }.padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Text("Bearbeiten", style = MaterialTheme.typography.bodyLarge)
                        }
                        Row(modifier = Modifier.clickable { contextMenuSubjectId = null; deleteSubjectId = subject.id }.padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            Text("Löschen", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }

    if (editSubjectId != null) {
        AlertDialog(
            onDismissRequest = { editSubjectId = null },
            title = { Text("Fach bearbeiten") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Name") })
                    OutlinedTextField(value = editTeacher, onValueChange = { editTeacher = it }, label = { Text("Lehrer (optional)") })
                    SubjectIconRow(editName, editIconId) { editIconId = it }
                }
            },
            confirmButton = {
                val id = editSubjectId!!
                Button(onClick = {
                    vm.updateSubject(id, editName, editTeacher)
                    vm.setSubjectIcon(id, editIconId)
                    editSubjectId = null
                }, enabled = editName.isNotBlank()) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { editSubjectId = null }) { Text("Abbrechen") } }
        )
    }

    if (deleteSubjectId != null) {
        val subjectName = subjects.find { it.id == deleteSubjectId }?.name ?: ""
        AlertDialog(
            onDismissRequest = { deleteSubjectId = null },
            title = { Text("Fach löschen?") },
            text = { Text("Fach '$subjectName' wirklich löschen? Wird für alle Halbjahre gelöscht (Noten + Gewichtungen + Override).") },
            confirmButton = { Button(onClick = { vm.deleteSubject(deleteSubjectId!!); deleteSubjectId = null }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { deleteSubjectId = null }) { Text("Abbrechen") } }
        )
    }

    if (showSchnittDetails) {
        val dh = detailsHalf
        AlertDialog(
            onDismissRequest = { showSchnittDetails = false },
            title = { Text(if (dh == null) "Jahresschnitt-Details" else if (dh == HalfYear.H1) "Halbjahr 1 Details" else "Halbjahr 2 Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (s in subjects) {
                        val final = if (dh == null) GradeCalc.yearFinal(s, entriesBySubject[s.id].orEmpty()) else GradeCalc.halfFinal(s, entriesBySubject[s.id].orEmpty(), dh)
                        if (final != null) {
                            val w = s.weight
                            val sc = s.scale
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(s.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text("${GradeCalc.formatNote(final, sc)} × ${GradeCalc.format(w, Scale.POINTS_15)} = ${GradeCalc.formatNote(final * w, sc)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Gesamt", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        val pageOverall = GradeCalc.overallAverage(data.subjects, data.entries, data.config, dh)
                        Text(pageOverall?.let { GradeCalc.formatOverallForScale(it, GradeStore.scaleFor(activeYear)) } ?: "-", style = MaterialTheme.typography.titleMedium)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSchnittDetails = false }) { Text("Schließen") } }
        )
    }
}