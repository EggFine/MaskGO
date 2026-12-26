package com.eggfine.maskgo

import kotlin.math.round

enum class PhoneMode(val title: String) {
    CUSTOM("自定义号码"), EMPTY("返回空值"), DENY("禁止读取"),
}

enum class PositionMode(val title: String) {
    CUSTOM("自定义位置"), COARSE("降低精度"), EMPTY("返回空值"), DENY("禁止读取"),
}

enum class OperatorMode(val title: String) {
    CUSTOM("按地区方案"), EMPTY("返回空值"),
}

enum class Grid(val km: Int) {
    LOCAL(1), DISTRICT(5), CITY(10);

    // A deterministic angular grid, not a distance guarantee. Longitude
    // spacing in metres decreases toward the poles.
    fun snap(value: Double, limit: Double): Double {
        if (!value.isFinite()) return 0.0
        val step = km / 111.0
        return (round(value / step) * step).coerceIn(-limit, limit)
    }
    fun accuracy(input: Float): Float = maxOf(km * 1000f, input.takeIf { it.isFinite() } ?: 0f)
}

data class Privacy(
    val phone: PhoneMode = PhoneMode.CUSTOM,
    val location: PositionMode = PositionMode.CUSTOM,
    val operator: OperatorMode = OperatorMode.CUSTOM,
    val grid: Grid = Grid.DISTRICT,
    val audit: Boolean = true,
    val auditOnly: Boolean = false,
) {
    val blanksOperator get() = operator == OperatorMode.EMPTY

    fun blocks(rule: Rule) = !auditOnly && when (rule) {
        Rule.LINE, Rule.SUB_PHONE -> phone == PhoneMode.DENY
        Rule.LAST -> location == PositionMode.DENY
        else -> false
    }
}

enum class Outcome(val title: String) {
    REPLACED("已替换"), EMPTY("空值"), BLOCKED("策略拒绝"), COARSE("降低精度"),
    DENIED("系统拒绝"), MISSING("原值为空"), FAILED("调用异常"), OBSERVED("仅审计"),
}

fun propertyRule(name: String): Rule? = when (name) {
    "persist.sys.timezone" -> Rule.PROP_ZONE
    "persist.sys.locale" -> Rule.PROP_LOCALE
    "gsm.sim.operator.iso-country", "gsm.operator.iso-country" -> Rule.PROP_ISO
    "gsm.sim.operator.numeric", "gsm.operator.numeric" -> Rule.PROP_CODE
    "gsm.sim.operator.alpha", "gsm.operator.alpha" -> Rule.PROP_NAME
    else -> null
}

fun Privacy.outcome(rule: Rule): Outcome = when {
    auditOnly -> Outcome.OBSERVED
    blocks(rule) -> Outcome.BLOCKED
    rule == Rule.LINE || rule == Rule.NUMBER || rule == Rule.SUB_PHONE ->
        if (phone != PhoneMode.CUSTOM) Outcome.EMPTY else Outcome.REPLACED
    rule.group == Group.POSITION -> when (location) {
        PositionMode.COARSE -> Outcome.COARSE
        PositionMode.CUSTOM -> Outcome.REPLACED
        else -> Outcome.EMPTY
    }
    rule.group == Group.MOTION -> Outcome.EMPTY
    blanksOperator && rule != Rule.NO_ROAMING && (rule.group == Group.SIM || rule.group == Group.PHONE ||
        rule.group == Group.SERVICE || rule == Rule.PROP_ISO || rule == Rule.PROP_NAME || rule == Rule.PROP_CODE) -> Outcome.EMPTY
    else -> Outcome.REPLACED
}
