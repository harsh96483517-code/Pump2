package com.pumpset.manager

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage
import io.github.neoruaa.glasmio.ui.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun rm(x: Double) = money(x)
private fun mn(x: Double) = fmtDur(x.toInt())

@Composable fun Pg(title: String, back: (() -> Unit)? = null, tab: Boolean = false, content: LazyListScope.() -> Unit) {
    GlasmioPinnedListPage(title = title, bottomPadding = if (tab) 120.dp else 32.dp, onNavigateBack = back,
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

// ───────── Home ─────────
@Composable fun HomePage(s: Store, go: Go) {
    val ctx = LocalContext.current; val c = GlasmioTheme.colors
    val t = LocalDate.now(); val td = s.stats(t, t); val mo = s.stats(t.withDayOfMonth(1), t)
    val dues = s.recs.sumOf { it.remaining }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.runStart) { while (s.runStart > 0L) { now = System.currentTimeMillis(); delay(1000) } }
    var pick by remember { mutableStateOf(s.runCust) }
    val week = (6 downTo 0).map { t.minusDays(it.toLong()) }
    val vals = week.map { s.stats(it, it).gross }
    Pg(s.shop, tab = true) {
        item { Btn("New pump job", primary = true) { go("jobForm", null) } }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label("Live pump timer")
                if (s.runStart > 0L) {
                    val el = ((now - s.runStart) / 1000).coerceAtLeast(0)
                    Text(String.format(Locale.US, "%02d:%02d:%02d", el / 3600, el % 3600 / 60, el % 60), fontSize = 44.sp, color = c.accent)
                    Txt("Customer: ${s.cust(s.runCust)?.name ?: "-"}", sec = true)
                    Btn("Stop and save", danger = true) { toast(ctx, s.stopTimer()) }
                } else {
                    CustRows(s, pick) { pick = it }
                    Btn("Start timer") {
                        if (pick.isEmpty()) toast(ctx, "Choose a customer first")
                        else { s.runCust = pick; s.runStart = System.currentTimeMillis(); s.save() }
                    }
                }
            }
        }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(Modifier.weight(1f), "Pump ran today", td.minutes.toDouble(), ::mn)
            StatTile(Modifier.weight(1f), "Today's income", td.gross, ::rm) } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(Modifier.weight(1f), "Today's oil cost", td.oil, ::rm)
            StatTile(Modifier.weight(1f), "Today's net profit", td.profit, ::rm, c.accent) } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(Modifier.weight(1f), "Total customers", s.customers.size.toDouble(), { it.toInt().toString() })
            StatTile(Modifier.weight(1f), "Total dues", dues, ::rm, c.destructive) } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(Modifier.weight(1f), "This month income", mo.gross, ::rm)
            StatTile(Modifier.weight(1f), "This month work", mo.minutes.toDouble(), ::mn) } }
        item { GlasmioCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("Income, last 7 days", 15, true); BarChart(vals, week.map { it.dayOfMonth.toString() }, c.accent) } } }
    }
}

// ───────── Customers ─────────
@Composable fun CustomersPage(s: Store, go: Go) {
    var q by remember { mutableStateOf("") }
    val shown = s.customers.filter { it.name.contains(q, true) || it.mobile.contains(q) }
    Pg("Customers", tab = true) {
        item { Field("Search by name or mobile", q) { q = it } }
        item { Btn("Add customer", primary = true) { go("custForm", null) } }
        if (shown.isEmpty()) item { Txt("No customers found", sec = true) }
        else item { GlasmioGroupedList { shown.forEachIndexed { i, c ->
            val due = s.recs.filter { it.customerId == c.id }.sumOf { it.remaining }
            GlasmioListRow(title = c.name, subtitle = "${c.village}  ${c.mobile}", detail = money(due), systemName = "person.fill",
                onClick = { go("custDetail", c.id) }, showTopSeparator = i > 0) } } }
    }
}

