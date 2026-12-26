package com.eggfine.maskgo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*
import com.eggfine.maskgo.R
import java.util.Locale

private fun flag(iso: String) = iso.uppercase(Locale.ROOT).map { Character.toChars(it.code + 0x1F1A5).concatToString() }.joinToString("")

@Composable
fun ProfilePage(store: MaskApplication, go: (Int) -> Unit) {
    val p = store.profile
    val focus = LocalFocusManager.current
    var regionSheet by rememberSaveable { mutableStateOf(false) }
    var citySheet by rememberSaveable { mutableStateOf(false) }
    var privacySheet by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var undo by remember(store.selected) { mutableStateOf<Profile?>(null) }
    var preview by remember(store.selected) { mutableStateOf<Point?>(null) }
    fun replace(next: Profile) {
        focus.clearFocus()
        undo = p
        store.edit(next)
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Image(painterResource(R.drawable.orbit), null, Modifier.size(40.dp).background(Color(0xFF072C36), CircleShape))
        ShadowText("MaskGO", Modifier.weight(1f), style = Shadow.type.display.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold))
        Status(store, go)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TargetButton(store, go, Modifier.weight(1f))
        if (undo != null) ShadowIconButton("撤销替换", onClick = {
            undo?.let { store.edit(it.copy(privacy = p.privacy, rules = p.rules)) }
            undo = null
        }) { Glyph(Symbol.Undo, size = 18.dp) }
        Box(Modifier.heightIn(min = 48.dp).shadowAction { replace(regions.random().create(p)) },
            contentAlignment = Alignment.Center) {
            Row(
                Modifier.background(Shadow.colors.accent, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Glyph(Symbol.Shuffle, Shadow.colors.onAccent, 17.dp)
                ShadowText("随机生成", style = Shadow.type.label.copy(fontWeight = FontWeight.SemiBold), color = Shadow.colors.onAccent)
            }
        }
    }

    PolicyCard(store) { privacySheet = true }
    if (privacySheet) PolicySheet(store) { privacySheet = false }

    ShadowCard {
        Row(
            Modifier.fillMaxWidth().shadowAction { regionSheet = true }.padding(horizontal = 17.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShadowText(flag(p.iso), style = Shadow.type.display.copy(fontSize = 34.sp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ShadowText(p.region?.name ?: "自定义地区", style = Shadow.type.title)
                    Note(p.iso.uppercase(Locale.ROOT))
                }
                Note("${p.zone}（${p.language}）")
            }
            Glyph(Symbol.Next, Shadow.colors.muted, 17.dp)
        }
        Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WorldMap(
                p.point ?: store.settings.profile(store.selected).point!!, preview,
                onPreview = { preview = it }, commit = { replace(p.move(it)) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Input("纬度", preview?.latitude ?: p.lat, Modifier.weight(1f), KeyboardType.Decimal) {
                    store.edit(p.copy(lat = it.replace(',', '.')), true)
                }
                Input("经度", preview?.longitude ?: p.lon, Modifier.weight(1f), KeyboardType.Decimal) {
                    store.edit(p.copy(lon = it.replace(',', '.')), true)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.weight(1f).shadowAction { citySheet = true }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(Symbol.Pin, size = 17.dp)
                val city = cities.entries.firstOrNull { it.value == p.point }?.key
                ShadowText(city ?: "城市选点", style = Shadow.type.label, color = Shadow.colors.accent)
                Glyph(Symbol.Down, size = 13.dp)
            }
            Note(if (p.privacy.location == PositionMode.CUSTOM) "点按或拖动地图选点" else "当前策略不使用预设坐标")
        }
    }

    val error = p.error()
    if (error != null) {
        ShadowCard {
            ShadowRow("修改未保存", subtitle = error, trailing = {
                ShadowChip("恢复", onClick = { focus.clearFocus(); store.discard() })
            })
        }
    }

    ShadowCard {
        Row(Modifier.padding(start = 16.dp, top = 10.dp, end = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Glyph(Symbol.Sim)
            ShadowText(p.sim.ifBlank { "运营商" }, Modifier.weight(1f), maxLines = 1)
            Note("MCC ${p.mcc}   MNC ${p.mnc}")
        }
        Row(Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Input(if (p.privacy.phone == PhoneMode.CUSTOM) "手机号码" else "预设号码（当前未使用）", p.phone, Modifier.weight(1f), KeyboardType.Phone, "留空返回空字符串") {
                store.edit(p.copy(phone = it), true)
            }
            ShadowIconButton("重新生成号码", onClick = {
                replace(p.copy(phone = (p.region ?: regions.first()).number()))
            }) { Glyph(Symbol.Refresh, size = 19.dp) }
        }
        ShadowDisclosure("运营商、语言与精度", advanced, { advanced = it }) {
            Column(Modifier.padding(horizontal = 10.dp).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Input("MCC", p.mcc, Modifier.weight(1f), KeyboardType.Number) { store.edit(p.copy(mcc = it), true) }
                    Input("MNC", p.mnc, Modifier.weight(1f), KeyboardType.Number) { store.edit(p.copy(mnc = it), true) }
                }
                Input("SIM 运营商", p.sim) { store.edit(p.copy(sim = it), true) }
                Input("网络运营商", p.network) { store.edit(p.copy(network = it), true) }
                Input("时区", p.zone, hint = "Asia/Shanghai") { store.edit(p.copy(zone = it), true) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Input("语言与地区", p.language, Modifier.weight(1f)) { store.edit(p.copy(language = it), true) }
                    Input("精度（米）", p.accuracy, Modifier.weight(1f), KeyboardType.Decimal) {
                        store.edit(p.copy(accuracy = it.replace(',', '.')), true)
                    }
                }
                p.error()?.let { Note(it, Modifier.padding(horizontal = 6.dp), true) }
            }
        }
    }
    ShadowCard(onClick = { go(1) }) {
        ShadowRow("替换规则", subtitle = "已选 ${p.enabledCount} / ${availableRules.size} 项",
            leading = { Badge(Symbol.Tune) }, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
    }
    Note(if (store.framework.status == Connection.SYNCED)
        "有效修改会自动同步。请强行停止并重新打开目标应用。" else
        "有效修改会保存在本机。连接 LSPosed 后才能对勾选的应用生效。", Modifier.padding(horizontal = 5.dp))

    if (regionSheet) RegionSheet(p, { regionSheet = false }) { next ->
        regionSheet = false
        replace(next)
    }
    if (citySheet) CitySheet({ citySheet = false }) {
        citySheet = false
        replace(p.move(it))
    }
}

@Composable
private fun RegionSheet(p: Profile, close: () -> Unit, choose: (Profile) -> Unit) {
    var keep by rememberSaveable { mutableStateOf(false) }
    val search = rememberTextFieldState()
    val q = search.text.toString().trim()
    ShadowSheet("选择地区", "关闭", close) {
        ShadowSearchField(search, "地区、城市、区号或运营商", "清空", Modifier.padding(horizontal = 15.dp, vertical = 6.dp))
        ShadowSwitchRow("保留当前号码和坐标", keep, { keep = it }, subtitle = "关闭时会一并生成新号码和城市附近的坐标")
        val filtered = regions.filter { "${it.name} ${it.city} ${it.prefix} ${it.carrier} ${it.iso} ${it.zone} ${it.numeric}".contains(q, true) }
        if (filtered.isEmpty()) ShadowRow("没有匹配的地区")
        filtered.forEach { region ->
            ShadowOptionRow(region.name, region.iso == p.iso, { choose(region.create(p, keep)) },
                subtitle = "${region.city}，${region.carrier}（${region.prefix.takeIf { region.iso != "cn" } ?: "+86"}）",
                leading = { ShadowText(flag(region.iso), style = Shadow.type.title) })
        }
    }
}

@Composable
private fun CitySheet(close: () -> Unit, choose: (Point) -> Unit) {
    val search = rememberTextFieldState()
    val q = search.text.toString().trim()
    ShadowSheet("城市选点", "关闭", close) {
        ShadowSearchField(search, "搜索城市", "清空", Modifier.padding(horizontal = 15.dp, vertical = 6.dp))
        Note("仅修改经纬度，地区和运营商保持不变。", Modifier.padding(horizontal = 20.dp, vertical = 7.dp))
        val matches = cities.filterKeys { it.contains(q, true) }
        if (matches.isEmpty()) ShadowRow("没有匹配的城市")
        matches.forEach { (name, point) ->
            ShadowRow(name, subtitle = "${point.latitude}, ${point.longitude}", onClick = { choose(point) },
                leading = { Glyph(Symbol.Pin) })
        }
    }
}
