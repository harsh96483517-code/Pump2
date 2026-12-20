package com.pumpset.manager

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import java.time.LocalDate

val TABS = listOf("🏠" to "होम", "⏱️" to "समय", "👥" to "ग्राहक", "🚜" to "काम", "⛽" to "खर्च", "🧾" to "बिल", "📊" to "रिपोर्ट", "⚙️" to "सेटिंग")

@Composable fun AppBg(content: @Composable BoxScope.() -> Unit) {
    val c = GlasmioTheme.colors
    val p = rememberInfiniteTransition(label = "bg").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "p")
    val cols = if (c.isDark) listOf(Color(0xFF07101F), Color(0xFF0F2A52), Color(0xFF0B3B3A)) else listOf(Color(0xFFEAF2FF), Color(0xFFD6E9FF), Color(0xFFDDF6EC))
    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(Brush.linearGradient(cols, start = Offset(0f, 0f), end = Offset(size.width * (0.7f + 0.8f * p.value), size.height)))
    }, content = content)
}

@Composable fun GCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = GlasmioTheme.colors
    val sh = RoundedCornerShape(22.dp)
    var m = modifier.fillMaxWidth().clip(sh).background(if (c.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.66f)).border(1.dp, c.subtleStroke, sh)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable fun T(t: String, sz: Int = 14, b: Boolean = false, sec: Boolean = false, col: Color? = null, mod: Modifier = Modifier) {
    val c = GlasmioTheme.colors
    Text(t, modifier = mod, fontSize = sz.sp, fontWeight = if (b) FontWeight.Bold else FontWeight.Normal, color = col ?: if (sec) c.secondaryContent else c.content)
}

@Composable fun KV(k: String, v: String, bold: Boolean = false, col: Color? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        T(k, sec = !bold, b = bold); T(v, b = bold, col = col)
    }
}

@Composable fun GButton(text: String, modifier: Modifier = Modifier, danger: Boolean = false, filled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.45f), label = "btn")
    val c = GlasmioTheme.colors
    val tone = if (danger) c.destructive else c.accent
    val sh = RoundedCornerShape(16.dp)
    Box(modifier.graphicsLayer { scaleX = sc; scaleY = sc }.clip(sh).background(if (filled) tone else Color.Transparent)
        .border(if (filled) 0.dp else 1.dp, tone, sh).clickable(interactionSource = src, indication = null, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (filled) Color.White else tone, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable fun Fab(mod: Modifier, onClick: () -> Unit) {
    val sc by rememberInfiniteTransition(label = "f").animateFloat(1f, 1.08f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "fs")
    Box(mod.size(60.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(GlasmioTheme.colors.accent).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text("＋", fontSize = 28.sp, color = Color.White)
    }
}

@Composable fun F(label: String, value: String, mod: Modifier = Modifier.fillMaxWidth(), num: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, modifier = mod, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (num) KeyboardType.Decimal else KeyboardType.Text), shape = RoundedCornerShape(14.dp))
}

@Composable fun CountText(v: Double, fmt: (Double) -> String, sz: Int = 22, col: Color? = null) {
    val a by animateFloatAsState(v.toFloat(), tween(900), label = "cnt")
    T(fmt(a.toDouble()), sz, true, col = col)
}

@Composable fun StatCard(mod: Modifier, icon: String, title: String, v: Double, fmt: (Double) -> String, col: Color? = null) {
    GCard(mod) { Text(icon, fontSize = 22.sp); T(title, 12, sec = true); CountText(v, fmt, 20, col) }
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
        Row(Modifier.fillMaxWidth()) { labels.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { T(it, 10, sec = true) } } }
    }
}

@Composable fun Page(title: String, content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { T(title, 26, true) }
        content()
    }
}

@Composable fun Confirm(msg: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(onDismissRequest = onNo, title = { Text("पक्का?") }, text = { Text(msg) },
        confirmButton = { GButton("हाँ, हटाएं", danger = true) { onYes() } }, dismissButton = { GButton("नहीं", filled = false) { onNo() } })
}

@Composable fun TimeBtn(label: String, min: Int, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    GButton("$label: ${fmtTime(min)}", filled = false) { TimePickerDialog(ctx, { _, h, m -> onPick(h * 60 + m) }, min / 60, min % 60, false).show() }
}

@Composable fun DateBtn(date: String, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    GButton("📅 $date", filled = false) {
        val d = LocalDate.parse(date)
        DatePickerDialog(ctx, { _, y, m, dd -> onPick(LocalDate.of(y, m + 1, dd).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
}

@Composable fun CustPick(s: Store, sel: String, onSel: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        GButton((s.cust(sel)?.name ?: "ग्राहक चुनें") + " ▾", filled = false) { open = true }
        DropdownMenu(open, { open = false }) {
            if (s.customers.isEmpty()) DropdownMenuItem(text = { Text("पहले ग्राहक जोड़ें") }, onClick = { open = false })
            s.customers.forEach { c -> DropdownMenuItem(text = { Text(c.name + " • " + c.village) }, onClick = { onSel(c.id); open = false }) }
        }
    }
}

@Composable fun NavBar(sel: Int, onSel: (Int) -> Unit) {
    val c = GlasmioTheme.colors
    val sh = RoundedCornerShape(26.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).clip(sh)
        .background(if (c.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.78f)).border(1.dp, c.subtleStroke, sh).padding(4.dp)) {
        TABS.forEachIndexed { i, (ic, lb) ->
            val on = i == sel
            val sc by animateFloatAsState(if (on) 1.15f else 1f, spring(dampingRatio = 0.45f), label = "n")
            val bg by animateColorAsState(if (on) c.accent.copy(alpha = 0.18f) else Color.Transparent, label = "nb")
            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(bg).clickable { onSel(i) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ic, fontSize = 18.sp, modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc })
                Text(lb, fontSize = 9.sp, maxLines = 1, color = if (on) c.accent else c.secondaryContent, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