@Composable fun CustForm(s: Store, id: String?, back: () -> Unit) {
    val ctx = LocalContext.current; val init = id?.let { s.cust(it) }
    var n by remember { mutableStateOf(init?.name ?: "") }; var m by remember { mutableStateOf(init?.mobile ?: "") }
    var v by remember { mutableStateOf(init?.village ?: "") }; var a by remember { mutableStateOf(init?.address ?: "") }
    Pg(if (init == null) "New customer" else "Edit customer", back) {
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field("Name", n) { n = it }; Field("Mobile number", m, true) { m = it.filter { ch -> ch.isDigit() }.take(10) }
            Field("Village", v) { v = it }; Field("Address", a) { a = it }
            Btn("Save", primary = true) {
                val dup = s.customers.any { it.id != init?.id && it.mobile.isNotEmpty() && it.mobile == m }
                when {
                    n.isBlank() -> toast(ctx, "Enter a name")
                    m.isNotEmpty() && m.length != 10 -> toast(ctx, "Mobile must be 10 digits")
                    dup -> toast(ctx, "This mobile number already exists")
                    else -> {
                        val c = Customer(init?.id ?: newId(), n.trim(), m, v.trim(), a.trim())
                        val i = s.customers.indexOfFirst { it.id == c.id }
                        if (i >= 0) s.customers[i] = c else s.customers.add(0, c)
                        s.save(); back()
                    }
                }
            } } }
    }
}

@Composable fun CustDetail(s: Store, id: String, go: Go, back: () -> Unit) {
    val ctx = LocalContext.current; val c = s.cust(id)
    if (c == null) { LaunchedEffect(Unit) { back() }; return }
    val rs = s.recs.filter { it.customerId == c.id }.sortedByDescending { it.date }
    var pay by remember { mutableStateOf("") }; var del by remember { mutableStateOf(false) }
    Pg(c.name, back) {
        item { Rows("Village" to c.village.ifBlank { "-" }, "Mobile" to c.mobile.ifBlank { "-" }, "Address" to c.address.ifBlank { "-" }) }
        item { Rows("Total running time" to fmtDur(rs.sumOf { it.minutes }), "Total amount" to money(rs.sumOf { it.payable }),
            "Total paid" to money(rs.sumOf { it.paid }), "Balance due" to money(rs.sumOf { it.remaining })) }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field("Payment received (₹)", pay, true) { pay = it }
            Btn("Record payment", primary = true) {
                val got = s.receive(c.id, pay.d())
                toast(ctx, if (got > 0) "${money(got)} recorded" else "Nothing due / enter an amount"); pay = ""
            }
            Btn("Share on WhatsApp") { shareWa(ctx, customerText(s, c), c.mobile) }
            Btn("Edit customer") { go("custForm", c.id) }
            Btn("Delete customer", danger = true) { del = true } } }
        if (rs.isNotEmpty()) item { Label("History"); GlasmioGroupedList { rs.forEachIndexed { i, r ->
            GlasmioListRow(title = "${r.date}  ${fmtDur(r.minutes)}", subtitle = "Paid ${money(r.paid)}", detail = money(r.payable),
                onClick = { go("jobForm", r.id) }, showTopSeparator = i > 0) } } }
    }
    if (del) Confirm("Delete ${c.name}?", "All of this customer's jobs and bills will also be deleted.", { s.deleteCustomer(c.id); del = false; back() }, { del = false })
}

// ───────── Jobs (pump records) ─────────
@Composable fun JobsPage(s: Store, go: Go) {
    var q by remember { mutableStateOf("") }
    val shown = s.recs.filter { r -> val n = s.cust(r.customerId)?.name ?: ""; n.contains(q, true) || r.date.contains(q) || r.note.contains(q, true) }
    Pg("Pump jobs", tab = true) {
        item { Field("Search by name, date or note", q) { q = it } }
        item { Btn("New job", primary = true) { go("jobForm", null) } }
        if (shown.isEmpty()) item { Txt("No jobs recorded", sec = true) }
        else item { GlasmioGroupedList { shown.forEachIndexed { i, r ->
            GlasmioListRow(title = s.cust(r.customerId)?.name ?: "(deleted)", subtitle = "${r.date}  ${fmtTime(r.startMin)} - ${fmtTime(r.endMin)}  ${fmtDur(r.minutes)}",
                detail = money(r.remaining), systemName = "clock", onClick = { go("jobForm", r.id) }, showTopSeparator = i > 0) } } }
    }
}

