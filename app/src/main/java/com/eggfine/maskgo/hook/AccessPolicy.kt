package com.eggfine.maskgo.hook

import android.location.Location
import com.eggfine.maskgo.*

/** One invocation of the downstream chain at most. No original value ever reaches the audit sink. */
internal class AccessPolicy(private val p: Profile, private val record: (Rule, Outcome) -> Unit) {
    private val policy = p.privacy
    private val rawLocation = ReadBoundary()
    private val outcomes = Rule.entries.map(policy::outcome)
    private val point = requireNotNull(p.point)
    private val meters = p.accuracy.toFloat()

    fun evaluate(binding: Binding, arg: Any?, original: () -> Any?): Any? {
        val rule = binding.rule ?: (arg as? String)?.let(::propertyRule) ?: return original()
        if (rule !in p.rules || (rule.group == Group.POSITION && rawLocation.active)) return original()
        var outcome = outcomes[rule.ordinal]
        try {
            // Audit-only never calls a replacement or inspects the returned value.
            if (policy.auditOnly) return original()
            if (policy.blocks(rule)) throw SecurityException("Access denied by the selected privacy policy")
            return when (rule) {
                Rule.LINE, Rule.SUB_PHONE, Rule.NUMBER -> {
                    // System enforcement includes AppOps, carrier privileges and differences
                    // between Android releases. Do not infer it from a cached permission bit.
                    val supplied = original() as String?
                    if (supplied.isNullOrEmpty()) {
                        outcome = Outcome.MISSING
                        supplied
                    } else if (policy.phone != PhoneMode.CUSTOM || p.phone.isEmpty()) {
                        outcome = Outcome.EMPTY
                        ""
                    } else p.phone
                }
                Rule.LAST -> {
                    val input = original() as Location?
                    if (input == null) {
                        outcome = Outcome.MISSING
                        null
                    } else rawLocation.original { location(input) }
                }
                Rule.LAT, Rule.LON, Rule.ACCURACY -> when (policy.location) {
                    PositionMode.CUSTOM -> binding.replace(arg)
                    PositionMode.COARSE -> when (rule) {
                        Rule.ACCURACY -> policy.grid.accuracy(original() as Float)
                        Rule.LAT -> policy.grid.snap(original() as Double, 90.0)
                        else -> policy.grid.snap(original() as Double, 180.0)
                    }
                    else -> if (rule == Rule.ACCURACY) 20_000_000f else 0.0
                }
                else -> binding.replace(arg) ?: original()
            }
        } catch (e: SecurityException) {
            if (!policy.blocks(rule)) outcome = Outcome.DENIED
            throw e
        } catch (e: Throwable) {
            outcome = Outcome.FAILED
            throw e
        } finally {
            record(rule, outcome)
        }
    }

    // Avoid copying extras, altitude, bearing or other fields from the real fix.
    private fun location(input: Location): Location? {
        if (policy.location == PositionMode.EMPTY || policy.location == PositionMode.DENY) return null
        val coarse = policy.location == PositionMode.COARSE
        return Location(input.provider).apply {
            latitude = if (coarse) policy.grid.snap(input.latitude, 90.0) else point.lat
            longitude = if (coarse) policy.grid.snap(input.longitude, 180.0) else point.lon
            accuracy = if (coarse) policy.grid.accuracy(input.accuracy) else meters
            time = input.time
            elapsedRealtimeNanos = input.elapsedRealtimeNanos
        }
    }
}
