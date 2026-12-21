package com.pumpset.manager

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

data class Customer(val id: String, val name: String, val mobile: String, val village: String, val address: String)

data class Rec(
    val id: String, val customerId: String, val date: String,
    val startMin: Int, val endMin: Int, val extraDays: Int,
    val rate: Double, val fixed: Double, val deduction: Double, val paid: Double,
    val note: String, val billNo: Int,
)

data class Exp(val id: String, val date: String, val perLitre: Double, val litres: Double, val total: Double, val other: Double, val note: String)

data class Stats(
    val minutes: Int, val customers: Int, val gross: Double, val deduct: Double,
    val oil: Double, val other: Double, val received: Double, val dues: Double,
) { val profit: Double get() = gross - deduct - oil - other }

/** Minutes are exact (no rounding of hours). Midnight crossing is handled by the modulo. */
val Rec.minutes: Int get() = ((endMin - startMin + 1440) % 1440) + extraDays * 1440
val Rec.service: Double get() = minutes * rate / 60.0 + fixed
val Rec.payable: Double get() = service - deduction
val Rec.remaining: Double get() = payable - paid

fun newId(): String = UUID.randomUUID().toString()

class Store(private val ctx: Context) {
    val customers = mutableStateListOf<Customer>()
    val recs = mutableStateListOf<Rec>()
    val exps = mutableStateListOf<Exp>()
    var shop by mutableStateOf("PumpSet Manager Pro")
    var defRate by mutableStateOf(150.0)
    var perHourMode by mutableStateOf(false)
    var perHourExp by mutableStateOf(0.0)
    var theme by mutableStateOf(0)
    var nextBill by mutableStateOf(1)
    var runCust by mutableStateOf("")
    var runStart by mutableStateOf(0L)

    private val file get() = File(ctx.filesDir, "pumpset.json")

    init { runCatching { if (file.exists()) load(file.readText()) } }

    fun save() { runCatching { file.writeText(toJson()) } }

    fun toJson(): String = JSONObject().apply {
        put("shop", shop); put("defRate", defRate); put("perHourMode", perHourMode)
        put("perHourExp", perHourExp); put("theme", theme); put("nextBill", nextBill)
        put("runCust", runCust); put("runStart", runStart)
        put("customers", JSONArray().also { a -> customers.forEach { c ->
            a.put(JSONObject().put("id", c.id).put("name", c.name).put("mobile", c.mobile).put("village", c.village).put("address", c.address)) } })
        put("recs", JSONArray().also { a -> recs.forEach { r ->
            a.put(JSONObject().put("id", r.id).put("cid", r.customerId).put("date", r.date).put("st", r.startMin).put("en", r.endMin)
                .put("days", r.extraDays).put("rate", r.rate).put("fixed", r.fixed).put("ded", r.deduction).put("paid", r.paid)
                .put("note", r.note).put("bill", r.billNo)) } })
        put("exps", JSONArray().also { a -> exps.forEach { e ->
            a.put(JSONObject().put("id", e.id).put("date", e.date).put("pl", e.perLitre).put("lt", e.litres)
                .put("total", e.total).put("other", e.other).put("note", e.note)) } })
    }.toString()

    /** Throws before touching anything if [s] is not valid JSON. */
    fun load(s: String) {
        val o = JSONObject(s)
        val cs = mutableListOf<Customer>(); val rs = mutableListOf<Rec>(); val es = mutableListOf<Exp>()
        o.optJSONArray("customers")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let {
            cs.add(Customer(it.getString("id"), it.optString("name"), it.optString("mobile"), it.optString("village"), it.optString("address"))) } }
        o.optJSONArray("recs")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let {
            rs.add(Rec(it.getString("id"), it.getString("cid"), it.getString("date"), it.getInt("st"), it.getInt("en"), it.optInt("days"),
                it.optDouble("rate"), it.optDouble("fixed"), it.optDouble("ded"), it.optDouble("paid"), it.optString("note"), it.optInt("bill"))) } }
        o.optJSONArray("exps")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let {
            es.add(Exp(it.getString("id"), it.getString("date"), it.optDouble("pl"), it.optDouble("lt"), it.optDouble("total"), it.optDouble("other"), it.optString("note"))) } }
        shop = o.optString("shop", shop); defRate = o.optDouble("defRate", defRate)
        perHourMode = o.optBoolean("perHourMode"); perHourExp = o.optDouble("perHourExp", 0.0)
        theme = o.optInt("theme"); nextBill = o.optInt("nextBill", 1)
        runCust = o.optString("runCust"); runStart = o.optLong("runStart")
        customers.clear(); customers.addAll(cs); recs.clear(); recs.addAll(rs); exps.clear(); exps.addAll(es)
    }

    fun cust(id: String): Customer? = customers.firstOrNull { it.id == id }

    /** Returns false when an identical job (same customer, date, start, end) already exists. */
    fun saveRec(r: Rec): Boolean {
        if (recs.any { it.id != r.id && it.customerId == r.customerId && it.date == r.date && it.startMin == r.startMin && it.endMin == r.endMin }) return false
        val i = recs.indexOfFirst { it.id == r.id }
        if (i >= 0) recs[i] = r else { recs.add(0, r); nextBill = maxOf(nextBill, r.billNo) + 1 }
        save(); return true
    }

    fun deleteCustomer(id: String) { customers.removeAll { it.id == id }; recs.removeAll { it.customerId == id }; save() }

    /** Applies a payment to the oldest unpaid jobs first. Returns the amount actually applied. */
    fun receive(custId: String, amount: Double): Double {
        var left = amount
        val idx = recs.indices.filter { recs[it].customerId == custId && recs[it].remaining > 0.004 }.sortedBy { recs[it].date }
        for (i in idx) {
            if (left <= 0.0) break
            val r = recs[i]; val take = minOf(left, r.remaining)
            recs[i] = r.copy(paid = r.paid + take); left -= take
        }
        save(); return amount - left
    }

    fun stats(from: LocalDate, to: LocalDate): Stats {
        fun inRange(d: String) = LocalDate.parse(d).let { !it.isBefore(from) && !it.isAfter(to) }
        val rs = recs.filter { inRange(it.date) }
        val es = exps.filter { inRange(it.date) }
        val mins = rs.sumOf { it.minutes }
        // Only ONE oil-cost source is used, so an expense is never deducted twice.
        val oil = if (perHourMode) mins / 60.0 * perHourExp else es.sumOf { it.total }
        return Stats(mins, rs.map { it.customerId }.distinct().size, rs.sumOf { it.service }, rs.sumOf { it.deduction },
            oil, es.sumOf { it.other }, rs.sumOf { it.paid }, rs.sumOf { it.remaining })
    }

    fun stopTimer(): String {
        val st = Instant.ofEpochMilli(runStart).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val en = LocalDateTime.now()
        val sm = st.hour * 60 + st.minute; val em = en.hour * 60 + en.minute
        val days = ChronoUnit.DAYS.between(st.toLocalDate(), en.toLocalDate()).toInt()
        val extra = (if (em < sm) days - 1 else days).coerceAtLeast(0)
        val r = Rec(newId(), runCust, st.toLocalDate().toString(), sm, em, extra, defRate, 0.0, 0.0, 0.0, "Saved from timer", nextBill)
        runStart = 0L
        val msg = if (r.minutes <= 0) "Run was too short, not saved"
        else if (saveRec(r)) "Saved: ${fmtDur(r.minutes)}" else "This job is already recorded"
        save(); return msg
    }
}
