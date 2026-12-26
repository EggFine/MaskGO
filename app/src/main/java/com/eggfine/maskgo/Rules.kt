package com.eggfine.maskgo

enum class Group(val title: String, val api: String) {
    PHONE("电话与网络", "TelephonyManager"),
    SIM("订阅信息", "SubscriptionInfo、SubscriptionManager"),
    SERVICE("网络注册信息", "ServiceState、TelephonyManager、SubscriptionManager"),
    POSITION("位置", "Location、LocationManager"),
    MOTION("海拔与运动", "Location"),
    ZONE("时区", "TimeZone、ZoneId、ICU"),
    LANGUAGE("语言与地区", "Locale、Configuration、LocaleList、LocaleManager、ICU"),
    PROPERTIES("系统属性", "SystemProperties"),
}

// Names are persistent identifiers. Do not serialize enum ordinals.
enum class Rule(
    val group: Group, val title: String, val api: String,
    val extension: Boolean = false, val minSdk: Int = 33,
) {
    SIM_ISO(Group.PHONE, "SIM 国家码", "getSimCountryIso"),
    NET_ISO(Group.PHONE, "网络国家码", "getNetworkCountryIso"),
    SIM_CODE(Group.PHONE, "SIM 运营商代码", "getSimOperator"),
    NET_CODE(Group.PHONE, "网络运营商代码", "getNetworkOperator"),
    SIM_NAME(Group.PHONE, "SIM 运营商名称", "getSimOperatorName"),
    NET_NAME(Group.PHONE, "网络运营商名称", "getNetworkOperatorName"),
    LINE(Group.PHONE, "本机号码", "getLine1Number"),
    SIM_CARRIER(Group.PHONE, "SIM 运营商标识名称", "getSimCarrierIdName", extension = true),
    SPECIFIC_CARRIER(Group.PHONE, "细分运营商名称", "getSimSpecificCarrierIdName", extension = true),

    COUNTRY(Group.SIM, "订阅国家码", "getCountryIso"),
    CARRIER(Group.SIM, "运营商名称", "getCarrierName"),
    DISPLAY(Group.SIM, "SIM 显示名称", "getDisplayName"),
    NUMBER(Group.SIM, "订阅号码", "getNumber"),
    MCC(Group.SIM, "移动国家码", "getMcc、getMccString"),
    MNC(Group.SIM, "移动网络码", "getMnc、getMncString"),
    SUB_PHONE(Group.SIM, "按订阅读取号码", "getPhoneNumber(int)\ngetPhoneNumber(int, int)", extension = true),

    SERVICE_CODE(Group.SERVICE, "注册网络代码", "getOperatorNumeric", extension = true),
    SERVICE_NAME(Group.SERVICE, "注册网络长短名称", "getOperatorAlphaLong、getOperatorAlphaShort", extension = true),
    NO_ROAMING(Group.SERVICE, "报告为非漫游", "getRoaming、isNetworkRoaming、isNetworkRoaming(int)", extension = true),

    LAT(Group.POSITION, "纬度", "getLatitude"),
    LON(Group.POSITION, "经度", "getLongitude"),
    ACCURACY(Group.POSITION, "定位精度", "getAccuracy"),
    LAST(Group.POSITION, "上次已知位置", "getLastKnownLocation"),

    ALTITUDE(Group.MOTION, "隐藏椭球高度和垂直精度", "hasAltitude、getAltitude\nhasVerticalAccuracy、getVerticalAccuracyMeters", extension = true),
    SEA_LEVEL(Group.MOTION, "隐藏海平面高度和精度", "hasMslAltitude、getMslAltitudeMeters\nhasMslAltitudeAccuracy、getMslAltitudeAccuracyMeters", extension = true, minSdk = 34),
    SPEED(Group.MOTION, "隐藏速度和精度", "hasSpeed、getSpeed\nhasSpeedAccuracy、getSpeedAccuracyMetersPerSecond", extension = true),
    BEARING(Group.MOTION, "隐藏行进方向和精度", "hasBearing、getBearing\nhasBearingAccuracy、getBearingAccuracyDegrees", extension = true),

    TIME_ZONE(Group.ZONE, "默认时区", "TimeZone.getDefault"),
    ZONE_ID(Group.ZONE, "系统时区", "ZoneId.systemDefault"),
    ICU_ZONE(Group.ZONE, "ICU 默认时区", "android.icu.util.TimeZone.getDefault", extension = true),
    DEFAULT_LOCALE(Group.LANGUAGE, "默认语言与地区", "Locale.getDefault"),
    CONFIG_LOCALE(Group.LANGUAGE, "应用资源语言", "Configuration.getLocales"),
    LOCALE_LIST(Group.LANGUAGE, "默认及调整后的语言列表", "LocaleList.getDefault、getAdjustedDefault", extension = true),
    SYSTEM_LANGUAGES(Group.LANGUAGE, "系统语言列表", "LocaleManager.getSystemLocales", extension = true),
    APP_LANGUAGES(Group.LANGUAGE, "当前应用语言列表", "LocaleManager.getApplicationLocales", extension = true),
    ICU_LOCALE(Group.LANGUAGE, "ICU 语言与格式", "ULocale.getDefault、getDefault(Category)", extension = true),

    PROP_ZONE(Group.PROPERTIES, "时区属性", "persist.sys.timezone"),
    PROP_LOCALE(Group.PROPERTIES, "语言属性", "persist.sys.locale"),
    PROP_ISO(Group.PROPERTIES, "国家码属性", "gsm.operator.iso-country\ngsm.sim.operator.iso-country"),
    PROP_CODE(Group.PROPERTIES, "运营商代码属性", "gsm.operator.numeric\ngsm.sim.operator.numeric"),
    PROP_NAME(Group.PROPERTIES, "运营商名称属性", "gsm.operator.alpha\ngsm.sim.operator.alpha");

    companion object {
        val all = entries.toSet()
        val extensions = entries.filter { it.extension }.toSet()
        val byGroup = entries.groupBy { it.group }
        fun supported(sdk: Int) = entries.filter { sdk >= it.minSdk }.toSet()
    }
}

fun Profile.systemProperties(): Map<String, String> = buildMap {
    if (Rule.PROP_ZONE in rules) put("persist.sys.timezone", zone)
    if (Rule.PROP_LOCALE in rules) put("persist.sys.locale", language)
    for (prefix in listOf("gsm.operator.", "gsm.sim.operator.")) {
        if (Rule.PROP_ISO in rules) put(prefix + "iso-country", if (privacy.blanksOperator) "" else iso)
        if (Rule.PROP_CODE in rules) put(prefix + "numeric", if (privacy.blanksOperator) "" else mcc + mnc)
        if (Rule.PROP_NAME in rules) put(prefix + "alpha", if (privacy.blanksOperator) "" else if (prefix == "gsm.operator.") network else sim)
    }
}
