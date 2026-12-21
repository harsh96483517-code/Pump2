package com.pumpset.manager

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import java.io.OutputStream
import java.time.LocalDate
import java.util.Locale

fun String.d(): Double = trim().toDoubleOrNull() ?: 0.0
fun fmtN(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else v.toString()
fun toast(c: Context, m: String) = Toast.makeText(c, m, Toast.LENGTH_SHORT).show()

fun fmtDur(m: Int): String {
    val h = m / 60; val mm = m % 60
    return when { h > 0 && mm > 0 -> "${h}h ${mm}m"; h > 0 -> "${h}h"; else -> "${mm}m" }
}

fun money(v: Double): String {
    val r = Math.round(v * 100) / 100.0
    return if (r == Math.floor(r)) "₹${r.toLong()}" else "₹" + String.format(Locale.US, "%.2f", r)
}

fun fmtTime(min: Int): String {
    val m = ((min % 1440) + 1440) % 1440; val h = m / 60
    return String.format(Locale.US, "%02d:%02d %s", if (h % 12 == 0) 12 else h % 12, m % 60, if (h < 12) "AM" else "PM")
}

fun billLines(s: Store, r: Rec): List<Pair<String, String>> {
    val c = s.cust(r.customerId)
    val l = mutableListOf(
        "Bill no." to "#${r.billNo}", "Customer" to (c?.name ?: "-"), "Village" to (c?.village ?: "-"), "Date" to r.date,
        "Start" to fmtTime(r.startMin),
        "Stop" to (fmtTime(r.endMin) + if (r.extraDays > 0) " (+${r.extraDays} d)" else ""),
        "Total running time" to fmtDur(r.minutes), "Rate per hour" to money(r.rate),
    )
    if (r.fixed > 0) l.add("Fixed charge" to money(r.fixed))
    l.add("Service charges" to money(r.service))
    if (r.deduction > 0) l.add("Oil / other deduction" to "- " + money(r.deduction))
    l.add("Net payable" to money(r.payable)); l.add("Amount paid" to money(r.paid)); l.add("Balance due" to money(r.remaining))
    return l
}

fun billText(s: Store, r: Rec): String {
    val c = s.cust(r.customerId)
    return "🧾 *${s.shop}*\nBill #${r.billNo}\n👤 ${c?.name ?: "-"} (${c?.village ?: "-"})\n📅 ${r.date}\n" +
        "⏰ ${fmtTime(r.startMin)} to ${fmtTime(r.endMin)}\n⌛ Running time: ${fmtDur(r.minutes)}\n💰 Rate: ${money(r.rate)}/hour\n" +
        "🔧 Service charges: ${money(r.service)}\n" + (if (r.deduction > 0) "➖ Deduction: ${money(r.deduction)}\n" else "") +
        "✅ Net payable: ${money(r.payable)}\n💵 Paid: ${money(r.paid)}\n⚠️ Balance due: *${money(r.remaining)}*\n\nThank you 🙏"
}

fun customerText(s: Store, c: Customer): String {
    val rs = s.recs.filter { it.customerId == c.id }
    return "👤 *${c.name}* (${c.village})\n⌛ Total time: ${fmtDur(rs.sumOf { it.minutes })}\n💰 Total amount: ${money(rs.sumOf { it.payable })}\n" +
        "💵 Paid: ${money(rs.sumOf { it.paid })}\n⚠️ Balance due: *${money(rs.sumOf { it.remaining })}*\n\n— ${s.shop}"
}

fun reportText(s: Store, title: String, st: Stats): String =
    "📊 *${s.shop}*\n$title\n\n⌛ Pump ran: ${fmtDur(st.minutes)}\n👥 Customers: ${st.customers}\n💰 Gross income: ${money(st.gross)}\n" +
        "⛽ Oil expense: ${money(st.oil)}\n🧾 Other expenses: ${money(st.other)}\n💵 Payments received: ${money(st.received)}\n" +
        "⚠️ Dues: ${money(st.dues)}\n✅ Net profit: *${money(st.profit)}*"

fun shareWa(ctx: Context, text: String, mobile: String = "") {
    val digits = mobile.filter { it.isDigit() }.takeLast(10)
    if (digits.length == 10) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$digits?text=" + Uri.encode(text))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onSuccess { return }
    }
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    try { ctx.startActivity(Intent(i).setPackage("com.whatsapp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: Exception) { ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun csvText(s: Store): String {
    val sb = StringBuilder("\uFEFFBill,Date,Customer,Village,Start,Stop,Minutes,Rate,Service,Deduction,Payable,Paid,Balance,Note\n")
    fun q(x: String) = "\"" + x.replace("\"", "\"\"") + "\""
    s.recs.forEach { r ->
        val c = s.cust(r.customerId)
        sb.append("${r.billNo},${r.date},${q(c?.name ?: "")},${q(c?.village ?: "")},${fmtTime(r.startMin)},${fmtTime(r.endMin)},${r.minutes},")
            .append("${fmtN(r.rate)},${fmtN(r.service)},${fmtN(r.deduction)},${fmtN(r.payable)},${fmtN(r.paid)},${fmtN(r.remaining)},${q(r.note)}\n")
    }
    return sb.toString()
}

fun makeBillPdf(s: Store, r: Rec, out: OutputStream) {
    val doc = PdfDocument()
    val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val cv = page.canvas; val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0xFF0A84FF.toInt(); cv.drawCircle(70f, 70f, 28f, p)
    p.color = 0xFFFFFFFF.toInt(); p.textSize = 30f; p.textAlign = Paint.Align.CENTER; cv.drawText("P", 70f, 81f, p)
    p.color = 0xFF111111.toInt(); p.textAlign = Paint.Align.LEFT; p.textSize = 24f; p.isFakeBoldText = true
    cv.drawText(s.shop, 115f, 78f, p)
    p.isFakeBoldText = false; p.textSize = 13f; p.color = 0xFF666666.toInt(); cv.drawText("Service bill / receipt", 115f, 98f, p)
    p.color = 0xFFCCCCCC.toInt(); cv.drawRect(40f, 120f, 555f, 122f, p)
    var y = 160f
    billLines(s, r).forEach { (k, v) ->
        val bold = k == "Net payable" || k == "Balance due"
        p.color = 0xFF444444.toInt(); p.textAlign = Paint.Align.LEFT; p.isFakeBoldText = false; p.textSize = 16f; cv.drawText(k, 50f, y, p)
        p.color = 0xFF111111.toInt(); p.textAlign = Paint.Align.RIGHT; p.isFakeBoldText = bold; cv.drawText(v, 545f, y, p)
        y += 34f
    }
    p.color = 0xFFCCCCCC.toInt(); cv.drawRect(40f, y, 555f, y + 2f, p)
    p.color = 0xFF666666.toInt(); p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = false; p.textSize = 14f
    cv.drawText("Thank you", 297f, y + 40f, p)
    doc.finishPage(page); doc.writeTo(out); doc.close()
}

fun periodRange(kind: Int, off: Int): Pair<LocalDate, LocalDate> {
    val t = LocalDate.now()
    return when (kind) {
        0 -> t.minusDays(off.toLong()).let { it to it }
        1 -> t.minusWeeks(off.toLong()).with(java.time.DayOfWeek.MONDAY).let { it to it.plusDays(6) }
        2 -> t.withDayOfMonth(1).minusMonths(off.toLong()).let { it to it.withDayOfMonth(it.lengthOfMonth()) }
        else -> t.withDayOfYear(1).minusYears(off.toLong()).let { it to it.withDayOfYear(it.lengthOfYear()) }
    }
}
