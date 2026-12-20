package com.pumpset.manager

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RS = Arrangement.spacedBy(12.dp)
private fun rm(x: Double) = money(x)
private fun mn(x: Double) = fmtDur(x.toInt())

// ───────────── होम ─────────────
@Composable fun Home(s: Store) {
    val ctx = LocalContext.current; val c = GlasmioTheme.colors
    val t = LocalDate.now(); val td = s.stats(t, t); val mo = s.stats(t.withDayOfMonth(1), t)
    val dues = s.recs.sumOf { it.remaining }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.runStart) { while (s.runStart > 0L) { now = System.currentTimeMillis(); delay(1000) } }
    var pick by remember { mutableStateOf(s.runCust) }
    var showNew by remember { mutableStateOf(false) }
    val week = (6 downTo 0).map { t.minusDays(it.toLong()) }
    val vals = week.map { s.stats(it, it).gross }
    Box(Modifier.fillMaxSize()) {
        Page("🌾 ${s.shop}") {
            item {
                GCard {
                    T("⏱️ लाइव पंप टाइमर", 16, true)
                    if (s.runStart > 0L) {
                        val el = ((now - s.runStart) / 1000).coerceAtLeast(0)
                        Text(String.format(Locale.US, "%02d:%02d:%02d", el / 3600, el % 3600 / 60, el % 60), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = c.accent)
                        T("ग्राहक: ${s.cust(s.runCust)?.name ?: "-"}", sec = true)
                        GButton("⏹ रोकें और सेव करें", danger = true) { toast(ctx, s.stopTimer()) }
                    } else {
                        CustPick(s, pick) { pick = it }
                        GButton("▶ शुरू करें") {
                            if (pick.isEmpty()) toast(ctx, "पहले ग्राहक चुनें")
                            else { s.runCust = pick; s.runStart = System.currentTimeMillis(); s.save() }
                        }
                    }
                }
            }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = RS) {
                StatCard(Modifier.weight(1f), "⌛", "आज पंप चला", td.minutes.toDouble(), ::mn)
                StatCard(Modifier.weight(1f), "💰", "आज की कमाई", td.gross, ::rm) } }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = RS) {
                StatCard(Modifier.weight(1f), "⛽", "आज तेल खर्च", td.oil, ::rm)
                StatCard(Modifier.weight(1f), "✅", "आज का मुनाफा", td.profit, ::rm, c.accent) } }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = RS) {
                StatCard(Modifier.weight(1f), "👥", "कुल ग्राहक", s.customers.size.toDouble(), { it.toInt().toString() })
                StatCard(Modifier.weight(1f), "⚠️", "कुल बकाया", dues, ::rm, c.destructive) } }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = RS) {
                StatCard(Modifier.weight(1f), "📅", "इस माह कमाई", mo.gross, ::rm)
                StatCard(Modifier.weight(1f), "🚜", "इस माह काम", mo.minutes.toDouble(), ::mn) } }
            item { GCard { T("पिछले 7 दिन की कमाई", 15, true); BarChart(vals, week.map { it.dayOfMonth.toString() }, c.accent) } }
            item { Spacer(Modifier.height(72.dp)) }
        }
        Fab(Modifier.align(Alignment.BottomEnd).padding(20.dp)) { showNew = true }
    }
    if (showNew) RecDialog(s, null, "") { showNew = false }
}

// ───────────── समय कैलकुलेटर ─────────────
private data class Sess(val st: Int, val en: Int, val days: Int)
private val Sess.min get() = ((en - st + 1440) % 1440) + days * 1440

