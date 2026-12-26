package com.eggfine.maskgo

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ProfilesTest {
    private val rng = Random(31)
    private val base = regions.first().create(rng = rng)
    private val pkg = "com.example.traveler"

    @Test fun appCopyUsesNoMiddleDots() {
        val main = File("src/main")
        check(main.isDirectory)
        val forbidden = listOf(183.toChar().toString(), "\\u00b7", "&#183;", "&#xb7;", "&middot;")
        main.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml", "java") }.forEach { file ->
            val text = file.readText()
            assertFalse(file.path, forbidden.any { text.contains(it, ignoreCase = true) })
        }
    }

    @Test fun templateNamesRejectMiddleDots() {
        assertTrue(Strategy.validName("工作出行"))
        assertFalse(Strategy.validName("工作" + 183.toChar() + "出行"))
    }

    @Test fun catalogCoversOriginalGroups() {
        assertEquals(listOf(9, 7, 3, 4, 4, 3, 6, 5), Group.entries.map { Rule.byGroup.getValue(it).size })
        assertEquals(41, Rule.all.size)
        assertEquals(15, Rule.extensions.size)
        assertEquals(Rule.all, base.rules)
        assertEquals(Rule.all - Rule.SEA_LEVEL, Rule.supported(33))
        assertEquals(Rule.all, Rule.supported(34))
        assertTrue(regions.map { it.iso }.containsAll("de nl fr gb it es tr ae jp ca us ch".split(' ')))
        assertEquals(20, regions.map { it.iso }.toSet().size)
        assertEquals(34, cities.size)
    }

    @Test fun samplesAreValidAndRoundTrip() {
        regions.forEach { region ->
            repeat(12) {
                val p = region.create(rng = rng)
                assertNull(p.error())
                assertTrue(p.phone.startsWith(region.prefix))
                assertEquals(region.numeric, p.mcc + p.mnc)
                assertEquals(region.center.lat, p.point!!.lat, .0091)
                assertEquals(region.center.lon, p.point!!.lon, .0091)
                assertEquals(p, Profile.decode(p.encode()))
                assertEquals(p, Profile.decode(p.encode())!!.move(p.point!!))
            }
        }
    }

    @Test fun switchingPreservesCustomFieldsWhenRequested() {
        val p = base.copy(phone = "", lat = "-90", lon = "180", accuracy = "10", rules = setOf(Rule.DISPLAY))
        val other = regions.last().create(p, true, rng)
        assertEquals(p.point, other.point)
        assertEquals("", other.phone)
        assertEquals("10", other.accuracy)
        assertEquals(p.rules, other.rules)
        assertNotEquals(p.iso, other.iso)
        val random = regions.last().create(p, false, rng)
        assertNotEquals(p.point, random.point)
        assertNotEquals("", random.phone)
        assertEquals(p.rules, random.rules)
    }

    @Test fun ruleSetsSurviveEmptyAndSingleChoice() {
        for (rules in Rule.entries.map { setOf(it) } + listOf(emptySet(), Rule.all)) {
            val p = base.copy(rules = rules)
            assertEquals(p, Profile.decode(p.encode()))
        }
        assertEquals(37, base.toggle(Rule.byGroup.getValue(Group.POSITION).toSet(), false).rules.size)
    }

    @Test fun oldDefaultAndOverridesMigrateOnlyOnce() {
        val oldRules = Rule.all - Rule.extensions
        val oldDefault = base.copy(rules = oldRules - Rule.LINE)
        val oldCustom = regions.last().create(rng = rng).copy(rules = setOf(Rule.MNC, Rule.LAT))
        val before = Settings(oldDefault, mapOf(pkg to oldCustom), enabled = false, revision = 79L)
        val legacy = before.values().mapValues { (_, v) -> if (v.startsWith("3\t")) "1" + v.split('\t').take(13).joinToString("\t").drop(1) else v }
        val migrated = requireNotNull(Settings.read(legacy))
        assertEquals(oldDefault.copy(rules = oldDefault.rules + Rule.extensions), migrated.global)
        assertEquals(oldCustom.copy(rules = oldCustom.rules + Rule.extensions), migrated.profile(pkg))
        assertFalse(migrated.enabled)
        assertEquals(79L, migrated.revision)
        val changed = migrated.change(pkg, migrated.profile(pkg).toggle(setOf(Rule.SPEED), false))
        assertEquals(changed, Settings.read(changed.values()))
        assertFalse(Rule.SPEED in Settings.read(changed.values())!!.profile(pkg).rules)
        assertEquals(migrated.profile(pkg), Settings.forTarget(legacy + ("enabled" to "true"), pkg))
        val justExtensions = base.toggle(oldRules, false)
        assertEquals(Rule.extensions, justExtensions.rules)
        assertEquals(oldRules, base.toggle(Rule.extensions, false).rules)
    }

    @Test fun propertySwitchesAreIndependent() {
        val p = base.copy(sim = "SIM", network = "NET")
        val props = p.systemProperties()
        assertEquals(8, props.size)
        assertEquals("SIM", props["gsm.sim.operator.alpha"])
        assertEquals("NET", props["gsm.operator.alpha"])
        assertEquals("26201", props["gsm.sim.operator.numeric"])
        assertEquals("de-DE", props["persist.sys.locale"])
        assertNull(props["ro.product.model"])
        val isolated = p.copy(rules = setOf(Rule.PROP_NAME)).systemProperties()
        assertEquals(setOf("gsm.sim.operator.alpha", "gsm.operator.alpha"), isolated.keys)
        assertTrue(p.copy(rules = emptySet()).systemProperties().isEmpty())
    }

    @Test fun rejectBadInputsAndUnknownData() {
        for (value in listOf("", "-", "NaN", "+Infinity", "2e4", "91", "-90.000001", "1\t")) {
            assertNotNull(base.copy(lat = value).error())
        }
        for (p in listOf(
            base.copy(lon = "181"), base.copy(zone = "invalid"), base.copy(phone = "1a"),
            base.copy(accuracy = "-1"), base.copy(language = "en-"), base.copy(mcc = "31"),
            base.copy(mnc = "0000"), base.copy(sim = "ab\tcd"), base.copy(network = ""),
        )) assertNotNull(p.error())
        assertNull(Profile.decode(""))
        assertNull(Profile.decode("9" + base.encode().drop(1)))
        assertNull(Profile.decode(base.encode() + ",FUTURE"))
        assertNull(Settings.read(mapOf<String, String>()))
    }

    @Test fun packageOverridesDoNotAffectOthers() {
        val custom = regions[2].create(rng = rng).copy(rules = setOf(Rule.LAT))
        val settings = Settings(base).change(pkg, custom)
        assertEquals(settings, Settings.read(settings.values()))
        assertEquals(custom, Settings.forTarget(settings.values(), pkg))
        assertEquals(base, Settings.forTarget(settings.values(), "com.example.other"))
        assertNull(Settings.forTarget(settings.copy(enabled = false).values(), pkg))
        assertNull(Settings.forTarget(settings.values() + ("app.$pkg" to "broken"), pkg))
        assertEquals(base, Settings.forTarget(settings.copy(apps = emptyMap()).values(), pkg))
        assertEquals(custom, settings.change(null, base.copy(phone = "")).profile(pkg))
    }

    @Test fun processAndSystemExclusions() {
        for (target in listOf("android", "system", "com.android.systemui", "com.android.phone",
            "com.android.settings", "com.eggfine.maskgo", "com.privacymask.xposed", "x/y", "x.", "x..a", "")) {
            assertFalse(Targets.accepts(target, target, true))
        }
        assertTrue(Targets.accepts(pkg, pkg, true))
        assertTrue(Targets.accepts(pkg, "$pkg:worker", true))
        assertFalse(Targets.accepts(pkg, pkg, false))
        assertFalse(Targets.accepts(pkg, "com.other.example", true))
        assertFalse(Targets.accepts(pkg, null, true))
    }

    @Test fun projectionRoundTripsAndClampsAtPoles() {
        for (center in cities.values + listOf(Point(90.0, -180.0), Point(-90.0, 180.0))) {
            for (zoom in listOf(1, 2, 4, 8, 16, 32)) {
                val v = Viewport(center, zoom)
                val back = v.point(v.x(center.lon), v.y(center.lat))
                assertEquals(center.lat, back.lat, .00002)
                assertEquals(center.lon, back.lon, .00002)
                assertEquals(v.point(0f, 1f), v.point(-1f, 2f))
            }
        }
    }
}
