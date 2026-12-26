package com.eggfine.maskgo.ui

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*
import com.eggfine.shadow.ui.Shadow
import java.io.DataInputStream

// Equirectangular Natural Earth land rings, units of 1/180 degree.
@Composable
private fun rememberLand(): Path {
    val context = LocalContext.current
    return remember(context) {
        val path = Path().apply { fillType = PathFillType.EvenOdd }
        DataInputStream(context.assets.open("land.bin").buffered()).use { data ->
            while (true) {
                val count = data.readUnsignedShort()
                if (count == 0) break
                repeat(count) { index ->
                    val x = 180f + data.readShort() / 180f
                    val y = 90f - data.readShort() / 180f
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        path
    }
}

@Composable
fun WorldMap(point: Point, preview: Point?, onPreview: (Point?) -> Unit, commit: (Point) -> Unit) {
    var zoom by rememberSaveable { mutableIntStateOf(1) }
    val viewport = remember(point, zoom) { Viewport(point, zoom) }
    val land = rememberLand()
    val marker = preview ?: point
    val controlsAtTop = viewport.x(point.lon) < .22f && viewport.y(point.lat) > .5f
    val resetAtTop = viewport.x(point.lon) > .78f && viewport.y(point.lat) > .5f
    val latestCommit by rememberUpdatedState(commit)
    val latestPreview by rememberUpdatedState(onPreview)
    val label = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4F1EF.toInt() } }
    val geoLabels = remember {
        val preferred = listOf("纽约", "北京", "伦敦", "圣保罗", "悉尼", "开罗", "新德里", "洛杉矶", "开普敦", "东京")
        (preferred + cities.keys).distinct().map { it to cities.getValue(it) }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(1.95f).clip(RoundedCornerShape(18.dp))) {
        Canvas(
            Modifier.matchParentSize()
                .semantics { contentDescription = "离线选点地图，$zoom 倍，点击或拖动调整位置" }
                .pointerInput(viewport) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun toPoint(pos: Offset) = viewport.point(pos.x / size.width, pos.y / size.height)
                        latestPreview(toPoint(down.position))
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed || event.changes.size > 1) break
                                val next = toPoint(change.position)
                                change.consume()
                                if (!change.pressed) {
                                    latestCommit(next)
                                    break
                                }
                                latestPreview(next)
                            }
                        } finally {
                            latestPreview(null)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            fun xy(p: Point) = Offset(viewport.x(p.lon) * w, viewport.y(p.lat) * h)
            val pin = xy(marker)
            drawRect(Brush.linearGradient(listOf(Color(0xFF07303F), Color(0xFF0B4752), Color(0xFF072D3F))))
            clipRect {
                val sx = w * zoom / 360f
                val sy = h * zoom / 180f
                withTransform({
                    translate(viewport.x(-180.0) * w, viewport.y(90.0) * h)
                    scale(sx, sy, Offset.Zero)
                }) {
                    drawPath(land, Color(0xFF28726F))
                    drawPath(land, Color(0xFF5CA798), style = Stroke(.42.dp.toPx() / sx))
                }
                val interval = (30 / zoom).coerceAtLeast(1)
                for (lon in -180..180 step interval) {
                    val x = viewport.x(lon.toDouble()) * w
                    if (x in 0f..w) drawLine(Color(0x238FDDD1), Offset(x, 0f), Offset(x, h), .6.dp.toPx())
                }
                for (lat in -90..90 step interval) {
                    val y = viewport.y(lat.toDouble()) * h
                    if (y in 0f..h) drawLine(if (lat == 0) Color(0x55ACEAD9) else Color(0x238FDDD1),
                        Offset(0f, y), Offset(w, y), .6.dp.toPx())
                }
                val used = mutableListOf(
                    RectF(pin.x - 12.dp.toPx(), pin.y - 12.dp.toPx(), pin.x + 12.dp.toPx(), pin.y + 12.dp.toPx()),
                    if (controlsAtTop) RectF(0f, 0f, 48.dp.toPx(), 98.dp.toPx())
                    else RectF(0f, h - 98.dp.toPx(), 48.dp.toPx(), h),
                )
                if (zoom > 1) used += if (resetAtTop) RectF(w - 60.dp.toPx(), 0f, w, 47.dp.toPx())
                    else RectF(w - 60.dp.toPx(), h - 47.dp.toPx(), w, h)
                label.textSize = 9.5.dp.toPx()
                label.setShadowLayer(2.dp.toPx(), 0f, 1.dp.toPx(), 0xDD00202C.toInt())
                for ((name, city) in geoLabels) {
                    val dot = xy(city)
                    if (dot.x !in 0f..w || dot.y !in 0f..h) continue
                    val bounds = RectF(dot.x - 3.dp.toPx(), dot.y - 9.dp.toPx(),
                        dot.x + label.measureText(name) + 9.dp.toPx(), dot.y + 9.dp.toPx())
                    if (bounds.left < 0 || bounds.right > w || bounds.top < 0 || bounds.bottom > h ||
                        used.any { RectF.intersects(it, bounds) }) continue
                    used += bounds
                    drawCircle(Color(0xFFC4F9E9), 1.55.dp.toPx(), dot)
                    drawContext.canvas.nativeCanvas.drawText(name, dot.x + 4.dp.toPx(), dot.y + 3.dp.toPx(), label)
                }
                val amber = Color(0xFFFFB963)
                drawCircle(amber.copy(alpha = .17f), 16.dp.toPx(), pin)
                drawCircle(amber.copy(alpha = .66f), 11.dp.toPx(), pin, style = Stroke(.9.dp.toPx()))
                drawCircle(Color.White, 6.5.dp.toPx(), pin)
                drawCircle(Color(0xFFFF9136), 4.8.dp.toPx(), pin)
            }
        }
        Column(
            Modifier.align(if (controlsAtTop) Alignment.TopStart else Alignment.BottomStart).padding(7.dp)
                .background(Color(0xAF05252F), RoundedCornerShape(15.dp)), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (increase in listOf(true, false)) {
                val enabled = if (increase) zoom < 32 else zoom > 1
                val button = if (enabled) Modifier.shadowAction { zoom = if (increase) zoom * 2 else zoom / 2 } else Modifier
                Box(
                    button.size(40.dp).semantics { contentDescription = if (increase) "放大地图" else "缩小地图" },
                    contentAlignment = Alignment.Center,
                ) { Glyph(if (increase) Symbol.Plus else Symbol.Minus, Color.White.copy(alpha = if (enabled) 1f else .42f), 17.dp) }
            }
        }
        if (zoom > 1) {
            ShadowText("$zoom×", Modifier.align(if (resetAtTop) Alignment.TopEnd else Alignment.BottomEnd).padding(7.dp)
                .background(Color(0xAF05252F), RoundedCornerShape(12.dp)).shadowAction { zoom = 1 }
                .padding(horizontal = 11.dp, vertical = 7.dp), style = Shadow.type.caption.copy(fontSize = 12.sp), color = Color.White)
        }
    }
}