@Composable fun JobForm(s: Store, id: String?, go: Go, back: () -> Unit) {
    val ctx = LocalContext.current; val init = id?.let { i -> s.recs.firstOrNull { it.id == i } }
    val newRecId = remember { newId() }
    var cust by remember { mutableStateOf(init?.customerId ?: "") }
    var date by remember { mutableStateOf(init?.date ?: LocalDate.now().toString()) }
    var st by remember { mutableIntStateOf(init?.startMin ?: 480) }; var en by remember { mutableIntStateOf(init?.endMin ?: 720) }
    var days by remember { mutableStateOf((init?.extraDays ?: 0).toString()) }
    var rate by remember { mutableStateOf(fmtN(init?.rate ?: s.defRate)) }; var fixed by remember { mutableStateOf(fmtN(init?.fixed ?: 0.0)) }
    var ded by remember { mutableStateOf(fmtN(init?.deduction ?: 0.0)) }; var paid by remember { mutableStateOf(fmtN(init?.paid ?: 0.0)) }
    var note by remember { mutableStateOf(init?.note ?: "") }; var del by remember { mutableStateOf(false) }
    val tmp = Rec(init?.id ?: newRecId, cust, date, st, en, days.toIntOrNull() ?: 0, rate.d(), fixed.d(), ded.d(), paid.d(), note, init?.billNo ?: s.nextBill)
    Pg(if (init == null) "New job" else "Edit job", back) {
        item { Label("Customer"); CustRows(s, cust) { cust = it } }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DateBtn(date) { date = it }; TimeBtn("Start", st) { st = it }; TimeBtn("Stop", en) { en = it }
            Field("Extra days (overnight is automatic)", days, true) { days = it.filter { ch -> ch.isDigit() }.take(3) }
            Field("Rate per hour (₹)", rate, true) { rate = it }; Field("Fixed charge (₹, optional)", fixed, true) { fixed = it }
            Field("Deduction: customer's oil / discount (₹)", ded, true) { ded = it }; Field("Payment received (₹)", paid, true) { paid = it }
            Field("Notes", note) { note = it } } }
        item { Rows("Running time" to fmtDur(tmp.minutes), "Service charge" to money(tmp.service), "Net payable" to money(tmp.payable), "Balance due" to money(tmp.remaining)) }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Save job", primary = true) {
                when {
                    cust.isEmpty() -> toast(ctx, "Choose a customer first")
                    tmp.minutes <= 0 -> toast(ctx, "Enter valid start and stop times")
                    tmp.rate < 0 || tmp.fixed < 0 || tmp.deduction < 0 || tmp.paid < 0 -> toast(ctx, "Amounts cannot be negative")
                    tmp.service <= 0 -> toast(ctx, "Enter a rate or a fixed charge")
                    tmp.paid > tmp.payable + 0.01 -> toast(ctx, "Payment is more than the amount payable")
                    else -> if (s.saveRec(tmp)) back() else toast(ctx, "This job is already recorded")
                }
            }
            if (init != null) { Btn("Open bill") { go("bill", init.id) }; Btn("Delete job", danger = true) { del = true } } } }
    }
    if (del && init != null) Confirm("Delete this job?", "This cannot be undone.", { s.recs.removeAll { it.id == init.id }; s.save(); del = false; back() }, { del = false })
}

// ───────── Bills ─────────
@Composable fun BillsPage(s: Store, go: Go) {
    Pg("Bills", tab = true) {
        if (s.recs.isEmpty()) item { Txt("No bills yet. Record a job first.", sec = true) }
        else item { GlasmioGroupedList { s.recs.forEachIndexed { i, r ->
            GlasmioListRow(title = "Bill #${r.billNo}  ${s.cust(r.customerId)?.name ?: "-"}", subtitle = "${r.date}  ${fmtDur(r.minutes)}",
                detail = money(r.payable), systemName = "doc.text", onClick = { go("bill", r.id) }, showTopSeparator = i > 0) } } }
    }
}

@Composable fun BillPage(s: Store, id: String, back: () -> Unit) {
    val ctx = LocalContext.current; val r = s.recs.firstOrNull { it.id == id }
    if (r == null) { LaunchedEffect(Unit) { back() }; return }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { makeBillPdf(s, r, it) } }
            .onSuccess { toast(ctx, "PDF saved") }.onFailure { toast(ctx, "Could not create PDF") }
    }
    Pg("Bill #${r.billNo}", back) {
        item { Rows(*billLines(s, r).toTypedArray()) }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Share on WhatsApp", primary = true) { shareWa(ctx, billText(s, r), s.cust(r.customerId)?.mobile ?: "") }
            Btn("Save as PDF") { pdf.launch("bill_${r.billNo}.pdf") } } }
    }
}

// ───────── More ─────────
@Composable fun MorePage(go: Go) {
    Pg("More", tab = true) {
        item { GlasmioGroupedList {
            GlasmioListRow(title = "Time calculator", systemName = "clock", onClick = { go("time", null) }, showTopSeparator = false)
            GlasmioListRow(title = "Oil & diesel expenses", systemName = "fuelpump", onClick = { go("exp", null) })
            GlasmioListRow(title = "Reports", systemName = "chart.bar", onClick = { go("reports", null) })
            GlasmioListRow(title = "Settings", systemName = "gearshape", onClick = { go("settings", null) })
        } }
    }
}