@Composable fun TimeCalc() {
    val list = remember { mutableStateListOf(Sess(495, 765, 0)) }
    val total = list.sumOf { it.min }
    Page("⏱️ समय कैलकुलेटर") {
        item { GCard { T("कुल चला", 13, sec = true); CountText(total.toDouble(), ::mn, 28, GlasmioTheme.colors.accent)
            T("= ${total} मिनट • रात पार (जैसे 10 PM → 4 AM) भी सही गिनता है", 11, sec = true) } }
        items(list.size) { i ->
            val x = list[i]
            GCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeBtn("शुरू", x.st) { list[i] = x.copy(st = it) }
                    TimeBtn("बंद", x.en) { list[i] = x.copy(en = it) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    F("अतिरिक्त दिन", x.days.toString(), Modifier.weight(1f), true) { list[i] = x.copy(days = it.toIntOrNull()?.coerceIn(0, 365) ?: 0) }
                    GButton("🗑", danger = true, filled = false) { if (list.size > 1) list.removeAt(i) }
                }
                T("नतीजा: ${fmtDur(x.min)}", 16, true)
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GButton("＋ सत्र जोड़ें") { list.add(Sess(480, 720, 0)) }
            GButton("↺ रीसेट", filled = false) { list.clear(); list.add(Sess(480, 720, 0)) } } }
    }
}

// ───────────── ग्राहक ─────────────
@Composable fun Customers(s: Store) {
    var q by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf<Customer?>(null) }
    var adding by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Customer?>(null) }
    var del by remember { mutableStateOf<Customer?>(null) }
    val shown = s.customers.filter { it.name.contains(q, true) || it.mobile.contains(q) }
    Page("👥 ग्राहक") {
        item { F("🔍 नाम या मोबाइल से खोजें", q) { q = it } }
        item { GButton("＋ नया ग्राहक") { adding = true } }
        if (shown.isEmpty()) item { T("कोई ग्राहक नहीं मिला", sec = true) }
        items(shown, key = { it.id }) { c ->
            val rs = s.recs.filter { it.customerId == c.id }
            GCard(onClick = { detail = c }) {
                T(c.name, 17, true); T("📍 ${c.village}  📞 ${c.mobile}", sec = true)
                KV("कुल समय", fmtDur(rs.sumOf { it.minutes })); KV("कुल रकम", rm(rs.sumOf { it.payable }))
                KV("बाकी", rm(rs.sumOf { it.remaining }), true, if (rs.sumOf { it.remaining } > 0.01) GlasmioTheme.colors.destructive else null)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("✏️ बदलें", filled = false) { edit = c }; GButton("🗑 हटाएं", danger = true, filled = false) { del = c }
                }
            }
        }
    }
    if (adding) CustDialog(s, null) { adding = false }
    edit?.let { CustDialog(s, it) { edit = null } }
    detail?.let { c -> CustDetail(s, c) { detail = null } }
    del?.let { c -> Confirm("${c.name} और उसके सारे काम/बिल हट जाएंगे।", { s.deleteCustomer(c.id); del = null }, { del = null }) }
}

@Composable fun CustDialog(s: Store, init: Customer?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var n by remember { mutableStateOf(init?.name ?: "") }; var m by remember { mutableStateOf(init?.mobile ?: "") }
    var v by remember { mutableStateOf(init?.village ?: "") }; var a by remember { mutableStateOf(init?.address ?: "") }
    AlertDialog(onDismissRequest = onClose, title = { Text(if (init == null) "नया ग्राहक" else "ग्राहक बदलें") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            F("नाम", n) { n = it }; F("मोबाइल नंबर", m, num = true) { m = it.filter { ch -> ch.isDigit() }.take(10) }
            F("गाँव", v) { v = it }; F("पता", a) { a = it } } },
        confirmButton = { GButton("सहेजें") {
            val dup = s.customers.any { it.id != init?.id && it.mobile.isNotEmpty() && it.mobile == m }
            when {
                n.isBlank() -> toast(ctx, "नाम डालें")
                m.isNotEmpty() && m.length != 10 -> toast(ctx, "मोबाइल 10 अंक का हो")
                dup -> toast(ctx, "यह मोबाइल पहले से दर्ज है")
                else -> {
                    val c = Customer(init?.id ?: newId(), n.trim(), m, v.trim(), a.trim())
                    val i = s.customers.indexOfFirst { it.id == c.id }
                    if (i >= 0) s.customers[i] = c else s.customers.add(0, c)
                    s.save(); onClose()
                }
            } } },
        dismissButton = { GButton("रद्द", filled = false) { onClose() } })
}

