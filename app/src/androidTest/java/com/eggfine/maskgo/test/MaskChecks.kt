package com.eggfine.maskgo.test

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.icu.util.TimeZone as IcuZone
import android.icu.util.ULocale
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import com.eggfine.maskgo.*
import com.eggfine.maskgo.hook.*
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface
import io.github.libxposed.api.error.HookFailedError
import io.github.libxposed.service.IXposedService
import io.github.libxposed.service.XposedService
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** Standalone runner. No framework or third-party target is needed on a stock emulator. */
class MaskChecks : Instrumentation() {
    private val count = if (Build.VERSION.SDK_INT >= 34) 63 else 59
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val output = Bundle()
        try {
            val sample = regions.first().create().copy(network = "Network", sim = "Sim", phone = "")
            checkDatabase()
            checkPolicies(sample)
            val bindings = plan(sample)
            check(bindings.size == count && bindings.map { it.id }.distinct().size == count)
            check(plan(sample, sdk = 33).size == 59)
            check(plan(sample, sdk = 33).none { it.method.contains("Msl") })
            check(plan(sample.copy(rules = Rule.all - Rule.extensions)).size == 30)
            check(plan(sample.copy(rules = Rule.extensions)).size == count - 30)
            check(plan(sample.copy(rules = emptySet())).isEmpty())
            Rule.supported(Build.VERSION.SDK_INT).forEach { rule ->
                val only = plan(sample.copy(rules = setOf(rule)))
                check(only.isNotEmpty()) { "No binding for $rule" }
                if (rule.group == Group.PROPERTIES) {
                    for (binding in only) {
                        check(binding.replace("unrelated") == null)
                        sample.systemProperties().forEach { (key, value) ->
                            val enabled = key in sample.copy(rules = setOf(rule)).systemProperties()
                            check(binding.replace(key) == if (enabled) value else null)
                        }
                    }
                } else {
                    val excluded = plan(sample.copy(rules = Rule.all - rule)).map { it.id }
                    check(only.none { it.id in excluded }) { "Unexpected overlap for $rule" }
                }
            }
            bindings.forEach { binding ->
                val result = binding.replace("gps")
                val expecting: Any = when (binding.method) {
                    "getSimCountryIso", "getNetworkCountryIso", "getCountryIso" -> "de"
                    "getSimOperator", "getNetworkOperator", "getOperatorNumeric" -> "26201"
                    "getSimOperatorName", "getCarrierName", "getDisplayName",
                    "getSimCarrierIdName", "getSimSpecificCarrierIdName" -> "Sim"
                    "getNetworkOperatorName", "getOperatorAlphaLong", "getOperatorAlphaShort" -> "Network"
                    "getLine1Number", "getNumber", "getPhoneNumber" -> ""
                    "getRoaming", "isNetworkRoaming", "hasAltitude", "hasVerticalAccuracy",
                    "hasMslAltitude", "hasMslAltitudeAccuracy", "hasSpeed", "hasSpeedAccuracy",
                    "hasBearing", "hasBearingAccuracy" -> false
                    "getAltitude", "getMslAltitudeMeters" -> 0.0
                    "getVerticalAccuracyMeters", "getMslAltitudeAccuracyMeters", "getSpeed",
                    "getSpeedAccuracyMetersPerSecond", "getBearing", "getBearingAccuracyDegrees" -> 0f
                    "getMcc" -> 262
                    "getMnc" -> 1
                    "getMccString" -> "262"
                    "getMncString" -> "01"
                    "getLatitude" -> sample.lat.toDouble()
                    "getLongitude" -> sample.lon.toDouble()
                    "getAccuracy" -> 15f
                    "getLastKnownLocation" -> {
                        check(result == null) // only the policy is allowed to produce a location
                        return@forEach
                    }
                    "getDefault" -> when (binding.owner) {
                        TimeZone::class.java.name -> {
                            check(result !== binding.replace(null))
                            TimeZone.getTimeZone("Europe/Berlin")
                        }
                        IcuZone::class.java.name -> {
                            check(result is IcuZone && result.id == "Europe/Berlin")
                            check(result !== binding.replace(null))
                            return@forEach
                        }
                        LocaleList::class.java.name -> LocaleList(Locale.GERMANY)
                        ULocale::class.java.name -> ULocale.forLocale(Locale.GERMANY)
                        Locale::class.java.name -> Locale.GERMANY
                        else -> error(binding.id)
                    }
                    "getLocales", "getSystemLocales", "getApplicationLocales",
                    "getAdjustedDefault" -> LocaleList(Locale.GERMANY)
                    "systemDefault" -> ZoneId.of("Europe/Berlin")
                    "get" -> {
                        check(result == null)
                        for ((key, value) in sample.systemProperties()) check(binding.replace(key) == value)
                        return@forEach
                    }
                    else -> error(binding.id)
                }
                check(expecting == result) { binding.id }
            }
            for (region in regions) {
                val p = region.create()
                check(p.error() == null && plan(p).size == count)
                check((plan(p).first { it.method == "systemDefault" }.replace(null) as ZoneId).id == p.zone)
            }
            val metrics = bridge(sample)
            bridge(sample, failLine = true)
            syncAndBackup(sample)
            output.putString("stream", "PASS rules=${Rule.supported(Build.VERSION.SDK_INT).size} bindings=$count properties=8 presets=20 prefs=ok backup=ok $metrics\n")
            finish(Activity.RESULT_OK, output)
        } catch (error: Throwable) {
            output.putString("stream", "FAIL " + error.stackTraceToString())
            finish(Activity.RESULT_CANCELED, output)
        }
    }

    private fun checkDatabase() {
        val db = (targetContext.applicationContext as MaskApplication).auditDatabase
        val pkg = "com.example.maskgo.fixture"
        val now = System.currentTimeMillis()
        val i = AuditFormat.index(Rule.LAST, Outcome.DENIED)
        val j = AuditFormat.index(Rule.LAT, Outcome.COARSE)
        val counts = IntArray(AuditFormat.size).apply { this[i] = 2; this[j] = 3 }
        val times = LongArray(AuditFormat.size).apply { this[i] = now; this[j] = now }
        db.clear(pkg)
        try {
            db.increment(pkg, counts, times)
            db.increment(pkg, counts, times)
            val summary = AuditSummary(db.rows().filter { it.pkg == pkg })
            check(summary.total == 10L && summary.refused == 4L && summary.apps == 1)
            db.clear(pkg)
            db.increment(pkg, counts, LongArray(AuditFormat.size) { AuditFormat.oldest(now) - 1 })
            check(db.rows().none { it.pkg == pkg })
        } finally { db.clear(pkg) }
    }

    private fun checkPolicies(sample: Profile) {
        val original = Location("gps").apply {
            latitude = 6.5; longitude = -109.7; accuracy = 93f
            time = 100L; elapsedRealtimeNanos = 500L; altitude = 88.0
            extras = Bundle().apply { putString("ignored", "test") }
        }
        val p = sample.copy(phone = "+490000000000")
        val bindings = plan(p)
        val events = mutableListOf<Pair<Rule, Outcome>>()
        val custom = AccessPolicy(p) { rule, outcome -> events += rule to outcome }
        for (binding in bindings.filter { it.rule in setOf(Rule.LINE,Rule.SUB_PHONE,Rule.LAST,Rule.NUMBER) }) {
            var calls = 0
            val denial = SecurityException("test")
            val denied = runCatching { custom.evaluate(binding,"gps") { calls++; throw denial } }
            check(denied.exceptionOrNull() === denial && calls == 1 && events.last().second == Outcome.DENIED)
            check(custom.evaluate(binding, "gps") { null } == null && events.last().second == Outcome.MISSING)
            if (binding.rule == Rule.LAST) {
                val loc = custom.evaluate(binding, "gps") { original } as Location
                check(loc !== original && loc.latitude == p.lat.toDouble() && loc.longitude == p.lon.toDouble())
                check(loc.accuracy == 15f && loc.time == original.time && loc.provider == "gps")
                check(!loc.hasAltitude() && loc.extras == null && original.altitude == 88.0)
                val coarse = AccessPolicy(p.copy(privacy = Privacy(location = PositionMode.COARSE))) { _,_ -> }
                val coarseLocation = coarse.evaluate(binding,"gps") { original } as Location
                check(coarseLocation.latitude == Grid.DISTRICT.snap(original.latitude,90.0))
                check(coarseLocation.accuracy == 5000f && coarseLocation.extras == null)
                val empty = AccessPolicy(p.copy(privacy = Privacy(location = PositionMode.EMPTY))) { _,_ -> }
                check(empty.evaluate(binding,"gps") { original } == null)
            } else {
                check(custom.evaluate(binding,1) { "" } == "")
                check(custom.evaluate(binding,1) { "fictional" } == p.phone)
                val empty = AccessPolicy(p.copy(privacy = Privacy(phone = PhoneMode.EMPTY))) { _,_ -> }
                check(empty.evaluate(binding,1) { "fictional" } == "")
            }
            if (binding.rule != Rule.NUMBER) {
                val block = AccessPolicy(p.copy(privacy = Privacy(PhoneMode.DENY,PositionMode.DENY))) { _,_ -> }
                check(runCatching { block.evaluate(binding,0) { error("unexpected read") } }.exceptionOrNull() is SecurityException)
            }
        }
    }

    private fun syncAndBackup(p: Profile) {
        val store = targetContext.applicationContext as MaskApplication
        val pkg = "com.example.test"
        val snapshot = Settings(p).change(pkg, regions.last().create())
        val bytes = Backup.write(snapshot)
        check(Backup.read(bytes.inputStream()) == snapshot)
        val legacy = p.copy(rules = setOf(Rule.MNC))
        val oldProfile = "1" + legacy.encode().split('\t').take(13).joinToString("\t").drop(1)
        val v1 = org.json.JSONObject().put("format", "MaskGO/1")
            .put("profiles", org.json.JSONObject().put("default", oldProfile))
        val restored = Backup.read(v1.toString().byteInputStream())
        check(restored.global == legacy.copy(rules = legacy.rules + Rule.extensions))
        check(Backup.read(Backup.write(restored).inputStream()) == restored)
        check(runCatching { Backup.read("{}".byteInputStream()) }.isFailure)
        check(runCatching { Backup.read(ByteArray(600000).inputStream()) }.isFailure)
        var remote = emptyMap<String, String>()
        var fail = false
        val transport = stub<IXposedService> { name, args ->
            when (name) {
                "getApiVersion" -> 102
                "getFrameworkName" -> "Test"
                "getFrameworkProperties" -> XposedService.PROP_CAP_REMOTE
                "requestRemotePreferences" -> Bundle().apply { putSerializable("map", HashMap(remote)) }
                "updateRemotePreferences" -> {
                    if (fail) throw android.os.RemoteException("test")
                    val update = args[1] as Bundle
                    check(update.getBoolean("clear"))
                    @Suppress("DEPRECATION", "UNCHECKED_CAST")
                    val values = update.getSerializable("put") as Map<String, String>
                    remote = values.toMap()
                    null
                }
                "getScope" -> listOf(pkg, "android", "com.android.systemui")
                "getRunningTargets" -> emptyList<Any>()
                else -> error(name)
            }
        }
        fun client(): XposedService = XposedService::class.java.getDeclaredConstructor(IXposedService::class.java)
            .apply { isAccessible = true }.newInstance(transport)
        val service = client()
        val first = store.publish(service, snapshot, true)
        check(first.framework.status == Connection.SYNCED && first.framework.packages == listOf(pkg))
        check(Settings.read(remote) == snapshot && first.restored == null)
        check(store.publish(client(), Settings(p), true).restored == snapshot)
        fail = true
        check(store.publish(service, Settings(p), false).framework.status == Connection.ERROR)
        check(Settings.read(remote) == snapshot)
        fail = false
        check(store.publish(service, Settings(p), false).framework.status == Connection.SYNCED)
        check(Settings.read(remote) == Settings(p))
    }

    private inline fun <reified T> stub(noinline call: (String, Array<out Any?>) -> Any?): T =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(T::class.java)) { _, method, args ->
            call(method.name, args ?: emptyArray())
        } as T

    // Emulate the framework boundary only. Actual method lookup is subject to the
    // device's public SDK surface. No hidden-API exemptions or ART patching.
    private fun bridge(sample: Profile, failLine: Boolean = false): String {
        val prefs = targetContext.getSharedPreferences("test_only", Context.MODE_PRIVATE)
        val editor = prefs.edit().clear()
        val target = "com.example.test"
        Settings(regions.last().create()).change(target, sample).values().forEach { (k, v) -> editor.putString(k, v) }
        check(editor.commit())
        val registered = mutableMapOf<Method, XposedInterface.Hooker>()
        var skipped = 0
        var simulatedFailure = false
        var reads = 0
        val framework = stub<XposedInterface> { method, args ->
            when (method) {
                "getFrameworkProperties" -> XposedInterface.PROP_CAP_REMOTE
                "getRemotePreferences" -> { reads++; prefs }
                "log" -> {
                    if (args[2].toString().startsWith("skip=")) skipped++
                    null
                }
                "hook" -> {
                    val hooked = args.first() as Method
                    lateinit var builder: XposedInterface.HookBuilder
                    builder = stub { name, params ->
                        if (name == "intercept") {
                            if (failLine && hooked.name == "getLine1Number") {
                                simulatedFailure = true
                                throw HookFailedError("Deliberate failure in one binding")
                            }
                            check(registered.put(hooked, params.first() as XposedInterface.Hooker) == null)
                            stub<XposedInterface.HookHandle> { _, _ -> null }
                        } else builder
                    }
                    builder
                }
                else -> error(method)
            }
        }
        val module = MaskModule()
        module.attachFramework(framework) { }
        module.onModuleLoaded(stub<XposedModuleInterface.ModuleLoadedParam> { method, _ ->
            if (method == "isSystemServer") false else "$target:main"
        })
        val ready = stub<XposedModuleInterface.PackageReadyParam> { method, _ ->
            when (method) {
                "getPackageName" -> target
                "isFirstPackage" -> true
                "getClassLoader" -> targetContext.classLoader
                else -> error(method)
            }
        }
        repeat(2) { module.onPackageReady(ready) }
        check(simulatedFailure == failLine)
        check(registered.keys.any { it.name == "getLocales" })
        check(reads == 1 && registered.size >= count - 8 && registered.size + skipped == count) {
            "reads=$reads resolved=${registered.size} skipped=$skipped"
        }
        val country = registered.entries.first { it.key.name == "getSimCountryIso" && it.key.parameterCount == 0 }
        check(country.value.intercept(stub { _, _ -> null }) == "de")
        for (binding in plan(sample.copy(rules = Rule.extensions))) {
            val method = Class.forName(binding.owner).getDeclaredMethod(binding.method, *binding.parameters.toTypedArray())
            val installed = registered.getValue(method)
            val result = installed.intercept(stub { name, _ ->
                when (name) {
                    "getArg" -> if (binding.owner == ULocale::class.java.name) ULocale.Category.FORMAT else 1
                    "proceed" -> "sample"
                    else -> error(name)
                }
            })
            check(result == binding.replace(null)) { "callback mismatch for ${binding.id}" }
            val type = when (method.returnType) {
                java.lang.Double.TYPE -> java.lang.Double::class.java
                java.lang.Float.TYPE -> java.lang.Float::class.java
                java.lang.Boolean.TYPE -> java.lang.Boolean::class.java
                else -> method.returnType
            }
            check(type.isInstance(result)) { "return type mismatch for ${binding.id}" }
        }
        val props = registered.filterKeys { it.declaringClass.name == "android.os.SystemProperties" }
        props.values.forEach { hooker ->
            var calls = 0
            val chain = stub<XposedInterface.Chain> { method, _ ->
                if (method == "getArg") "unrelated" else { calls++; "original" }
            }
            check(hooker.intercept(chain) == "original" && calls == 1)
        }
        prefs.edit().clear().apply()
        return "bridge=simulated resolved=${registered.size} unavailable=$skipped"
    }
}
