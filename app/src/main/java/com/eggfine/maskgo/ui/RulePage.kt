package com.eggfine.maskgo.ui

import android.os.Build

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*

internal val availableRules = Rule.supported(Build.VERSION.SDK_INT)
internal val Profile.enabledCount get() = rules.count { it in availableRules }

@Composable
fun RulePage(store: MaskApplication, go: (Int) -> Unit) {
    val p = store.profile
    val search = rememberTextFieldState()
    val query = search.text.toString().trim()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val extensions = availableRules.count { it.extension }
    val filtered = availableRules.filter {
        (filter == 0 || it.extension == (filter == 2)) &&
        "${it.title} ${it.api} ${it.group.title} ${it.group.api}".contains(query, true)
    }
    val matched = filtered.toSet()
    ShadowPageHeader("替换规则", actions = { Status(store, go) })
    ShadowCard {
        Column(Modifier.padding(start = 15.dp, end = 15.dp, bottom = 15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetButton(store, go, Modifier.weight(1f))
                ShadowText("${p.enabledCount} / ${availableRules.size}", style = Shadow.type.label, color = Shadow.colors.accent)
            }
            Row(Modifier.fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                availableRules.forEach { rule ->
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp))
                        .background(if (rule in p.rules) Shadow.colors.accent else Shadow.colors.track))
                }
            }
            Spacer(Modifier.height(15.dp))
            ShadowSegments(listOf("全部 ${availableRules.size}", "基础 ${availableRules.size - extensions}", "新增 $extensions"),
                selectedIndex = filter, onSelected = { filter = it })
        }
    }
    ShadowSearchField(search, "搜索规则、方法或属性名", "清空")
    if (matched.isNotEmpty()) {
        val range = if (query.isNotEmpty()) "匹配项" else listOf("全部", "基础项", "新增项")[filter]
        ShadowButtonGroup(
            labels = listOf("关闭$range", "开启$range"),
            onClick = { store.edit(store.profile.toggle(matched, it == 1)) },
        )
    }
    if (filtered.isEmpty()) Note("没有匹配的规则，试试 MCC 或位置。", Modifier.padding(8.dp))
    Group.entries.forEach { group ->
        val hits = filtered.filter { it.group == group }
        if (hits.isNotEmpty()) key(group) {
            var expanded by rememberSaveable(filter) { mutableStateOf(filter == 2) }
            val active = hits.count { it in p.rules }
            val icon = when (group) {
                Group.PHONE -> Symbol.Phone
                Group.SIM -> Symbol.Sim
                Group.SERVICE -> Symbol.Signal
                Group.POSITION -> Symbol.Pin
                Group.MOTION -> Symbol.Layers
                Group.ZONE -> Symbol.Clock
                Group.LANGUAGE -> Symbol.Globe
                Group.PROPERTIES -> Symbol.Code
            }
            ShadowCard {
                if (query.isEmpty()) {
                    ShadowDisclosure(
                        "${group.title}    $active/${hits.size}", expanded, { expanded = it },
                        leading = { Badge(icon) },
                    ) {
                        Column {
                            ShadowDivider()
                            ShadowSwitchRow(if (filter == 0) "整组启用" else "启用本组所示规则", active == hits.size,
                                { store.edit(store.profile.toggle(hits.toSet(), it)) }, subtitle = group.api)
                            if (group == Group.POSITION) {
                                Note("系统允许并提供位置后，最后位置规则才按方案处理。单独读取坐标和精度由对应开关控制。",
                                    Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                            }
                            RuleRows(store, hits)
                        }
                    }
                } else {
                    ShadowRow(group.title, subtitle = group.api, leading = { Badge(icon) })
                    RuleRows(store, hits)
                }
            }
        }
    }
    Note("关闭某一项后，模块会放行对应方法。修改后需重新启动目标应用。", Modifier.padding(horizontal = 5.dp))
}

@Composable
private fun RuleRows(store: MaskApplication, rules: List<Rule>) {
    for (rule in rules) {
        ShadowDivider()
        val note = when (rule) {
            Rule.NO_ROAMING -> "只影响应用读取的漫游状态，不改变实际资费或流量。"
            Rule.APP_LANGUAGES -> "部分应用会据此决定界面语言。"
            else -> null
        }
        ShadowSwitchRow(rule.title, rule in store.profile.rules,
            { store.edit(store.profile.toggle(setOf(rule), it)) },
            subtitle = if (note == null) rule.api else "${rule.api}\n$note")
    }
}