@Composable fun CustDetail(s: Store, c: Customer, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val rs = s.recs.filter { it.customerId == c.id }.sortedByDescending { it.date }
    var pay by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text(c.name) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            T("📍 ${c.village}  📞 ${c.mobile}", sec = true); if (c.address.isNotBlank()) T(c.address, sec = true)
            KV("कुल समय", fmtDur(rs.sumOf { it.minutes })); KV("कुल रकम", rm(rs.sumOf { it.payable }))
            KV("कुल जमा", rm(rs.sumOf { it.paid })); KV("बाकी", rm(rs.sumOf { it.remaining }), true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                F("भुगतान मिला (₹)", pay, Modifier.weight(1f), true) { pay = it }
                GButton("जमा") { val got = s.receive(c.id, pay.d()); toast(ctx, if (got > 0) "${rm(got)} जमा हुए" else "कोई बकाया नहीं / रकम डालें"); pay = "" }
            }
            T("पूरा इतिहास", 15, true)
            rs.forEach { r -> T("${r.date} • ${fmtDur(r.minutes)} • ${rm(r.payable)} • जमा ${rm(r.paid)}", 12, sec = true) }
        } },
        confirmButton = { GButton("📲 WhatsApp") { shareWa(ctx, customerText(s, c), c.mobile) } },
        dismissButton = { GButton("बंद", filled = false) { onClose() } })
}

// ───────────── पंप रिकॉर्ड ─────────────
@Composable fun Records(s: Store) {
    var q by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf<Rec?>(null) }; var adding by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Rec?>(null) }
    val shown = s.recs.filter { r -> val n = s.cust(r.customerId)?.name ?: ""; n.contains(q, true) || r.date.contains(q) || r.note.contains(q, true) }
    Page("🚜 पंप रिकॉर्ड") {
        item { F("🔍 नाम / तारीख / नोट से खोजें", q) { q = it } }
        item { GButton("＋ नया काम") { adding = true } }
        items(shown, key = { it.id }) { r ->
            GCard {
                T(s.cust(r.customerId)?.name ?: "(हटाया गया)", 16, true)
                T("${r.date} • ${fmtTime(r.startMin)} → ${fmtTime(r.endMin)} • ${fmtDur(r.minutes)}", sec = true)
                KV("देय", rm(r.payable)); KV("जमा", rm(r.paid)); KV("बाकी", rm(r.remaining), true, if (r.remaining > 0.01) GlasmioTheme.colors.destructive else null)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("✏️ बदलें", filled = false) { edit = r }; GButton("🗑 हटाएं", danger = true, filled = false) { del = r }
                }
            }
        }
    }
    if (adding) RecDialog(s, null, "") { adding = false }
    edit?.let { RecDialog(s, it, "") { edit = null } }
    del?.let { r -> Confirm("यह काम हमेशा के लिए हट जाएगा।", { s.recs.removeAll { it.id == r.id }; s.save(); del = null }, { del = null }) }
}

