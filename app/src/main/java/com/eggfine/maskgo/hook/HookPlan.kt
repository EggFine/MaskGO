package com.eggfine.maskgo.hook

import android.app.LocaleManager
import android.content.res.Configuration
import android.icu.util.TimeZone as IcuZone
import android.icu.util.ULocale
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.LocaleList
import android.telephony.ServiceState
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.eggfine.maskgo.Profile
import com.eggfine.maskgo.Group
import com.eggfine.maskgo.Rule
import com.eggfine.maskgo.systemProperties
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** A null rule denotes a shared property reader, resolved per key by AccessPolicy. */
class Binding(
    val rule: Rule?, val owner: String, val method: String, val parameters: List<Class<*>>,
    val replace: (Any?) -> Any?,
) {
    val id = "$owner.$method(" + parameters.joinToString(",") { it.name } + ")"
}

// Prepare results once, before installing any framework interceptors. The hot path
// neither consults the service nor resolves a locale or zone through a hooked API.
fun plan(p: Profile, sdk: Int = Build.VERSION.SDK_INT): List<Binding> = buildList {
    val tel = TelephonyManager::class.java.name
    val sub = SubscriptionInfo::class.java.name
    val subscriptions = SubscriptionManager::class.java.name
    val service = ServiceState::class.java.name
    val position = Location::class.java.name
    val numeric = p.mcc + p.mnc
    val coords = requireNotNull(p.point)
    val meters = p.accuracy.toFloat()
    val locale = Locale.forLanguageTag(p.language)

    fun constant(rule: Rule, owner: String, method: String, result: Any, slot: Boolean = false) {
        if (rule !in p.rules || sdk < rule.minSdk) return
        val out = if (p.privacy.blanksOperator && rule !in setOf(Rule.LINE, Rule.NUMBER, Rule.NO_ROAMING)
            && rule.group in setOf(Group.PHONE, Group.SIM, Group.SERVICE)
        ) if (result is Int) 0 else "" else result
        add(Binding(rule, owner, method, emptyList()) { out })
        if (slot) add(Binding(rule, owner, method, listOf(Integer.TYPE)) { out })
    }

    constant(Rule.SIM_ISO, tel, "getSimCountryIso", p.iso, true)
    constant(Rule.NET_ISO, tel, "getNetworkCountryIso", p.iso, true)
    constant(Rule.SIM_CODE, tel, "getSimOperator", numeric, true)
    constant(Rule.NET_CODE, tel, "getNetworkOperator", numeric)
    constant(Rule.SIM_NAME, tel, "getSimOperatorName", p.sim, true)
    constant(Rule.NET_NAME, tel, "getNetworkOperatorName", p.network)
    constant(Rule.LINE, tel, "getLine1Number", p.phone)
    constant(Rule.SIM_CARRIER, tel, "getSimCarrierIdName", p.sim)
    constant(Rule.SPECIFIC_CARRIER, tel, "getSimSpecificCarrierIdName", p.sim)
    if (Rule.SUB_PHONE in p.rules) {
        for (arity in 1..2) {
            add(Binding(Rule.SUB_PHONE, subscriptions, "getPhoneNumber", List(arity) { Integer.TYPE }) { p.phone })
        }
    }
    constant(Rule.SERVICE_CODE, service, "getOperatorNumeric", numeric)
    constant(Rule.SERVICE_NAME, service, "getOperatorAlphaLong", p.network)
    constant(Rule.SERVICE_NAME, service, "getOperatorAlphaShort", p.network)
    if (Rule.NO_ROAMING in p.rules) {
        constant(Rule.NO_ROAMING, service, "getRoaming", false)
        constant(Rule.NO_ROAMING, tel, "isNetworkRoaming", false)
        add(Binding(Rule.NO_ROAMING, subscriptions, "isNetworkRoaming", listOf(Integer.TYPE)) { false })
    }
    constant(Rule.COUNTRY, sub, "getCountryIso", p.iso)
    constant(Rule.CARRIER, sub, "getCarrierName", p.sim)
    constant(Rule.DISPLAY, sub, "getDisplayName", p.sim)
    constant(Rule.NUMBER, sub, "getNumber", p.phone)
    constant(Rule.MCC, sub, "getMcc", p.mcc.toInt())
    constant(Rule.MCC, sub, "getMccString", p.mcc)
    constant(Rule.MNC, sub, "getMnc", p.mnc.toInt())
    constant(Rule.MNC, sub, "getMncString", p.mnc)

    constant(Rule.LAT, position, "getLatitude", coords.lat)
    constant(Rule.LON, position, "getLongitude", coords.lon)
    constant(Rule.ACCURACY, position, "getAccuracy", meters)
    if (Rule.LAST in p.rules) {
        // The actual Location can only be transformed after Android grants the read.
        add(Binding(Rule.LAST, LocationManager::class.java.name, "getLastKnownLocation", listOf(String::class.java)) { null })
    }

    // Both presence and value accessors are independent Android entry points.
    // Never mutate the caller's Location or its provider, flags or timestamps.
    fun absent(rule: Rule, has: String, get: String, zero: Number) {
        constant(rule, position, has, false)
        constant(rule, position, get, zero)
    }
    absent(Rule.ALTITUDE, "hasAltitude", "getAltitude", 0.0)
    absent(Rule.ALTITUDE, "hasVerticalAccuracy", "getVerticalAccuracyMeters", 0f)
    absent(Rule.SEA_LEVEL, "hasMslAltitude", "getMslAltitudeMeters", 0.0)
    absent(Rule.SEA_LEVEL, "hasMslAltitudeAccuracy", "getMslAltitudeAccuracyMeters", 0f)
    absent(Rule.SPEED, "hasSpeed", "getSpeed", 0f)
    absent(Rule.SPEED, "hasSpeedAccuracy", "getSpeedAccuracyMetersPerSecond", 0f)
    absent(Rule.BEARING, "hasBearing", "getBearing", 0f)
    absent(Rule.BEARING, "hasBearingAccuracy", "getBearingAccuracyDegrees", 0f)

    if (Rule.TIME_ZONE in p.rules) {
        val zone = TimeZone.getTimeZone(p.zone)
        add(Binding(Rule.TIME_ZONE, TimeZone::class.java.name, "getDefault", emptyList()) { zone.clone() })
    }
    if (Rule.ZONE_ID in p.rules) {
        constant(Rule.ZONE_ID, ZoneId::class.java.name, "systemDefault", ZoneId.of(p.zone))
    }
    if (Rule.ICU_ZONE in p.rules) {
        val zone = IcuZone.getTimeZone(p.zone)
        add(Binding(Rule.ICU_ZONE, IcuZone::class.java.name, "getDefault", emptyList()) { zone.cloneAsThawed() })
    }
    if (Rule.DEFAULT_LOCALE in p.rules) {
        constant(Rule.DEFAULT_LOCALE, Locale::class.java.name, "getDefault", locale)
        add(Binding(Rule.DEFAULT_LOCALE, Locale::class.java.name, "getDefault", listOf(Locale.Category::class.java)) { locale })
    }
    val locales = LocaleList(locale)
    constant(Rule.CONFIG_LOCALE, Configuration::class.java.name, "getLocales", locales)
    constant(Rule.LOCALE_LIST, LocaleList::class.java.name, "getDefault", locales)
    constant(Rule.LOCALE_LIST, LocaleList::class.java.name, "getAdjustedDefault", locales)
    constant(Rule.SYSTEM_LANGUAGES, LocaleManager::class.java.name, "getSystemLocales", locales)
    constant(Rule.APP_LANGUAGES, LocaleManager::class.java.name, "getApplicationLocales", locales)
    if (Rule.ICU_LOCALE in p.rules) {
        val icu = ULocale.forLocale(locale)
        constant(Rule.ICU_LOCALE, ULocale::class.java.name, "getDefault", icu)
        add(Binding(Rule.ICU_LOCALE, ULocale::class.java.name, "getDefault", listOf(ULocale.Category::class.java)) { icu })
    }

    val properties = p.systemProperties()
    if (properties.isNotEmpty()) {
        for (arity in 1..2) {
            add(Binding(null, "android.os.SystemProperties", "get", List(arity) { String::class.java }) { key ->
                if (key is String) properties[key] else null
            })
        }
    }
}
