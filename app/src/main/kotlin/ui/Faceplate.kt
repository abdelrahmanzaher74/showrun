package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.abdelrahmanzaher74.showrun.R
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.core.RouterInterface

/** How a socket is drawn. [state] is null when the router did not answer, so nobody knows. */
data class Socket(val number: String, val state: PortState?)

fun List<RouterInterface>.toSockets(known: Boolean = true) = map { Socket(it.number, it.state.takeIf { known }) }

/**
 * The front of a router. A port that works has a cable in it, a port that was shut has a cover,
 * and a port that lost its link is an empty socket with an amber light. The shape tells them apart, not only the colour.
 */
@Composable
fun Faceplate(
    name: String,
    detail: String,
    sockets: List<Socket>,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    demo: Boolean = false,
    reading: Boolean = false,
    cable: Dp = 9.dp,
) {
    val panel = MaterialTheme.panel
    val lights = if (reading) blinking() else 1f
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(panel.plate, MaterialTheme.shapes.medium)
            .border(1.dp, panel.plateEdge, MaterialTheme.shapes.medium)
            .padding(horizontal = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Screws()
        Column(
            Modifier.weight(1f).align(Alignment.Bottom).padding(top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    name, color = panel.plateText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = if (big) ShowRunType.plateNameBig else ShowRunType.plateName,
                )
                if (demo) {
                    Text(
                        stringResource(R.string.demo), color = Color(0xFF26323B), style = ShowRunType.tag,
                        modifier = Modifier.background(panel.tag, MaterialTheme.shapes.medium).padding(horizontal = 7.dp),
                    )
                }
            }
            Text(detail, color = panel.plateSoft, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier.align(Alignment.Bottom).padding(top = 10.dp, bottom = 8.dp).let {
                if (sockets.size > SOCKETS_THAT_FIT) it.width(210.dp).horizontalScroll(rememberScrollState()) else it
            },
            horizontalArrangement = Arrangement.spacedBy(if (big) 12.dp else 9.dp),
        ) {
            for (socket in sockets) SocketView(socket, if (big) 1.35f else 1f, lights, cable)
        }
        Screws()
    }
}

private const val SOCKETS_THAT_FIT = 4

@Composable
private fun blinking(): Float {
    val light by rememberInfiniteTransition(label = "reading").animateFloat(
        initialValue = 1f, targetValue = 0.15f, label = "light",
        animationSpec = infiniteRepeatable(tween(durationMillis = 220), RepeatMode.Reverse),
    )
    return light
}

@Composable
private fun SocketView(socket: Socket, scale: Float, lights: Float, cable: Dp) {
    val panel = MaterialTheme.panel
    val state = when (socket.state) {
        PortState.UP -> R.string.state_up
        PortState.DOWN -> R.string.state_down
        PortState.SHUT -> R.string.state_shut
        null -> R.string.unknown
    }
    val description = stringResource(R.string.port_is, socket.number, stringResource(state))
    Column(
        Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(socket.number, color = panel.plateText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Canvas(Modifier.size((40 * scale).dp, (40 * scale).dp)) { drawSocket(socket.state, panel, lights, cable.toPx()) }
    }
}

/** Drawn on a grid of 40 by 40. The cable hangs over the lower edge of the plate. */
private fun DrawScope.drawSocket(state: PortState?, panel: Panel, lights: Float, cable: Float) {
    val u = size.width / 40f
    fun at(x: Float, y: Float) = Offset(x * u, y * u)
    fun box(w: Float, h: Float) = Size(w * u, h * u)
    val metal = Color(0xFF7C8D98)
    val line = Stroke(1.5f * u)
    val round = CornerRadius(2.5f * u)

    val light = when (state) { PortState.UP -> panel.ledUp; PortState.DOWN -> panel.ledDown; else -> null }
    if (light != null) drawRoundRect(light.copy(alpha = lights), at(4f, 1.5f), box(10f, 5f), CornerRadius(u))
    else drawRoundRect(metal, at(4f, 1.5f), box(10f, 5f), CornerRadius(u), Stroke(u))

    if (state == PortState.SHUT) {
        drawRoundRect(panel.plateEdge, at(2f, 9f), box(36f, 29f), round)
        drawRoundRect(metal, at(2f, 9f), box(36f, 29f), round, line)
        drawLine(panel.plateText, at(13f, 16.5f), at(27f, 30.5f), 2.5f * u, StrokeCap.Round)
        drawLine(panel.plateText, at(27f, 16.5f), at(13f, 30.5f), 2.5f * u, StrokeCap.Round)
        return
    }
    drawRoundRect(panel.socket, at(2f, 9f), box(36f, 29f), round)
    drawRoundRect(metal, at(2f, 9f), box(36f, 29f), round, line)
    if (state == PortState.UP) {
        drawLine(panel.cable, at(20f, 32f), Offset(20f * u, 40f * u + 8.dp.toPx() + cable), 7f * u)
        drawRoundRect(panel.cable, at(8f, 15f), box(24f, 20f), CornerRadius(2f * u))
        drawRect(panel.cableClip, at(15f, 15f), box(10f, 7f))
    } else {
        val opening = Path().apply {
            listOf(8f to 32f, 8f to 20f, 14f to 20f, 14f to 16f, 26f to 16f, 26f to 20f, 32f to 20f, 32f to 32f).forEachIndexed { i, (x, y) ->
                if (i == 0) moveTo(x * u, y * u) else lineTo(x * u, y * u)
            }
        }
        drawPath(opening, Color(0xFF55656F), style = line)
    }
}

@Composable
private fun Screws() {
    val edge = MaterialTheme.panel.plateEdge
    Column(Modifier.fillMaxHeight().padding(vertical = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
        repeat(2) {
            Canvas(Modifier.size(9.dp).alpha(0.9f)) {
                drawCircle(Color(0xFF121A20))
                drawCircle(edge, style = Stroke(1.dp.toPx()))
                drawLine(Color(0xFF64757F), Offset(size.width * .25f, size.height * .75f), Offset(size.width * .75f, size.height * .25f), 1.dp.toPx())
            }
        }
    }
}
