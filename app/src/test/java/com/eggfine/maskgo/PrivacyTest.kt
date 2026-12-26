package com.eggfine.maskgo

import org.junit.Assert.*
import org.junit.Test

class PrivacyTest {
    private val base = regions.first().create()

    @Test fun allModesSurviveSwitchAndRestore() {
        for (phone in PhoneMode.entries) for (position in PositionMode.entries)
            for (operator in OperatorMode.entries) for (grid in Grid.entries) {
                val policy = Privacy(phone, position, operator, grid, audit = false)
                val existing = base.copy(privacy = policy)
                val switched = regions.last().create(existing)
                assertEquals(policy, switched.privacy)
                assertEquals(switched, Profile.decode(switched.encode()))
                assertEquals(existing, Profile.decode(existing.encode()))
            }
    }

    @Test fun legacyFormatsPreserveOldOptions() {
        val p = base.copy(rules = setOf(Rule.LAT,Rule.MNC))
        val v2 = "2" + p.encode().split('\t').take(13).joinToString("\t").drop(1)
        assertEquals(p, Profile.decode(v2))
        assertEquals(p.copy(rules=p.rules+Rule.extensions), Profile.decode("1"+v2.drop(1)))
        assertNull(Profile.decode(base.encode().replace("\tCUSTOM", "\tBROKEN")))
        assertNull(Profile.decode(base.encode()+"\tunexpected"))
    }

    @Test fun privateOverridesDoNotChangeOtherApps() {
        val pkg = "com.example.travel"
        val guarded = base.copy(privacy = Privacy(PhoneMode.DENY, PositionMode.EMPTY, OperatorMode.EMPTY))
        val book = Settings(base).change(pkg, guarded)
        assertEquals(guarded, Settings.forTarget(book.values(),pkg))
        assertEquals(base, Settings.forTarget(book.values(),"com.example.other"))
        assertEquals(Outcome.BLOCKED, guarded.privacy.outcome(Rule.SUB_PHONE))
        assertEquals(Outcome.EMPTY, guarded.privacy.outcome(Rule.NUMBER))
        assertTrue(guarded.systemProperties().filterKeys { it.startsWith("gsm.") }.values.all(String::isEmpty))
        assertEquals(base.zone, guarded.systemProperties()["persist.sys.timezone"])
        for (key in guarded.systemProperties().keys) assertNotNull(propertyRule(key))
        assertNull(propertyRule("unrelated.key"))
    }

    @Test fun boundedCoordinatesAndPrecision() {
        Grid.entries.forEach { grid ->
            for (i in -360..360) {
                val x = i / 2.0
                val y = grid.snap(x,180.0)
                assertTrue(y in -180.0..180.0)
                assertEquals(y, grid.snap(y,180.0), .000001)
                assertEquals(x, y, grid.km.toDouble() / 111)
            }
            assertEquals(21000f, grid.accuracy(21000f))
            assertEquals(grid.km*1000f, grid.accuracy(1f))
        }
    }

    @Test fun auditEncodingAndTotals() {
        val a = IntArray(AuditFormat.size)
        assertFalse(AuditFormat.valid(a))
        Rule.entries.forEach { rule -> Outcome.entries.forEach { outcome ->
            val i = AuditFormat.index(rule,outcome)
            assertSame(AuditFormat.rule(i),rule)
            assertSame(AuditFormat.outcome(i),outcome)
            a[i]++
        } }
        assertTrue(a.all { it==1 })
        assertTrue(AuditFormat.valid(a))
        a[0] = -1
        assertFalse(AuditFormat.valid(a))
        assertFalse(AuditFormat.valid(IntArray(1)))
        val now = 1000 * AUDIT_HOUR + 1234
        val end = AuditFormat.start(now)
        val row = AuditRow("com.example",Rule.LAST,Outcome.DENIED,3L,now,end)
        val summary = AuditSummary(listOf(row,row.copy(hour=end-AUDIT_HOUR, outcome=Outcome.COARSE),
            row.copy(hour=end-AUDIT_HOUR*48,pkg="com.other")))
        assertEquals(9L,summary.total)
        assertEquals(2,summary.apps)
        assertEquals(6L,summary.refused)
        assertEquals(6L,summary.hours(now).sum())
        assertEquals(3L,summary.hours(now).last())
        assertEquals(end-167*AUDIT_HOUR,AuditFormat.oldest(now))
    }
}