@Composable fun RecDialog(s: Store, init: Rec?, preCust: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var cust by remember { mutableStateOf(init?.customerId ?: preCust) }
    var date by remember { mutableStateOf(init?.date ?: LocalDate.now().toString()) }
    var st by remember { mutableIntStateOf(init?.startMin ?: 480) }; var en by remember { mutableIntStateOf(init?.endMin ?: 720) }
    var days by remember { mutableStateOf((init?.extraDays ?: 0).toString()) }
    var rate by remember { mutableStateOf(fmtN(init?.rate ?: s.defRate)) }; var fixed by remember { mutableStateOf(fmtN(init?.fixed ?: 0.0)) }
    var ded by remember { mutableStateOf(fmtN(init?.deduction ?: 0.0)) }; var paid by remember { mutableStateOf(fmtN(init?.paid ?: 0.0)) }
    var note by remember { mutableStateOf(init?.note ?: "") }
    val tmp = Rec(init?.id ?: newId(), cust, date, st, en, days.toIntOrNull() ?: 0, rate.d(), fixed.d(), ded.d(), paid.d(), note, init?.billNo ?: s.nextBill)
    AlertDialog(onDismissRequest = onClose, title = { Text(if (init == null) "नया काम" else "काम बदलें") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CustPick(s, cust) { cust = it }; DateBtn(date) { date = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TimeBtn("शुरू", st) { st = it }; TimeBtn("बंद", en) { en = it } }
            F("अतिरिक्त दिन (रात पार हो तो अपने आप)", days, num = true) { days = it.filter { ch -> ch.isDigit() }.take(3) }
            F("दर प्रति घंटा (₹)", rate, num = true) { rate = it }; F("तय शुल्क (₹, चाहें तो)", fixed, num = true) { fixed = it }
            F("कटौती: ग्राहक का तेल/छूट (₹)", ded, num = true) { ded = it }; F("जमा राशि (₹)", paid, num = true) { paid = it }
            F("नोट", note) { note = it }
            KV("कुल समय", fmtDur(tmp.minutes)); KV("सेवा शुल्क", rm(tmp.service)); KV("देय राशि", rm(tmp.payable), true); KV("बाकी", rm(tmp.remaining), true)
        } },
        confirmButton = { GButton("सहेजें") {
            when {
                cust.isEmpty() -> toast(ctx, "पहले ग्राहक चुनें")
                tmp.minutes <= 0 -> toast(ctx, "शुरू/बंद समय सही डालें")
                tmp.rate < 0 || tmp.fixed < 0 || tmp.deduction < 0 || tmp.paid < 0 -> toast(ctx, "राशि माइनस नहीं हो सकती")
                tmp.service <= 0 -> toast(ctx, "दर या तय शुल्क डालें")
                tmp.paid > tmp.payable + 0.01 -> toast(ctx, "जमा राशि देय से ज़्यादा है")
                else -> if (s.saveRec(tmp)) onClose() else toast(ctx, "यही काम पहले से दर्ज है")
            } } },
        dismissButton = { GButton("रद्द", filled = false) { onClose() } })
}

// ───────────── खर्च ─────────────
@Composable fun Expenses(s: Store) {
    var adding by remember { mutableStateOf(false) }; var del by remember { mutableStateOf<Exp?>(null) }
    val t = LocalDate.now(); val mo = s.exps.filter { LocalDate.parse(it.date).let { d -> d.year == t.year && d.month == t.month } }
    Page("⛽ तेल / डीज़ल खर्च") {
        item { GCard {
            T(if (s.perHourMode) "मोड: प्रति घंटा खर्च (${rm(s.perHourExp)}/घंटा) — खरीद सिर्फ रिकॉर्ड है, दोबारा नहीं कटेगी" else "मोड: असली खरीद का खर्च (सेटिंग में बदलें)", 12, sec = true)
            KV("इस माह तेल खरीद", rm(mo.sumOf { it.total })); KV("इस माह लीटर", fmtN(mo.sumOf { it.litres }) + " L"); KV("इस माह अन्य खर्च", rm(mo.sumOf { it.other }))
            T("शुद्ध मुनाफा = कमाई − कटौती − तेल खर्च − अन्य खर्च", 11, sec = true)
        } }
        item { GButton("＋ नई खरीद / खर्च") { adding = true } }
        items(s.exps.sortedByDescending { it.date }, key = { it.id }) { e ->
            GCard {
                T("${e.date} • ${fmtN(e.litres)} L × ${rm(e.perLitre)}", 15, true)
                KV("तेल खरीद", rm(e.total)); if (e.other > 0) KV("अन्य खर्च", rm(e.other)); if (e.note.isNotBlank()) T(e.note, 12, sec = true)
                GButton("🗑 हटाएं", danger = true, filled = false) { del = e }
            }
        }
    }
    if (adding) ExpDialog(s) { adding = false }
    del?.let { e -> Confirm("यह खर्च हट जाएगा।", { s.exps.removeAll { it.id == e.id }; s.save(); del = null }, { del = null }) }
}