private data class Sess(val st: Int, val en: Int, val days: Int)
private val Sess.min get() = ((en - st + 1440) % 1440) + days * 1440

@Composable fun TimePage(back: () -> Unit) {
    val list = remember { mutableStateListOf(Sess(495, 765, 0)) }
    val total = list.sumOf { it.min }
    Pg("Time calculator", back) {
        item { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("Total running time"); CountText(total.toDouble(), ::mn, 30, GlasmioTheme.colors.accent)
            Txt("$total minutes. Overnight (10 PM to 4 AM) is handled automatically.", 12, sec = true) } }
        list.forEachIndexed { i, x ->
            item(key = i) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Session ${i + 1}: ${fmtDur(x.min)}")
                TimeBtn("Start", x.st) { list[i] = x.copy(st = it) }; TimeBtn("Stop", x.en) { list[i] = x.copy(en = it) }
                Field("Extra days", x.days.toString(), true) { list[i] = x.copy(days = it.toIntOrNull()?.coerceIn(0, 365) ?: 0) }
                if (list.size > 1) Btn("Remove session", danger = true) { list.removeAt(i) } } }
        }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Add session", primary = true) { list.add(Sess(480, 720, 0)) }
            Btn("Reset") { list.clear(); list.add(Sess(480, 720, 0)) } } }
    }
}

// ───────── Expenses ─────────
@Composable fun ExpensesPage(s: Store, go: Go, back: () -> Unit) {
    var del by remember { mutableStateOf<Exp?>(null) }
    val t = LocalDate.now(); val mo = s.exps.filter { LocalDate.parse(it.date).let { d -> d.year == t.year && d.month == t.month } }
    Pg("Oil & diesel", back) {
        item { Txt(if (s.perHourMode) "Mode: fixed ${money(s.perHourExp)} per hour. Purchases below are records only and are not deducted again."
            else "Mode: actual purchases (change in Settings)", 12, sec = true) }
        item { Rows("Oil bought this month" to money(mo.sumOf { it.total }), "Litres this month" to fmtN(mo.sumOf { it.litres }) + " L",
            "Other expenses this month" to money(mo.sumOf { it.other })) }
        item { Txt("Net profit = income - deductions - oil cost - other expenses", 11, sec = true) }
        item { Btn("Add purchase / expense", primary = true) { go("expForm", null) } }
        if (s.exps.isNotEmpty()) item { Label("Tap an entry to delete it"); GlasmioGroupedList { s.exps.sortedByDescending { it.date }.forEachIndexed { i, e ->
            GlasmioListRow(title = "${e.date}  ${fmtN(e.litres)} L x ${money(e.perLitre)}", subtitle = if (e.other > 0) "Other ${money(e.other)}  ${e.note}" else e.note,
                detail = money(e.total), systemName = "fuelpump", onClick = { del = e }, showTopSeparator = i > 0) } } }
    }
    del?.let { e -> Confirm("Delete this expense?", "This cannot be undone.", { s.exps.removeAll { it.id == e.id }; s.save(); del = null }, { del = null }) }
}

@Composable fun ExpForm(s: Store, back: () -> Unit) {
    val ctx = LocalContext.current
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var pl by remember { mutableStateOf("") }; var lt by remember { mutableStateOf("") }; var tot by remember { mutableStateOf("") }
    var other by remember { mutableStateOf("0") }; var note by remember { mutableStateOf("") }
    Pg("Add expense", back) {
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DateBtn(date) { date = it }
            Field("Price per litre (₹)", pl, true) { pl = it; if (it.d() > 0 && lt.d() > 0) tot = fmtN(Math.round(it.d() * lt.d() * 100) / 100.0) }
            Field("Total litres", lt, true) { lt = it; if (pl.d() > 0 && it.d() > 0) tot = fmtN(Math.round(pl.d() * it.d() * 100) / 100.0) }
            Field("Total purchase amount (₹)", tot, true) { tot = it }; Field("Other expenses (₹)", other, true) { other = it }; Field("Notes", note) { note = it }
            Btn("Save", primary = true) {
                if (tot.d() < 0 || other.d() < 0 || pl.d() < 0 || lt.d() < 0) toast(ctx, "Amounts cannot be negative")
                else if (tot.d() <= 0 && other.d() <= 0) toast(ctx, "Enter an amount")
                else { s.exps.add(0, Exp(newId(), date, pl.d(), lt.d(), tot.d(), other.d(), note)); s.save(); back() }
            } } }
    }
}

