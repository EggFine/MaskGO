package com.eggfine.maskgo

import java.util.Locale
import kotlin.random.Random

data class Point(val lat: Double, val lon: Double) {
    val latitude get() = "%.6f".format(Locale.ROOT, lat)
    val longitude get() = "%.6f".format(Locale.ROOT, lon)
}

data class Region(
    val iso: String, val name: String, val city: String, val center: Point,
    val numeric: String, val carrier: String, val zone: String, val lang: String,
    val prefix: String, val digits: Int = 9,
) {
    fun number(rng: Random = Random.Default) = buildString {
        append(prefix)
        repeat(digits) { append(rng.nextInt(10)) }
    }

    // Keep the sample near the selected city instead of sampling a country's bounding box.
    fun nearby(rng: Random = Random.Default) = Point(
        center.lat + rng.nextDouble(-.009, .009), center.lon + rng.nextDouble(-.009, .009),
    )

    fun create(previous: Profile? = null, keep: Boolean = false, rng: Random = Random.Default): Profile {
        val point = nearby(rng)
        val old = previous.takeIf { keep }
        return Profile(
            iso, numeric.take(3), numeric.drop(3), carrier, carrier, zone,
            lang + "-" + iso.uppercase(Locale.ROOT), old?.phone ?: number(rng),
            old?.lat ?: point.latitude, old?.lon ?: point.longitude,
            previous?.accuracy ?: "15", previous?.rules ?: Rule.all, previous?.privacy ?: Privacy(),
        )
    }
}

val regions = listOf(
    Region("de", "德国", "柏林", Point(52.5200, 13.4050), "26201", "T-Mobile DE", "Europe/Berlin", "de", "+49"),
    Region("nl", "荷兰", "阿姆斯特丹", Point(52.3702, 4.8952), "20404", "Vodafone NL", "Europe/Amsterdam", "nl", "+31"),
    Region("fr", "法国", "巴黎", Point(48.8566, 2.3522), "20801", "Orange F", "Europe/Paris", "fr", "+33"),
    Region("gb", "英国", "伦敦", Point(51.5074, -0.1278), "23415", "Vodafone UK", "Europe/London", "en", "+44"),
    Region("it", "意大利", "罗马", Point(41.9028, 12.4964), "22201", "TIM", "Europe/Rome", "it", "+39"),
    Region("es", "西班牙", "马德里", Point(40.4168, -3.7038), "21401", "Vodafone ES", "Europe/Madrid", "es", "+34"),
    Region("tr", "土耳其", "伊斯坦布尔", Point(41.0350, 28.9770), "28601", "Turkcell", "Europe/Istanbul", "tr", "+90"),
    Region("ae", "阿联酋", "迪拜", Point(25.2048, 55.2708), "42402", "du", "Asia/Dubai", "ar", "+971"),
    Region("jp", "日本", "东京", Point(35.6812, 139.7671), "44010", "NTT DoCoMo", "Asia/Tokyo", "ja", "+81"),
    Region("ca", "加拿大", "多伦多", Point(43.6532, -79.3832), "30272", "Rogers", "America/Toronto", "en", "+1"),
    Region("us", "美国", "纽约", Point(40.7580, -73.9855), "310260", "T-Mobile US", "America/New_York", "en", "+1"),
    Region("ch", "瑞士", "苏黎世", Point(47.3769, 8.5417), "22801", "Swisscom", "Europe/Zurich", "de", "+41"),
    Region("cn", "中国大陆", "北京", Point(39.9042, 116.4074), "46000", "中国移动", "Asia/Shanghai", "zh", "+8613"),
    Region("hk", "中国香港", "香港", Point(22.3193, 114.1694), "45400", "CSL", "Asia/Hong_Kong", "zh", "+852", 8),
    Region("tw", "中国台湾", "台北", Point(25.0330, 121.5654), "46692", "中華電信", "Asia/Taipei", "zh", "+886"),
    Region("sg", "新加坡", "新加坡", Point(1.3048, 103.8318), "52501", "Singtel", "Asia/Singapore", "en", "+65", 8),
    Region("kr", "韩国", "首尔", Point(37.5665, 126.9780), "45005", "SK Telecom", "Asia/Seoul", "ko", "+82", 10),
    Region("au", "澳大利亚", "悉尼", Point(-33.8780, 151.2060), "50501", "Telstra", "Australia/Sydney", "en", "+61"),
    Region("in", "印度", "新德里", Point(28.6139, 77.2090), "40410", "Airtel", "Asia/Kolkata", "hi", "+91", 10),
    Region("br", "巴西", "圣保罗", Point(-23.5505, -46.6333), "72405", "Claro", "America/Sao_Paulo", "pt", "+55", 11),
)

val cities = regions.associate { it.city to it.center } + mapOf(
    "雷克雅未克" to Point(64.15, -21.94), "莫斯科" to Point(55.75, 37.62),
    "开罗" to Point(30.04, 31.24), "拉各斯" to Point(6.52, 3.38),
    "内罗毕" to Point(-1.29, 36.82), "开普敦" to Point(-33.92, 18.42),
    "雅加达" to Point(-6.21, 106.85), "墨西哥城" to Point(19.43, -99.13),
    "布宜诺斯艾利斯" to Point(-34.60, -58.38), "洛杉矶" to Point(34.05, -118.24),
    "上海" to Point(31.2304, 121.4737), "广州" to Point(23.1291, 113.2644),
    "深圳" to Point(22.5431, 114.0579), "杭州" to Point(30.2741, 120.1551),
)