@Composable fun ExpDialog(s: Store, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var pl by remember { mutableStateOf("") }; var lt by remember { mutableStateOf("") }; var tot by remember { mutableStateOf("") }
    var other by remember { mutableStateOf("0") }; var note by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("तेल / खर्च जोड़ें") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DateBtn(date) { date = it }
            F("भाव प्रति लीटर (₹)", pl, num = true) { pl = it; if (it.d() > 0 && lt.d() > 0) tot = fmtN(Math.round(it.d() * lt.d() * 100) / 100.0) }
            F("कुल लीटर", lt, num = true) { lt = it; if (pl.d() > 0 && it.d() > 0) tot = fmtN(Math.round(pl.d() * it.d() * 100) / 100.0) }
            F("कुल खरीद रकम (₹)", tot, num = true) { tot = it }; F("अन्य खर्च (₹)", other, num = true) { other = it }; F("नोट", note) { note = it }
        } },
        confirmButton = { GButton("सहेजें") {
            if (tot.d() < 0 || other.d() < 0 || pl.d() < 0 || lt.d() < 0) toast(ctx, "राशि माइनस नहीं हो सकती")
            else if (tot.d() <= 0 && other.d() <= 0) toast(ctx, "रकम डालें")
            else { s.exps.add(0, Exp(newId(), date, pl.d(), lt.d(), tot.d(), other.d(), note)); s.save(); onClose() } } },
        dismissButton = { GButton("रद्द", filled = false) { onClose() } })
}

// ───────────── बिल ─────────────
@Composable fun Bills(s: Store) {
    var sel by remember { mutableStateOf<Rec?>(null) }
    Page("🧾 बिल") {
        if (s.recs.isEmpty()) item { T("अभी कोई काम दर्ज नहीं है", sec = true) }
        items(s.recs, key = { it.id }) { r ->
            GCard(onClick = { sel = r }) {
                T("बिल #${r.billNo} • ${s.cust(r.customerId)?.name ?: "-"}", 16, true)
                T("${r.date} • ${fmtDur(r.minutes)}", sec = true)
                KV("देय", rm(r.payable)); KV("बाकी", rm(r.remaining), true)
            }
        }
    }
    sel?.let { r -> s.recs.firstOrNull { it.id == r.id }?.let { cur -> BillDialog(s, cur) { sel = null } } }
}

@Composable fun BillDialog(s: Store, r: Rec, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { makeBillPdf(s, r, it) } }
            .onSuccess { toast(ctx, "PDF सेव हो गया") }.onFailure { toast(ctx, "PDF नहीं बन पाया") }
    }
    AlertDialog(onDismissRequest = onClose, title = { Text("🧾 ${s.shop}") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            billLines(s, r).forEach { (k, v) -> KV(k, v, k == "देय राशि" || k == "बकाया") } } },
        confirmButton = { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GButton("📲 WhatsApp") { shareWa(ctx, billText(s, r), s.cust(r.customerId)?.mobile ?: "") }
            GButton("📄 PDF", filled = false) { pdf.launch("bill_${r.billNo}.pdf") } } },
        dismissButton = { GButton("बंद", filled = false) { onClose() } })
}

