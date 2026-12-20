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
    return when { h > 0 && mm > 0 -> "$h घंटे $mm मिनट"; h > 0 -> "$h घंटे"; else -> "$mm मिनट" }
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
        "बिल नंबर" to "#${r.billNo}", "ग्राहक" to (c?.name ?: "-"), "गाँव" to (c?.village ?: "-"), "तारीख" to r.date,
        "शुरू" to fmtTime(r.startMin),
        "बंद" to (fmtTime(r.endMin) + if (r.extraDays > 0) " (+${r.extraDays} दिन)" else ""),
        "कुल समय" to fmtDur(r.minutes), "दर प्रति घंटा" to money(r.rate),
    )
    if (r.fixed > 0) l.add("तय शुल्क" to money(r.fixed))
    l.add("कुल सेवा शुल्क" to money(r.service))
    if (r.deduction > 0) l.add("तेल/अन्य कटौती" to "- " + money(r.deduction))
    l.add("देय राशि" to money(r.payable)); l.add("जमा राशि" to money(r.paid)); l.add("बकाया" to money(r.remaining))
    return l
}

fun billText(s: Store, r: Rec): String {
    val c = s.cust(r.customerId)
    return "🧾 *${s.shop}*\nबिल नं: #${r.billNo}\n👤 ${c?.name ?: "-"} (${c?.village ?: "-"})\n📅 ${r.date}\n" +
        "⏰ ${fmtTime(r.startMin)} से ${fmtTime(r.endMin)}\n⌛ कुल समय: ${fmtDur(r.minutes)}\n💰 दर: ${money(r.rate)}/घंटा\n" +
        "🔧 सेवा शुल्क: ${money(r.service)}\n" + (if (r.deduction > 0) "➖ कटौती: ${money(r.deduction)}\n" else "") +
        "✅ देय राशि: ${money(r.payable)}\n💵 जमा: ${money(r.paid)}\n⚠️ बकाया: *${money(r.remaining)}*\n\nधन्यवाद 🙏"
}

fun customerText(s: Store, c: Customer): String {
    val rs = s.recs.filter { it.customerId == c.id }
    return "👤 *${c.name}* (${c.village})\n⌛ कुल समय: ${fmtDur(rs.sumOf { it.minutes })}\n💰 कुल रकम: ${money(rs.sumOf { it.payable })}\n" +
        "💵 जमा: ${money(rs.sumOf { it.paid })}\n⚠️ बाकी: *${money(rs.sumOf { it.remaining })}*\n\n— ${s.shop}"
}

fun reportText(s: Store, title: String, st: Stats): String =
    "📊 *${s.shop}*\n$title\n\n⌛ पंप चला: ${fmtDur(st.minutes)}\n👥 ग्राहक: ${st.customers}\n💰 कुल कमाई: ${money(st.gross)}\n" +
        "⛽ तेल खर्च: ${money(st.oil)}\n🧾 अन्य खर्च: ${money(st.other)}\n💵 मिला भुगतान: ${money(st.received)}\n" +
        "⚠️ बकाया: ${money(st.dues)}\n✅ शुद्ध मुनाफा: *${money(st.profit)}*"

fun shareWa(ctx: Context, text: String, mobile: String = "") {
    val digits = mobile.filter { it.isDigit() }.takeLast(10)
    if (digits.length == 10) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$digits?text=" + Uri.encode(text))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onSuccess { return }
    }
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    try { ctx.startActivity(Intent(i).setPackage("com.whatsapp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: Exception) { ctx.startActivity(Intent.createChooser(i, "शेयर करें").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun csvText(s: Store): String {
    val sb = StringBuilder("\uFEFFबिल,तारीख,ग्राहक,गाँव,शुरू,बंद,मिनट,दर,सेवा शुल्क,कटौती,देय,जमा,बकाया,नोट\n")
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
    p.isFakeBoldText = false; p.textSize = 13f; p.color = 0xFF666666.toInt(); cv.drawText("सेवा बिल / रसीद", 115f, 98f, p)
    p.color = 0xFFCCCCCC.toInt(); cv.drawRect(40f, 120f, 555f, 122f, p)
    var y = 160f
    billLines(s, r).forEach { (k, v) ->
        val bold = k == "देय राशि" || k == "बकाया"
        p.color = 0xFF444444.toInt(); p.textAlign = Paint.Align.LEFT; p.isFakeBoldText = false; p.textSize = 16f; cv.drawText(k, 50f, y, p)
        p.color = 0xFF111111.toInt(); p.textAlign = Paint.Align.RIGHT; p.isFakeBoldText = bold; cv.drawText(v, 545f, y, p)
        y += 34f
    }
    p.color = 0xFFCCCCCC.toInt(); cv.drawRect(40f, y, 555f, y + 2f, p)
    p.color = 0xFF666666.toInt(); p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = false; p.textSize = 14f
    cv.drawText("धन्यवाद 🙏", 297f, y + 40f, p)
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
