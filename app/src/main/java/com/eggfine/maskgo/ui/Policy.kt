package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*

@Composable
fun PolicyCard(store: MaskApplication, open: () -> Unit) {
    val policy = store.profile.privacy
    ShadowCard(onClick = open, emphasized = true) {
        ShadowRow("隐私策略", subtitle = "${policy.location.title}，${policy.phone.title}",
            leading = { Badge(Symbol.Shield) },
            trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
    }
}

@Composable
fun PolicySheet(store: MaskApplication, close: () -> Unit) {
    val p = store.profile.privacy
    fun change(next: Privacy) { store.edit(store.profile.copy(privacy = next)) }
    ShadowSheet("隐私策略", "关闭", close) {
        Note(store.selected ?: "默认方案，适用于未单独配置的应用", Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        ShadowSelectRow("位置", PositionMode.entries.map { it.title }, p.location.ordinal, "关闭",
            { change(p.copy(location = PositionMode.entries[it])) }, leading = { Glyph(Symbol.Pin) })
        if (p.location == PositionMode.COARSE) {
            ShadowSegments(Grid.entries.map { "${it.km} 公里" }, p.grid.ordinal,
                { change(p.copy(grid = Grid.entries[it])) }, Modifier.padding(horizontal = 17.dp))
        }
        Note(when (p.location) {
            PositionMode.CUSTOM -> "系统允许并返回位置时，使用方案中的坐标和精度。"
            PositionMode.COARSE -> "按网格取整，保留大致位置。网格标注为近似尺度，经度间距随纬度变化。"
            PositionMode.EMPTY -> "最后位置返回空值。单独读取坐标时返回零，精度标记为极低。"
            PositionMode.DENY -> "拒绝最后位置请求。已有位置对象的坐标按空值处理。"
        }, Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp))
        ShadowDivider()
        ShadowSelectRow("号码", PhoneMode.entries.map { it.title }, p.phone.ordinal, "关闭",
            { change(p.copy(phone = PhoneMode.entries[it])) }, leading = { Glyph(Symbol.Phone) })
        Note(when (p.phone) {
            PhoneMode.CUSTOM -> "系统已有号码时才使用预设号码。无数据时保留原来的空值。"
            PhoneMode.EMPTY -> "允许读取时返回空号码。"
            PhoneMode.DENY -> "拒绝读取本机和订阅号码，已有订阅对象的号码按空值处理。"
        }, Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp))
        ShadowDivider()
        ShadowSelectRow("运营商", OperatorMode.entries.map { it.title }, p.operator.ordinal, "关闭",
            { change(p.copy(operator = OperatorMode.entries[it])) }, leading = { Glyph(Symbol.Sim) })
        Note("涵盖国家码、运营商名称与代码。空值使用空字符串，数字字段返回零。",
            Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp))
        ShadowDivider()
        ShadowSwitchRow("记录访问统计", p.audit, { change(p.copy(audit = it)) },
            subtitle = "仅记录已选规则的次数、时间和处理结果。保留最近 7 天。", leading = { Glyph(Symbol.Pulse) })
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (p.location == PositionMode.DENY || p.phone == PhoneMode.DENY) {
                Note("禁止读取会抛出权限异常，未处理该异常的应用可能退出。", warn = true)
            }
            val disabled = setOf(Rule.LAT, Rule.LON, Rule.ACCURACY, Rule.LAST, Rule.NUMBER, Rule.LINE, Rule.SUB_PHONE) - store.profile.rules
            if (disabled.isNotEmpty()) Note("未启用的规则会放行，例如${disabled.first().title}。", warn = true)
            Note("策略只作用于选中的规则。更改自动保存，需重新启动目标应用。")
            ShadowButton("完成", Modifier.fillMaxWidth(), primary = true, onClick = close)
        }
    }
}