// ───────────── रिपोर्ट ─────────────
@Composable fun Reports(s: Store) {
    val ctx = LocalContext.current; val c = GlasmioTheme.colors
    var kind by remember { mutableIntStateOf(2) }; var off by remember { mutableIntStateOf(0) }
    val (from, to) = periodRange(kind, off); val st = s.stats(from, to)
    val ranges = (6 downTo 0).map { periodRange(kind, off + it) }
    val vals = ranges.map { s.stats(it.first, it.second).gross }
    val f = if (kind == 3) DateTimeFormatter.ofPattern("yyyy") else if (kind == 2) DateTimeFormatter.ofPattern("MM/yy") else DateTimeFormatter.ofPattern("dd/MM")
    val title = if (from == to) from.toString() else "$from से $to"
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(csvText(s).toByteArray()) } }
            .onSuccess { toast(ctx, "CSV सेव हो गई (Excel में खुलेगी)") }.onFailure { toast(ctx, "सेव नहीं हुआ") }
    }
    Page("📊 रिपोर्ट") {
        item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("दिन", "सप्ताह", "माह", "साल").forEachIndexed { i, n -> GButton(n, filled = kind == i) { kind = i; off = 0 } } } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GButton("◀", filled = false) { off++ }; T(title, 14, true); GButton("▶", filled = false) { if (off > 0) off-- } } }
        item { GCard { T("कमाई का चार्ट", 15, true); BarChart(vals, ranges.map { it.first.format(f) }, c.accent) } }
        item { GCard {
            KV("पंप चला", fmtDur(st.minutes)); KV("ग्राहक सेवित", st.customers.toString()); KV("कुल कमाई", rm(st.gross))
            KV("कटौती", rm(st.deduct)); KV("तेल खर्च", rm(st.oil)); KV("अन्य खर्च", rm(st.other)); KV("मिला भुगतान", rm(st.received))
            KV("बकाया", rm(st.dues), col = c.destructive); KV("शुद्ध मुनाफा", rm(st.profit), true, c.accent)
        } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GButton("📲 रिपोर्ट शेयर") { shareWa(ctx, reportText(s, title, st)) }
            GButton("📑 CSV", filled = false) { csv.launch("pumpset_records.csv") } } }
    }
}

// ───────────── सेटिंग ─────────────
@Composable fun SettingsScreen(s: Store) {
    val ctx = LocalContext.current
    var confirmRestore by remember { mutableStateOf(false) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(s.toJson().toByteArray()) } }
            .onSuccess { toast(ctx, "बैकअप सेव हो गया") }.onFailure { toast(ctx, "बैकअप नहीं बना") }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { s.load(ctx.contentResolver.openInputStream(uri)!!.bufferedReader().readText()); s.save() }
            .onSuccess { toast(ctx, "डेटा वापस आ गया") }.onFailure { toast(ctx, "फ़ाइल सही नहीं है") }
    }
    var shop by remember { mutableStateOf(s.shop) }; var rate by remember { mutableStateOf(fmtN(s.defRate)) }; var ph by remember { mutableStateOf(fmtN(s.perHourExp)) }
    Page("⚙️ सेटिंग") {
        item { GCard { T("थीम", 15, true); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("सिस्टम", "लाइट", "डार्क").forEachIndexed { i, n -> GButton(n, filled = s.theme == i) { s.theme = i; s.save() } } } } }
        item { GCard { T("दुकान / ऐप का नाम", 15, true); F("नाम", shop) { shop = it; if (it.isNotBlank()) { s.shop = it; s.save() } }
            F("डिफ़ॉल्ट दर प्रति घंटा (₹)", rate, num = true) { rate = it; s.defRate = it.d(); s.save() } } }
        item { GCard { T("तेल खर्च कैसे जोड़ें", 15, true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                T("प्रति घंटा तय खर्च (वरना असली खरीद)", 13); Switch(s.perHourMode, { s.perHourMode = it; s.save() }) }
            if (s.perHourMode) F("तेल खर्च प्रति घंटा (₹)", ph, num = true) { ph = it; s.perHourExp = it.d(); s.save() }
            T("एक समय पर सिर्फ एक तरीका लगता है, इसलिए खर्च दोबारा नहीं कटता।", 11, sec = true) } }
        item { GCard { T("बैकअप और रीस्टोर", 15, true); T("डेटा फोन में अपने आप सुरक्षित रहता है। अलग फ़ाइल में बैकअप भी ले सकते हैं।", 12, sec = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("💾 बैकअप") { backup.launch("pumpset_backup.json") }; GButton("♻️ रीस्टोर", filled = false) { confirmRestore = true } } } }
    }
    if (confirmRestore) AlertDialog(onDismissRequest = { confirmRestore = false }, title = { Text("रीस्टोर करें?") }, text = { Text("अभी का सारा डेटा बैकअप वाले डेटा से बदल जाएगा।") },
        confirmButton = { GButton("हाँ, रीस्टोर", danger = true) { confirmRestore = false; restore.launch(arrayOf("*/*")) } },
        dismissButton = { GButton("नहीं", filled = false) { confirmRestore = false } })
}
