package com.eggfine.maskgo

const val AUDIT_AUTHORITY = "com.eggfine.maskgo.audit"
const val AUDIT_PING = "audit_refresh"
const val AUDIT_KEY = "audit_session"
const val AUDIT_WRITE = "aggregate_v1"
const val AUDIT_HOUR = 3_600_000L
const val AUDIT_DAYS = 7
const val AUDIT_LIMIT = 1_000_000

data class AuditRow(val pkg: String, val rule: Rule, val outcome: Outcome, val count: Long, val last: Long, val hour: Long)

object AuditFormat {
    // Processes started before the upgrade may still submit the 0.2.x layout.
    private val legacyWidth = Outcome.OBSERVED.ordinal
    private val legacySize = legacyWidth * Rule.entries.size
    val size = Rule.entries.size * Outcome.entries.size
    fun index(rule: Rule, outcome: Outcome) = rule.ordinal * Outcome.entries.size + outcome.ordinal
    fun rule(index: Int, width: Int = Outcome.entries.size) = Rule.entries[index / width]
    fun outcome(index: Int, width: Int = Outcome.entries.size) = Outcome.entries[index % width]
    fun valid(counts: IntArray) = (counts.size == size || counts.size == legacySize) && counts.all { it in 0..AUDIT_LIMIT } && counts.any { it > 0 }
    fun start(now: Long) = now / AUDIT_HOUR * AUDIT_HOUR
    fun oldest(now: Long) = start(now) - (24 * AUDIT_DAYS - 1) * AUDIT_HOUR
}

data class RecentAccess(val pkg: String, val last: Long, val count: Long)
data class AuditOverview(val hourly: List<Long>, val refused: Long, val recent: List<RecentAccess>) {
    val total = hourly.sum()
}

data class AuditSummary(val rows: List<AuditRow>) {
    val total = rows.sumOf { it.count }
    val apps = rows.map { it.pkg }.distinct().size
    val refused = rows.filter { it.outcome in setOf(Outcome.BLOCKED, Outcome.DENIED) }.sumOf { it.count }
    fun hours(now: Long): List<Long> {
        val start = AuditFormat.start(now) - 23 * AUDIT_HOUR
        val counts = LongArray(24)
        for (r in rows) if (r.hour >= start && r.hour <= now) {
            counts[((r.hour - start) / AUDIT_HOUR).toInt()] += r.count
        }
        return counts.toList()
    }
}
