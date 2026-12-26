package com.eggfine.maskgo

/** An action template never includes the source app's number, region or coordinates. */
data class Strategy(val rules: Set<Rule>, val privacy: Privacy) {
    fun applyTo(target: Profile) = target.copy(rules = rules, privacy = privacy)

    fun encode(): String {
        require(!privacy.auditOnly || privacy.audit)
        return listOf(
            rules.sortedBy { it.name }.joinToString(",") { it.name },
            privacy.phone.name, privacy.location.name, privacy.operator.name,
            privacy.grid.name, privacy.audit.toString(), privacy.auditOnly.toString(),
        ).joinToString("\t")
    }

    companion object {
        const val MAX_TEMPLATES = 32
        fun validName(name: String) = name.length in 1..24 && name == name.trim() &&
            name.none { it.isISOControl() || it.code == 0x00B7 } && name !in presets && name != "自定义" && name != "复制默认策略"

        fun decode(raw: String?): Strategy? {
            if (raw == null || raw.length > 2048) return null
            val fields = raw.split('\t')
            if (fields.size != 7) return null
            return runCatching {
                val rules = if (fields[0].isEmpty()) emptySet() else fields[0].split(',').map { Rule.valueOf(it) }.toSet()
                val privacy = Privacy(
                    PhoneMode.valueOf(fields[1]), PositionMode.valueOf(fields[2]), OperatorMode.valueOf(fields[3]),
                    Grid.valueOf(fields[4]), fields[5].toBooleanStrict(), fields[6].toBooleanStrict(),
                )
                require(!privacy.auditOnly || privacy.audit)
                Strategy(rules, privacy)
            }.getOrNull()
        }
    }
}

val Profile.strategy get() = Strategy(rules, privacy)

// Present one switch per data category. No method is silently shared by two switches.
object Categories {
    val position = Rule.byGroup.getValue(Group.POSITION).toSet()
    val motion = Rule.byGroup.getValue(Group.MOTION).toSet()
    val numbers = setOf(Rule.LINE, Rule.NUMBER, Rule.SUB_PHONE)
    val sim = setOf(Rule.SIM_ISO, Rule.SIM_CODE, Rule.SIM_NAME, Rule.SIM_CARRIER, Rule.SPECIFIC_CARRIER,
        Rule.COUNTRY, Rule.CARRIER, Rule.DISPLAY, Rule.MCC, Rule.MNC)
    val network = setOf(Rule.NET_ISO, Rule.NET_CODE, Rule.NET_NAME, Rule.SERVICE_CODE, Rule.SERVICE_NAME,
        Rule.PROP_ISO, Rule.PROP_CODE, Rule.PROP_NAME)
    val zone = Rule.byGroup.getValue(Group.ZONE).toSet() + Rule.PROP_ZONE
    val language = Rule.byGroup.getValue(Group.LANGUAGE).toSet() + Rule.PROP_LOCALE
}

val presets: Map<String, Strategy> = with(Categories) {
    val basic = numbers + sim + network
    val place = position + motion
    linkedMapOf(
        "仅审计" to Strategy(Rule.all, Privacy(auditOnly = true)),
        "基础保护" to Strategy(basic, Privacy(phone = PhoneMode.EMPTY, operator = OperatorMode.EMPTY)),
        "位置保护" to Strategy(place, Privacy(location = PositionMode.COARSE)),
        "严格保护" to Strategy(basic + place, Privacy(phone = PhoneMode.DENY, location = PositionMode.DENY,
            operator = OperatorMode.EMPTY)),
    )
}

fun Settings.templateName(profile: Profile): String {
    val strategy = profile.strategy
    return templates.entries.firstOrNull { it.value == strategy }?.key
        ?: presets.entries.firstOrNull { it.value == strategy }?.key
        ?: if (profile.privacy.auditOnly) "仅审计（自选规则）" else "自定义"
}

fun Settings.applyStrategy(targets: Set<String?>, strategy: Strategy): Settings {
    require(targets.isNotEmpty())
    val updated = apps.toMutableMap()
    for (pkg in targets.filterNotNull()) {
        require(Targets.allowed(pkg))
        updated[pkg] = strategy.applyTo(profile(pkg))
    }
    return copy(global = if (null in targets) strategy.applyTo(global) else global, apps = updated)
}
