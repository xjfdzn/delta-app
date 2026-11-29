package app.delta.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

object Dates {
    private val ptBR = Locale("pt", "BR")
    private val short = DateTimeFormatter.ofPattern("d MMM", ptBR)
    private val full = DateTimeFormatter.ofPattern("d MMM yyyy", ptBR)

    fun parse(s: String?): LocalDate? = try {
        if (s.isNullOrBlank()) null else LocalDate.parse(s.trim())
    } catch (_: Exception) {
        null
    }

    fun today(): LocalDate = LocalDate.now()

    fun short(d: LocalDate): String = short.format(d)
    fun full(d: LocalDate): String = full.format(d)

    fun weekday(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.SHORT, ptBR)

    fun range(start: String, end: String): String {
        val a = parse(start) ?: return start
        val b = parse(end) ?: return full(a)
        return if (a.year == b.year) "${short(a)} a ${full(b)}" else "${full(a)} a ${full(b)}"
    }

    fun daysUntil(s: String): Long? = parse(s)?.let { ChronoUnit.DAYS.between(today(), it) }

    fun days(start: String, end: String): List<LocalDate> {
        val a = parse(start) ?: return emptyList()
        val b = parse(end) ?: return listOf(a)
        if (b.isBefore(a)) return listOf(a)
        return generateSequence(a) { it.plusDays(1) }.takeWhile { !it.isAfter(b) }.take(120).toList()
    }

    fun fromEpochMillisUtc(ms: Long): String =
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

    fun toEpochMillisUtc(s: String?): Long? =
        parse(s)?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
}

fun newId(): String = java.util.UUID.randomUUID().toString()

fun Double.brl(): String = "R$ " + String.format(Locale("pt", "BR"), "%,.2f", this)

fun Double.money(): String = String.format(Locale("pt", "BR"), "%,.2f", this)
