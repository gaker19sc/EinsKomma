package com.kael.notenapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kael.notenapp.model.SUBJECT_ICON_IDS
import com.kael.notenapp.model.autoIconId
import com.kael.notenapp.model.subjectIconRes

/** Horizontal icon picker: "Auto" chip + all bundled icons; selection sets iconId (null = auto). */
@Composable
fun SubjectIconRow(subjectName: String, selectedId: String?, onSelect: (String?) -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurface
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Icon", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
            item {
                IconChip(selected = selectedId == null, label = "Auto", onClick = { onSelect(null) }) {
                    IconThumb(painterResource(subjectIconRes(autoIconId(subjectName))), tint)
                }
            }
            items(SUBJECT_ICON_IDS) { id ->
                IconChip(selected = selectedId == id, label = null, onClick = { onSelect(id) }) {
                    IconThumb(painterResource(subjectIconRes(id)), tint)
                }
            }
        }
    }
}

@Composable
private fun IconChip(selected: Boolean, label: String?, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    content()
                    Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            } else {
                content()
            }
        }
    }
}

@Composable
private fun IconThumb(painter: Painter, tint: Color) {
    Image(
        painter = painter,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        colorFilter = ColorFilter.tint(tint),
    )
}