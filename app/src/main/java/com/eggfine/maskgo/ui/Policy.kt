package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*

private enum class Category(val title: String, val icon: Symbol, val items: Set<Rule>) {
    POSITION("位置", Symbol.Pin, Categories.position),
    NUMBERS("手机号码", Symbol.Phone, Categories.numbers),
    OPERATOR("SIM 与运营商", Symbol.Sim, Categories.sim + Categories.network),
    MOTION("海拔与运动", Symbol.Layers, Categories.motion),
    ZONE("时区", Symbol.Clock, Categories.zone),
    LANGUAGE("语言与地区", Symbol.Globe, Categories.language);

    fun choices(p: Profile): List<Pair<String, String>> {
        if (p.privacy.auditOnly) return listOf("仅审计" to "只记录访问次数、时间与结果。")
        return when (this) {
            POSITION -> listOf(
                PositionMode.CUSTOM.title to "使用地区资料中的坐标和精度。",
                PositionMode.COARSE.title to "按网格取整，经度间距会随纬度变化。",
                PositionMode.EMPTY.title to "最后位置留空。单独读取坐标时返回零，精度标记为极低。",
                PositionMode.DENY.title to "拒绝最后位置请求。已有位置对象的坐标按空值处理。",
            )
            NUMBERS -> listOf(
                PhoneMode.CUSTOM.title to "仅在系统提供号码时使用预设值。",
                PhoneMode.EMPTY.title to "允许读取时返回空号码。",
                PhoneMode.DENY.title to "拒绝本机和订阅号码请求。已有订阅对象的号码留空。",
            )
            OPERATOR -> listOf(
                OperatorMode.CUSTOM.title to "采用地区资料中的国家码、运营商名称和代码。",
                OperatorMode.EMPTY.title to "文字字段留空，数字字段返回零。",
            )
            MOTION -> listOf("隐藏" to "隐藏海拔、速度、方向及对应的精度。")
            ZONE -> listOf("使用预设时区" to p.zone)
            LANGUAGE -> listOf("使用预设语言" to p.language)
        }
    }

    fun index(p: Profile): Int = when {
        items.none { it in p.rules && it in availableRules } -> -1
        p.privacy.auditOnly -> 0
        this == POSITION -> p.privacy.location.ordinal
        this == NUMBERS -> p.privacy.phone.ordinal
        this == OPERATOR -> p.privacy.operator.ordinal
        else -> 0
    }

    fun change(p: Profile, index: Int): Profile {
        if (index < 0) return p.toggle(items, false)
        val privacy = when {
            p.privacy.auditOnly -> p.privacy
            this == POSITION -> p.privacy.copy(location = PositionMode.entries[index])
            this == NUMBERS -> p.privacy.copy(phone = PhoneMode.entries[index])
            this == OPERATOR -> p.privacy.copy(operator = OperatorMode.entries[index])
            else -> p.privacy
        }
        // Keep advanced exclusions unless the category was completely off.
        val next = if (index(p) < 0) p.toggle(items, true) else p
        return next.copy(privacy = privacy)
    }
}

