package com.kael.notenapp.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kael.notenapp.MainActivity
import com.kael.notenapp.R
import com.kael.notenapp.grade.GradeCalc
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Scale
import com.kael.notenapp.storage.GradeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Widget like before (H1 / H2 / Ende cells) but on a dark rounded card,
 * resizable in both axes (3x1 up to 4x2); tapping opens the app.
 */
class NotenWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = GradeStore.load(context)
        val h1 = GradeCalc.overallAverage(data.subjects, data.entries, data.config, HalfYear.H1)
        val h2 = GradeCalc.overallAverage(data.subjects, data.entries, data.config, HalfYear.H2)
        val year = GradeCalc.overallAverage(data.subjects, data.entries, data.config, null)
        provideContent { WidgetCard(h1, h2, year) }
    }
}

private val labelColor = ColorProvider(Color(0xFF9E9E9E))
private val valueColor = ColorProvider(Color(0xFFF2F2F2))

@Composable
private fun WidgetCard(h1: Double?, h2: Double?, year: Double?) {
    val valueStyle = TextStyle(color = valueColor, fontWeight = FontWeight.Bold, fontSize = TextUnit(16f, TextUnitType.Sp), textAlign = TextAlign.Center)
    val labelStyle = TextStyle(color = labelColor, fontSize = TextUnit(11f, TextUnitType.Sp), textAlign = TextAlign.Center)
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(6.dp)
            .clickable(actionStartActivity(MainActivity::class.java))
            .background(ImageProvider(R.drawable.widget_card))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetCell("H1", h1, valueStyle, labelStyle)
        WidgetCell("H2", h2, valueStyle, labelStyle)
        WidgetCell("Ende", year, valueStyle, labelStyle)
    }
}

@Composable
private fun WidgetCell(labelText: String, value: Double?, valueStyle: TextStyle, labelStyle: TextStyle) {
    Column(modifier = GlanceModifier.width(62.dp)) {
        Text(labelText, style = labelStyle)
        Text(value?.let { GradeCalc.format(it, Scale.POINTS_15) } ?: "-", style = valueStyle)
    }
}

object WidgetUpdater {
    fun updateAll(context: Context) {
        CoroutineScope(Dispatchers.Main.immediate).launch {
            val manager = GlanceAppWidgetManager(context)
            manager.getGlanceIds(NotenWidget::class.java).forEach { id ->
                runCatching { NotenWidget().update(context, id) }
            }
        }
    }
}