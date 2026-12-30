package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.abdelrahmanzaher74.showrun.R
import io.github.abdelrahmanzaher74.showrun.core.Level
import io.github.abdelrahmanzaher74.showrun.core.Tally
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) IconButton(onBack) { Icon(LineIcons.Back, stringResource(R.string.back)) }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
    )
}

@Composable
fun RefreshAction(reading: Boolean, label: String, onClick: () -> Unit) {
    IconButton(onClick, enabled = !reading) {
        if (reading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp) else Icon(LineIcons.Refresh, label)
    }
}

/** A light plate that holds text or rows. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    border: Color = MaterialTheme.colorScheme.outlineVariant,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    gap: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, border),
    ) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled && !busy, shape = MaterialTheme.shapes.small) {
        if (busy) CircularProgressIndicator(Modifier.padding(end = 10.dp).size(20.dp), strokeWidth = 2.5.dp)
        else if (icon != null) Icon(icon, null, Modifier.padding(end = 10.dp).size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, quiet: Boolean = false) {
    val color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
    OutlinedButton(
        onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.5.dp, if (quiet) MaterialTheme.colorScheme.outlineVariant else color),
    ) { Text(text, color = color, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, modifier.semantics { heading() }, color = color, style = MaterialTheme.typography.labelMedium)

@Composable
fun IconLine(icon: ImageVector, text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, strong: Boolean = false) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(19.dp), tint = color)
        Text(text, color = color, style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
    }
}

/** Lines from the command line, with the ones that matter marked. */
@Composable
fun CodeBlock(lines: List<String>, modifier: Modifier = Modifier, marked: Set<Int> = emptySet()) {
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.panel.field, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(vertical = 8.dp),
    ) {
        lines.forEachIndexed { i, line ->
            Text(
                line, style = ShowRunType.command,
                modifier = Modifier.fillMaxWidth()
                    .background(if (i in marked) MaterialTheme.panel.removedGround else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
fun Level.color() = when (this) {
    Level.HIGH -> MaterialTheme.panel.high
    Level.MEDIUM -> MaterialTheme.panel.medium
    Level.LOW -> MaterialTheme.panel.low
}

/** Each level has its own shape as well as its colour: a triangle, a diamond and a ring. */
@Composable
fun LevelMark(level: Level, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val color = level.color()
    Canvas(modifier.size(size)) {
        val u = this.size.width / 14f
        fun shape(vararg points: Pair<Float, Float>) = Path().apply {
            points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * u, y * u) else lineTo(x * u, y * u) }
            close()
        }
        val line = Stroke(1.6f * u, join = StrokeJoin.Round)
        when (level) {
            Level.HIGH -> shape(7f to 1.5f, 13f to 12.5f, 1f to 12.5f).let { drawPath(it, color); drawPath(it, color, style = line) }
            Level.MEDIUM -> shape(7f to 1f, 13f to 7f, 7f to 13f, 1f to 7f).let { drawPath(it, color); drawPath(it, color, style = line) }
            Level.LOW -> drawCircle(color, 4.6f * u, style = line)
        }
    }
}

@Composable
fun TallyLine(tally: Tally, modifier: Modifier = Modifier) {
    if (tally.total == 0) {
        Text(stringResource(R.string.nothing_found), modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        return
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val counts = listOf(
            Triple(Level.HIGH, tally.high, R.string.count_high), Triple(Level.MEDIUM, tally.medium, R.string.count_medium),
            Triple(Level.LOW, tally.low, R.string.count_low),
        )
        for ((level, count, text) in counts) {
            if (count == 0) continue
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                LevelMark(level, size = 12.dp)
                Text(stringResource(text, count), color = level.color(), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = MaterialTheme.typography.titleSmall.fontWeight))
            }
        }
    }
}

/** "02:59" for today, otherwise the date too. */
fun Instant.short(zone: ZoneId = ZoneId.systemDefault()): String {
    val local = atZone(zone)
    val time = DateTimeFormatter.ofPattern("HH:mm")
    return if (local.toLocalDate() == LocalDate.now(zone)) local.format(time) else local.format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
}

fun Instant.full(zone: ZoneId = ZoneId.systemDefault()): String = atZone(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
fun Instant.day(zone: ZoneId = ZoneId.systemDefault()): String = atZone(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