@Composable
fun PolicyPage(store: MaskApplication, go: (Int) -> Unit, profile: () -> Unit, rules: () -> Unit) {
    val p = store.profile
    val settings = store.settings
    val privacy = p.privacy
    var choose by rememberSaveable { mutableStateOf(false) }
    var save by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    ShadowPageHeader("策略", actions = {
        ShadowChip("另存为模板", emphasized = true, onClick = { save = true })
    })
    ShadowCard(emphasized = true) {
        Row(Modifier.padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically) {
            TargetButton(store, go, Modifier.weight(1f))
            Status(store, go)
        }
        ShadowDivider()
        Row(Modifier.fillMaxWidth().shadowAction { choose = true }.padding(horizontal = 18.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ShadowProgressRing(p.enabledCount.toFloat() / availableRules.size,
                "已选择 ${p.enabledCount} 项，共 ${availableRules.size} 项") {
                Glyph(if (privacy.auditOnly) Symbol.Pulse else Symbol.Tune, size = 26.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShadowText(settings.templateName(p), style = Shadow.type.title)
                Note("已选 ${p.enabledCount} / ${availableRules.size} 项规则")
                ShadowText("切换模板", color = Shadow.colors.accent, style = Shadow.type.label)
            }
            Glyph(Symbol.Next, Shadow.colors.muted, 17.dp)
        }
    }
    UndoNotice(store)
    ShadowCard {
        ShadowSwitchRow("仅审计", privacy.auditOnly, { checked ->
            store.edit(p.copy(privacy = privacy.copy(auditOnly = checked, audit = checked || privacy.audit)))
        }, subtitle = if (privacy.auditOnly) "记录所选接口的访问，保留原始结果和系统异常。" else "打开后暂停当前方案的替换与拒绝。", leading = { Badge(Symbol.Pulse) })
        if (!privacy.auditOnly) {
            ShadowDivider()
            ShadowSwitchRow("记录访问统计", privacy.audit, { store.edit(p.copy(privacy = privacy.copy(audit = it))) },
                subtitle = "仅在本机保存次数、时间和处理结果，保留 7 天。")
        }
    }
    ShadowSection(if (privacy.auditOnly) "审计范围" else "分类策略") {
        Category.entries.forEachIndexed { i, group ->
            val supported = group.items.intersect(availableRules)
            val active = supported.count { it in p.rules }
            val mode = group.index(p)
            val text = when {
                mode < 0 -> if (privacy.auditOnly) "不记录" else "原样返回"
                !privacy.auditOnly && group == Category.POSITION && privacy.location == PositionMode.COARSE ->
                    "降低精度，约 ${privacy.grid.km} 公里"
                else -> group.choices(p)[mode].first
            }
            if (i > 0) ShadowDivider()
            ShadowRow(group.title, subtitle = if (active in 1 until supported.size) "$text，已选 $active/${supported.size} 项" else text,
                onClick = { category = group }, leading = { Badge(group.icon) },
                trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
        }
    }
    if (p.rules.any(privacy::blocks)) Note("禁止读取会抛出权限异常，未处理异常的应用可能退出。", Modifier.padding(horizontal = 6.dp), true)
    ShadowCard {
        ShadowRow("地区与预设资料", subtitle = p.error() ?: "${p.region?.name ?: p.iso}，${p.language}，${p.zone}",
            leading = { Badge(Symbol.Globe) }, onClick = profile, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
        ShadowDivider()
        ShadowRow("高级规则", subtitle = "按接口控制，含漫游状态与系统属性", leading = { Badge(Symbol.Code) },
            onClick = rules, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
    }
    Note("未选中的接口原样返回。修改会自动保存，请在同步后重启目标应用。", Modifier.padding(horizontal = 6.dp))
    if (choose) StrategyPicker(store, setOf(store.selected), { choose = false }) { choose = false }
    if (save) SaveTemplate(store) { save = false }
    category?.let { group -> CategorySheet(store, group) { category = null } }
}

@Composable
private fun CategorySheet(store: MaskApplication, group: Category, close: () -> Unit) {
    val p = store.profile
    val index = group.index(p)
    val options = group.choices(p)
    val supported = group.items.intersect(availableRules)
    val active = supported.count { it in p.rules }
    val off = if (p.privacy.auditOnly) "不记录" else "原样返回"
    ShadowSheet(group.title, "关闭", close) {
        ShadowOptionGroup(listOf(off) + options.map { it.first }, index + 1, {
            store.edit(group.change(p, it - 1))
        }, subtitles = listOf("关闭本类全部规则。") + options.map { it.second })
        if (group == Category.POSITION && !p.privacy.auditOnly && index == PositionMode.COARSE.ordinal) {
            ShadowSegments(Grid.entries.map { "${it.km} 公里" }, p.privacy.grid.ordinal,
                { store.edit(p.copy(privacy = p.privacy.copy(grid = Grid.entries[it]))) }, Modifier.padding(horizontal = 16.dp))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (active in 1 until supported.size) {
                Note("已选 $active / ${supported.size} 项。切换处理方式会保留高级规则中关闭的项目。")
                ShadowButton("启用本类全部规则", Modifier.fillMaxWidth()) { store.edit(p.toggle(group.items, true)) }
            }
            if (supported.any { it in p.rules && p.privacy.blocks(it) }) {
                Note("依赖此权限的应用可能退出。", warn = true)
            }
            ShadowButton("完成", Modifier.fillMaxWidth(), primary = true, onClick = close)
        }
    }
}
