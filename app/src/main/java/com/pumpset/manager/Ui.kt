package com.pumpset.manager

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.*
import java.time.LocalDate

typealias Go = (String, String?) -> Unit

@Composable fun Txt(t: String, sz: Int = 14, bold: Boolean = false, sec: Boolean = false, col: Color? = null, mod: Modifier = Modifier) {
    val c = GlasmioTheme.colors
    Text(t, modifier = mod, fontSize = sz.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = col ?: if (sec) c.secondaryContent else c.content)
}

@Composable fun Label(t: String) = Txt(t, 13, sec = true, mod = Modifier.padding(start = 4.dp, top = 4.dp))

/** Key/value rows inside one Glasmio grouped list. */
@Composable fun Rows(vararg rows: Pair<String, String>) {
    GlasmioGroupedList {
        rows.forEachIndexed { i, (k, v) -> GlasmioListRow(title = k, detail = v, showTopSeparator = i > 0) }
    }
}

@Composable fun Btn(text: String, modifier: Modifier = Modifier.fillMaxWidth(), primary: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    GlasmioButton(onClick = onClick, modifier = modifier, destructive = danger,
        emphasis = if (primary) GlassEmphasis.Prominent else GlassEmphasis.Regular) { Text(text) }
}

@Composable fun Field(label: String, value: String, num: Boolean = false, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(label)
        GlasmioTextField(value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(), placeholder = label,
            keyboardOptions = KeyboardOptions(keyboardType = if (num) KeyboardType.Decimal else KeyboardType.Text))
    }
}

@Composable fun CountText(v: Double, fmt: (Double) -> String, sz: Int = 22, col: Color? = null) {
    val a by animateFloatAsState(v.toFloat(), tween(900), label = "count")
    Txt(fmt(a.toDouble()), sz, true, col = col)
}

@Composable fun StatTile(mod: Modifier, title: String, v: Double, fmt: (Double) -> String, col: Color? = null) {
    GlasmioCard(mod) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Txt(title, 12, sec = true); CountText(v, fmt, 20, col) } }
}

@Composable fun BarChart(values: List<Double>, labels: List<String>, color: Color) {
    val anim = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { anim.animateTo(1f, tween(800)) }
    Column {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val mx = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0); val w = size.width / values.size.coerceAtLeast(1)
            values.forEachIndexed { i, v ->
                val h = (size.height * (v.coerceAtLeast(0.0) / mx) * anim.value).toFloat()
                drawRoundRect(color, Offset(i * w + w * 0.2f, size.height - h), Size(w * 0.6f, h), CornerRadius(10f, 10f))
            }
        }
        Row(Modifier.fillMaxWidth()) { labels.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Txt(it, 10, sec = true) } } }
    }
}

@Composable fun Confirm(title: String, message: String, onYes: () -> Unit, onNo: () -> Unit) {
    GlasmioAlertDialog(onDismissRequest = onNo, title = title, message = message, buttons = listOf(
        GlasmioAlertButtonSpec("Cancel", onNo, GlasmioAlertButtonRole.Cancel),
        GlasmioAlertButtonSpec("Delete", onYes, GlasmioAlertButtonRole.Destructive)))
}

@Composable fun TimeBtn(label: String, min: Int, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    Btn("$label: ${fmtTime(min)}", Modifier.fillMaxWidth()) { TimePickerDialog(ctx, { _, h, m -> onPick(h * 60 + m) }, min / 60, min % 60, false).show() }
}

@Composable fun DateBtn(date: String, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    Btn("Date: $date") {
        val d = LocalDate.parse(date)
        DatePickerDialog(ctx, { _, y, m, dd -> onPick(LocalDate.of(y, m + 1, dd).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
}

/** Customer chooser as Glasmio list rows with a check mark on the selection. */
@Composable fun CustRows(s: Store, sel: String, onSel: (String) -> Unit) {
    if (s.customers.isEmpty()) { Txt("Add a customer first (Customers tab).", sec = true); return }
    GlasmioGroupedList {
        s.customers.forEachIndexed { i, c ->
            val tr: (@Composable () -> Unit)? = if (c.id == sel) { { SfIcon("checkmark", null) } } else null
            GlasmioListRow(title = c.name, subtitle = c.village, onClick = { onSel(c.id) }, trailing = tr, showDisclosure = false, showTopSeparator = i > 0)
        }
    }
}
