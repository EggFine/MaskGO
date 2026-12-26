package com.eggfine.maskgo

import java.time.ZoneId
import java.util.Locale

private val supportedZones by lazy { ZoneId.getAvailableZoneIds() }
private val decimal = Regex("""[+-]?(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)""")
private val tel = Regex("""\+?[0-9][0-9 ()-]{0,23}""")
private val carrierCode = Regex("[0-9]{2,3}")
private val isoCode = Regex("[a-z]{2}")
private val localeTag = Regex("[a-zA-Z]{2,3}(-[a-zA-Z]{4})?-[a-zA-Z]{2}")

fun coordinate(input: String, limit: Double): Double? =
    input.takeIf { it.length <= 18 && it.matches(decimal) }?.toDoubleOrNull()?.takeIf { it in -limit..limit }

private fun String.validCarrier() = length in 1..48 && isNotBlank() && none(Char::isISOControl)

data class Profile(
    val iso: String, val mcc: String, val mnc: String, val sim: String, val network: String,
    val zone: String, val language: String, val phone: String, val lat: String, val lon: String,
    val accuracy: String, val rules: Set<Rule>,
    val privacy: Privacy = Privacy(),
) {
    val point: Point? get() {
        return Point(coordinate(lat, 90.0) ?: return null, coordinate(lon, 180.0) ?: return null)
    }
    val region get() = regions.firstOrNull { it.iso == iso }
    fun move(p: Point) = copy(lat = p.latitude, lon = p.longitude)
    fun toggle(items: Set<Rule>, checked: Boolean) =
        copy(rules = if (checked) rules + items else rules - items)

    fun error(): String? = when {
        !iso.matches(isoCode) -> "国家码应为两位小写字母"
        coordinate(lat, 90.0) == null -> "纬度应在 −90 到 90 之间"
        coordinate(lon, 180.0) == null -> "经度应在 −180 到 180 之间"
        (coordinate(accuracy, 100000.0) ?: 0.0) < .1 -> "精度应在 0.1 到 100000 米之间"
        phone.isNotEmpty() && (!phone.matches(tel) || phone.count(Char::isDigit) > 15) ->
            "号码最多 15 位，可用 +、空格、括号和短横线，也可留空"
        mcc.length != 3 || !mcc.matches(carrierCode) -> "MCC 应为 3 位数字"
        !mnc.matches(carrierCode) -> "MNC 应为 2 或 3 位数字"
        !sim.validCarrier() || !network.validCarrier() -> "运营商名称应为 1 到 48 个可见字符"
        zone !in supportedZones && zone != "UTC" -> "请输入系统支持的时区，例如 Asia/Shanghai"
        !language.matches(localeTag) || Locale.forLanguageTag(language).country.isEmpty() ->
            "请输入语言和地区，例如 zh-CN 或 zh-Hant-HK"
        else -> null
    }

    // Every string field excludes control characters. One record is one atomic preferences value.
    fun encode(): String {
        require(error() == null)
        return listOf("3", iso, mcc, mnc, sim, network, zone, language, phone, lat, lon, accuracy,
            rules.sortedBy { it.name }.joinToString(",") { it.name },
            privacy.phone.name, privacy.location.name, privacy.operator.name,
            privacy.grid.name, privacy.audit.toString()).joinToString("\t")
    }

    companion object {
        fun decode(raw: String?): Profile? {
            if (raw == null || raw.length > 2048) return null
            val v = raw.split('\t')
            val privacy = when (v[0]) {
                "1", "2" -> if (v.size == 13) Privacy() else return null
                "3" -> if (v.size == 18) runCatching {
                    Privacy(PhoneMode.valueOf(v[13]), PositionMode.valueOf(v[14]), OperatorMode.valueOf(v[15]),
                        Grid.valueOf(v[16]), v[17].toBooleanStrict())
                }.getOrNull() ?: return null else return null
                else -> return null
            }
            val enabled = if (v[12].isEmpty()) emptySet() else v[12].split(',').mapTo(mutableSetOf()) { id ->
                Rule.entries.firstOrNull { it.name == id } ?: return null
            }
            // A v1 record only knew 26 options. Preserve every explicit old choice.
            // The next save uses v3 so disabled extensions stay disabled across restarts.
            val selected = if (v[0] == "1") enabled + Rule.extensions else enabled
            return Profile(v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], selected, privacy)
                .takeIf { it.error() == null }
        }
    }
}

object Targets {
    private val denied = setOf(
        "system", "android", "com.android.systemui", "com.android.phone", "com.android.settings",
        "com.eggfine.maskgo", "com.privacymask.xposed",
    )
    private val appId = Regex("""[a-zA-Z][A-Za-z0-9_]*(\.[a-zA-Z][A-Za-z0-9_]*)+""")
    fun allowed(pkg: String) = pkg.length <= 220 && pkg !in denied && pkg.matches(appId)
    fun accepts(pkg: String, process: String?, first: Boolean) =
        first && allowed(pkg) && process != null && (process == pkg || process.startsWith("$pkg:"))
}

data class Settings(
    val global: Profile, val apps: Map<String, Profile> = emptyMap(),
    val enabled: Boolean = true, val revision: Long = 1,
) {
    fun profile(pkg: String?): Profile = apps[pkg] ?: global
    fun change(pkg: String?, profile: Profile): Settings {
        if (pkg == null) return copy(global = profile)
        require(Targets.allowed(pkg))
        return copy(apps = apps + (pkg to profile))
    }

    fun values(): Map<String, String> = buildMap {
        put(DEFAULT, global.encode())
        put(ENABLED, enabled.toString())
        put(REVISION, revision.toString())
        for ((pkg, p) in apps) put(PREFIX + pkg, p.encode())
    }

    companion object {
        const val GROUP = "maskgo_v1"
        private const val DEFAULT = "default"
        private const val PREFIX = "app."
        private const val ENABLED = "enabled"
        const val REVISION = "revision"

        // On the hook path only parse this package's profile. A corrupt override never
        // accidentally enables a different profile.
        fun forTarget(values: Map<String, *>, pkg: String): Profile? {
            if (!Targets.allowed(pkg) || values[ENABLED] != "true") return null
            val key = if (PREFIX + pkg in values) PREFIX + pkg else DEFAULT
            return Profile.decode(values[key] as? String)
        }

        fun read(values: Map<String, *>): Settings? {
            val global = Profile.decode(values[DEFAULT] as? String) ?: return null
            val enabled = (values[ENABLED] as? String)?.toBooleanStrictOrNull() ?: return null
            val version = (values[REVISION] as? String)?.toLongOrNull()?.takeIf { it in 1 until Long.MAX_VALUE } ?: return null
            val apps = mutableMapOf<String, Profile>()
            for ((key, value) in values) {
                if (!key.startsWith(PREFIX)) continue
                val pkg = key.removePrefix(PREFIX)
                if (!Targets.allowed(pkg)) return null
                apps[pkg] = Profile.decode(value as? String) ?: return null
            }
            return Settings(global, apps, enabled, version)
        }
    }
}
