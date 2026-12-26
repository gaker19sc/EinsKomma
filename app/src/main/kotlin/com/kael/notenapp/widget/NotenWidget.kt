package com.kael.notenapp.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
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
 * Widget like before (H1 / H2 / Ende cells) on a dark card that fills the
 * widget (launcher rounds the corners), cells stretch with the size,
 * resizable in both axes (3x1 up to 4x2); tapping opens the app.
 */
class NotenWidget(private val year: Int = GradeStore.DEFAULT_YEAR) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val year0 = year
        val data = GradeStore.loadYear(context, year)
        val h1 = GradeCalc.overallAverage(data.subjects, data.entries, data.config, HalfYear.H1)
        val h2 = GradeCalc.overallAverage(data.subjects, data.entries, data.config, HalfYear.H2)
        val year = GradeCalc.overallAverage(data.subjects, data.entries, data.config, null)
        provideContent { WidgetCard(h1, h2, year, GradeStore.scaleFor(year0)) }
    }
}

private val labelColor = ColorProvider(Color(0xFF9E9E9E))
private val valueColor = ColorProvider(Color(0xFFF2F2F2))

@Composable
private fun WidgetCard(h1: Double?, h2: Double?, year: Double?, scale: Scale) {
    val valueStyle = TextStyle(color = valueColor, fontWeight = FontWeight.Bold, fontSize = TextUnit(16f, TextUnitType.Sp), textAlign = TextAlign.Center)
    val labelStyle = TextStyle(color = labelColor, fontSize = TextUnit(11f, TextUnitType.Sp), textAlign = TextAlign.Center)
    val ctx = LocalContext.current
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable {
                ctx.startActivity(
                    Intent(ctx, MainActivity::class.java)
                        .putExtra("widget_year", year)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            .background(ImageProvider(R.drawable.widget_card))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetCell("H1", h1, valueStyle, labelStyle, scale, GlanceModifier.defaultWeight())
        WidgetCell("H2", h2, valueStyle, labelStyle, scale, GlanceModifier.defaultWeight())
        WidgetCell("Ende", year, valueStyle, labelStyle, scale, GlanceModifier.defaultWeight())
    }
}

@Composable
private fun WidgetCell(labelText: String, value: Double?, valueStyle: TextStyle, labelStyle: TextStyle, scale: Scale, modifier: GlanceModifier) {
    Column(modifier = modifier) {
        Text(labelText, style = labelStyle)
        Text(value?.let { GradeCalc.formatNote(it, scale) } ?: "-", style = valueStyle)
    }
}

object WidgetUpdater {
    fun updateAll(context: Context) {
        CoroutineScope(Dispatchers.Main.immediate).launch {
            val manager = GlanceAppWidgetManager(context)
            for (widget in GradeStore.YEARS.map { NotenWidget(it) }) {
                manager.getGlanceIds(widget.javaClass).forEach { id ->
                    runCatching { widget.update(context, id) }
                }
            }
        }
    }
}