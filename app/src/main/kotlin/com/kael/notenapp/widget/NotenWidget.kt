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
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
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
 * Notan-style widget: dark rounded card with a title line and one large
 * average value. Resizable (3x1 up to 4x2, both axes); tapping opens the app.
 */
class NotenWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = GradeStore.load(context)
        val half = data.entryHalf
        val avg = GradeCalc.overallAverage(data.subjects, data.entries, data.config, half)
        val label = when (half) {
            HalfYear.H1 -> "Halbjahr 1"
            HalfYear.H2 -> "Halbjahr 2"
            null -> "Gesamt"
        }
        provideContent { WidgetCard(label, avg) }
    }
}

private val titleColor = ColorProvider(Color(0xFF9E9E9E))
private val valueColor = ColorProvider(Color(0xFFF2F2F2))

@Composable
private fun WidgetCard(label: String, avg: Double?) {
    val titleStyle = TextStyle(color = titleColor, fontSize = TextUnit(13f, TextUnitType.Sp))
    val valueStyle = TextStyle(
        color = valueColor,
        fontWeight = FontWeight.Bold,
        fontSize = TextUnit(32f, TextUnitType.Sp)
    )
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(6.dp)
            .clickable(actionStartActivity(MainActivity::class.java))
            .background(ImageProvider(R.drawable.widget_card))
            .padding(16.dp)
    ) {
        Text(label, style = titleStyle)
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(avg?.let { GradeCalc.format(it, Scale.POINTS_15) } ?: "-", style = valueStyle)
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