// ───────── Reports ─────────
@Composable fun ReportsPage(s: Store, back: () -> Unit) {
    val ctx = LocalContext.current; val c = GlasmioTheme.colors
    var kind by remember { mutableIntStateOf(2) }; var off by remember { mutableIntStateOf(0) }
    val (from, to) = periodRange(kind, off); val st = s.stats(from, to)
    val ranges = (6 downTo 0).map { periodRange(kind, off + it) }
    val vals = ranges.map { s.stats(it.first, it.second).gross }
    val f = if (kind == 3) DateTimeFormatter.ofPattern("yyyy") else if (kind == 2) DateTimeFormatter.ofPattern("MM/yy") else DateTimeFormatter.ofPattern("dd/MM")
    val title = if (from == to) from.toString() else "$from to $to"
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(csvText(s).toByteArray()) } }
            .onSuccess { toast(ctx, "CSV saved (opens in Excel)") }.onFailure { toast(ctx, "Could not save") }
    }
    Pg("Reports", back) {
        item { GlasmioSegmentedControl(items = listOf(0 to "Day", 1 to "Week", 2 to "Month", 3 to "Year"), selected = kind,
            onSelected = { kind = it; off = 0 }, modifier = Modifier.fillMaxWidth()) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn("Previous", Modifier.weight(1f)) { off++ }; Txt(title, 13, true, mod = Modifier.weight(1.4f)); Btn("Next", Modifier.weight(1f)) { if (off > 0) off-- } } }
        item { GlasmioCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("Income chart", 15, true); BarChart(vals, ranges.map { it.first.format(f) }, c.accent) } } }
        item { Rows("Pump running time" to fmtDur(st.minutes), "Customers served" to st.customers.toString(), "Gross income" to money(st.gross),
            "Deductions" to money(st.deduct), "Oil expense" to money(st.oil), "Other expenses" to money(st.other),
            "Payments received" to money(st.received), "Remaining dues" to money(st.dues), "Net profit" to money(st.profit)) }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Share report on WhatsApp", primary = true) { shareWa(ctx, reportText(s, title, st)) }
            Btn("Export all jobs (CSV / Excel)") { csv.launch("pumpset_records.csv") } } }
    }
}

// ───────── Settings ─────────
@Composable fun SettingsPage(s: Store, back: () -> Unit) {
    val ctx = LocalContext.current
    var confirmRestore by remember { mutableStateOf(false) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(s.toJson().toByteArray()) } }
            .onSuccess { toast(ctx, "Backup saved") }.onFailure { toast(ctx, "Backup failed") }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { s.load(ctx.contentResolver.openInputStream(uri)!!.bufferedReader().readText()); s.save() }
            .onSuccess { toast(ctx, "Data restored") }.onFailure { toast(ctx, "Not a valid backup file") }
    }
    var shop by remember { mutableStateOf(s.shop) }; var rate by remember { mutableStateOf(fmtN(s.defRate)) }; var ph by remember { mutableStateOf(fmtN(s.perHourExp)) }
    Pg("Settings", back) {
        item { Label("Appearance"); GlasmioSegmentedControl(items = listOf(0 to "System", 1 to "Light", 2 to "Dark"), selected = s.theme,
            onSelected = { s.theme = it; s.save() }, modifier = Modifier.fillMaxWidth()) }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field("App / business name", shop) { shop = it; if (it.isNotBlank()) { s.shop = it; s.save() } }
            Field("Default rate per hour (₹)", rate, true) { rate = it; s.defRate = it.d(); s.save() } } }
        item { Label("Oil cost method"); GlasmioGroupedList {
            GlasmioListRow(title = "Fixed oil cost per hour", subtitle = "Off: use real purchases. Only one method is applied, so nothing is deducted twice.",
                trailing = { GlasmioSwitch(checked = s.perHourMode, onCheckedChange = { s.perHourMode = it; s.save() }) }, showTopSeparator = false) } }
        if (s.perHourMode) item { Field("Oil cost per hour (₹)", ph, true) { ph = it; s.perHourExp = it.d(); s.save() } }
        item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt("Your data is saved on this phone automatically. You can also keep a backup file.", 12, sec = true)
            Btn("Create backup", primary = true) { backup.launch("pumpset_backup.json") }
            Btn("Restore from backup") { confirmRestore = true } } }
    }
    if (confirmRestore) GlasmioAlertDialog(onDismissRequest = { confirmRestore = false }, title = "Restore backup?",
        message = "Current data will be replaced by the backup file.", buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", { confirmRestore = false }, GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("Restore", { confirmRestore = false; restore.launch(arrayOf("*/*")) }, GlasmioAlertButtonRole.Destructive)))
}
