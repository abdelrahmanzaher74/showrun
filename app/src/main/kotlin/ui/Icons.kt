package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The few icons the app needs, drawn as lines on a 24 by 24 grid. */
object LineIcons {
    val Back = icon("M15 5l-7 7 7 7", mirrored = true)
    val Next = icon("M9 5l7 7-7 7", mirrored = true)
    val Down = icon("M5 9l7 7 7-7")
    val Add = icon("M12 5v14M5 12h14")
    val Copy = icon("M9 9h10v11H9zM5 15V4h10")
    val Refresh = icon("M19 8a8 8 0 1 0 1 6M19 3v5h-5")
    val Lock = icon("M6 11h12v9H6zM8 11V8a4 4 0 0 1 8 0v3")
    val Warning = icon("M12 4L2.5 20h19zM12 10v4M12 17v.5")
    val Check = icon("M5 12.5l4.5 4.5L19 7")
    val More = icon("M12 5.5v.01M12 12v.01M12 18.5v.01", width = 3f)
    val Eye = icon("M2 12s4-7 10-7 10 7 10 7-4 7-10 7-10-7-10-7zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6")
    val EyeOff = icon("M4 4l16 16M6.5 7.5C3.6 9.4 2 12 2 12s4 7 10 7c1.8 0 3.400-.6 4.800-1.400M10 5.200C10.600 5.100 11.300 5 12 5c6 0 10 7 10 7s-.9 1.600-2.500 3.300")

    private fun icon(path: String, mirrored: Boolean = false, width: Float = 2f): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f, autoMirror = mirrored)
            .addPath(
                PathParser().parsePathString(path).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
