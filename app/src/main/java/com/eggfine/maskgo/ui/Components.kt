package com.eggfine.maskgo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*
import com.eggfine.shadow.ui.Shadow

enum class Symbol(val path: String) {
    Home("M3 10 L12 3 L21 10 V20 Q21 21 20 21 H15 V14 H9 V21 H4 Q3 21 3 20 Z"),
    Sort("M4 5 H20 M4 12 H15 M4 19 H10"),
    Globe("M22 12 A10 10 0 1 1 2 12 A10 10 0 1 1 22 12 M2 12 H22 M12 2 C6 7 6 17 12 22 C18 17 18 7 12 2"),
    Apps("M3 5 Q3 3 5 3 H8 Q10 3 10 5 V8 Q10 10 8 10 H5 Q3 10 3 8 Z M14 5 Q14 3 16 3 H19 Q21 3 21 5 V8 Q21 10 19 10 H16 Q14 10 14 8 Z M3 16 Q3 14 5 14 H8 Q10 14 10 16 V19 Q10 21 8 21 H5 Q3 21 3 19 Z M14 17.5 H21 M17.5 14 V21"),
    Tune("M3 7 H7 M13 7 H21 M3 17 H12 M18 17 H21 M13 7 A3 3 0 1 1 7 7 A3 3 0 1 1 13 7 M18 17 A3 3 0 1 1 12 17 A3 3 0 1 1 18 17"),
    Settings("M10 2 H14 L15 4.6 L17 5.6 L20 5.6 L22 9 L20 11 V13 L22 15 L20 18.4 L17 18.4 L15 19.4 L14 22 H10 L9 19.4 L7 18.4 H4 L2 15 L4 13 V11 L2 9 L4 5.6 H7 L9 4.6 Z M16 12 A4 4 0 1 1 8 12 A4 4 0 1 1 16 12"),
    Pin("M20 10 C20 16 12 22 12 22 S4 16 4 10 A8 8 0 1 1 20 10 M15 10 A3 3 0 1 1 9 10 A3 3 0 1 1 15 10"),
    Clock("M22 12 A10 10 0 1 1 2 12 A10 10 0 1 1 22 12 M12 6 V12 L16 15"),
    Phone("M4 3 L8 2 L11 8 L8 11 Q10 15 13 16 L16 13 L22 16 L21 20 C19 25 0 17 2 5 Z"),
    Signal("M4 20 V16 M9 20 V12 M14 20 V8 M19 20 V4"),
    Sim("M5 21 V8 L11 2 H19 V21 Z M9 12 H15 V17 H9 Z"),
    Code("M7 7 L2 12 L7 17 M17 7 L22 12 L17 17 M14 4 L10 20"),
    Shuffle("M3 6 H5 C12 6 12 18 18 18 H21 M18 15 L21 18 L18 21 M3 18 H5 Q8 18 10 15 M14 9 Q16 6 18 6 H21 M18 3 L21 6 L18 9"),
    Next("M9 5 L16 12 L9 19"),
    Down("M5 9 L12 16 L19 9"),
    Layers("M2 8 L12 3 L22 8 L12 13 Z M2 13 L12 18 L22 13 M2 17 L12 22 L22 17"),
    Refresh("M21 10 A9 9 0 1 0 20 16 M21 4 V10 H15"),
    Undo("M9 4 L3 10 L9 16 M3 10 H14 Q22 10 20 20"),
    Plus("M4 12 H20 M12 4 V20"),
    Minus("M4 12 H20"),
    Trash("M3 6 H21 M9 6 V3 H15 V6 M5 6 L6 21 H18 L19 6 M10 10 V17 M14 10 V17"),
    Pulse("M2 13 H6 L9 4 L14 20 L17 11 H22"),
    Shield("M12 2 Q16 5 21 5 V11 Q21 18 12 22 Q3 18 3 11 V5 Q8 5 12 2 Z M8 12 L11 15 L16 9"),
    Back("M15 5 L8 12 L15 19"),
    External("M7 17 L18 6 M7 6 H18 V17"),
    Heart("M12 21 L3.7 12.5 C-2 5.8 6 0 12 6 C18 0 26 5.8 20.3 12.5 Z"),
    Message("M5 4 H19 Q22 4 22 7 V15 Q22 18 19 18 H10 L5 22 V18 Q2 18 2 15 V7 Q2 4 5 4 Z M7 9 H17 M7 13 H13"),
    User("M16 8 A4 4 0 1 1 8 8 A4 4 0 1 1 16 8 M4 21 C4 13 20 13 20 21"),
    Check("M3 12 L9 18 L21 5"),
}

@Composable
fun Glyph(icon: Symbol, color: Color = Shadow.colors.accent, size: Dp = 21.dp) {
    val path = remember(icon) { PathParser().parsePathString(icon.path).toPath() }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Badge(icon: Symbol) {
    Box(
        Modifier.size(38.dp).background(Shadow.colors.accent.copy(alpha = .09f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
    ) { Glyph(icon) }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier, warn: Boolean = false) {
    val color = if (warn) {
        if (Shadow.colors.canvas.luminance() > .45f) Color(0xFFAD431E) else Color(0xFFFFB38A)
    } else Shadow.colors.muted
    ShadowText(text, modifier, style = Shadow.type.caption, color = color)
}

@Composable
fun Status(store: MaskApplication, go: (Int) -> Unit) {
    val state = store.framework.status
    val enabled = store.settings.enabled
    val empty = state == Connection.SYNCED && store.framework.packages?.isEmpty() == true
    val label = when {
        !enabled -> "已暂停"
        empty -> "未选应用"
        else -> state.label
    }
    val color = when {
        !enabled -> Shadow.colors.muted
        state == Connection.SYNCED && !empty -> Shadow.colors.accent
        state == Connection.ERROR || state == Connection.UNSUPPORTED -> Color(0xFFE46C50)
        else -> Color(0xFFE0A14E)
    }
    Row(
        Modifier.shadowAction { go(4) }.heightIn(min = 48.dp).padding(start = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        ShadowText(label, style = Shadow.type.label, color = Shadow.colors.muted)
        Glyph(Symbol.Next, Shadow.colors.muted, 14.dp)
    }
}

@Composable
fun RefreshButton(store: MaskApplication, description: String) {
    val context = LocalContext.current
    ShadowIconButton(description, {
        if (store.framework.status == Connection.LOCAL) {
            Toast.makeText(context, "未连接框架。请在 LSPosed 中启用模块后重新打开 MaskGO。", Toast.LENGTH_SHORT).show()
        } else store.refresh()
    }) { Glyph(Symbol.Refresh) }
}

@Composable
fun TargetButton(store: MaskApplication, go: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.shadowAction { go(1) }.heightIn(min = 48.dp).padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Glyph(Symbol.Layers, size = 18.dp)
        ShadowText(store.selected?.let { appName(it) } ?: "默认方案", Modifier.weight(1f, false), style = Shadow.type.label, maxLines = 1)
        Glyph(Symbol.Down, Shadow.colors.muted, 14.dp)
    }
}

@Composable
fun Input(
    title: String, value: String, modifier: Modifier = Modifier,
    type: KeyboardType = KeyboardType.Text, hint: String = "", change: (String) -> Unit,
) {
    ShadowTextField(title, value,
        { if (it.length <= 100 && it.none(Char::isISOControl)) change(it) },
        modifier, placeholder = hint,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
            keyboardType = type, imeAction = ImeAction.Done,
        ),
    )
}
