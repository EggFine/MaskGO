package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*

@Composable
fun UndoNotice(store: MaskApplication) {
    store.undoMessage?.let {
        ShadowActionNotice(it, "撤销", store::undoLast, leading = { Glyph(Symbol.Undo) })
    }
}

internal fun Strategy.summary(): String {
    val count = rules.count { it in availableRules }
    if (count == 0) return "未选规则"
    if (privacy.auditOnly) return "记录 $count 项接口的访问，保留原始结果"
    val parts = buildList {
        if (rules.any { it in Categories.position }) add(when (privacy.location) {
            PositionMode.CUSTOM -> "预设位置"
            PositionMode.COARSE -> "约 ${privacy.grid.km} 公里网格"
            PositionMode.EMPTY -> "位置留空"
            PositionMode.DENY -> "拒绝最后位置"
        })
        if (rules.any { it in Categories.numbers }) add(when (privacy.phone) {
            PhoneMode.CUSTOM -> "预设号码"
            PhoneMode.EMPTY -> "号码留空"
            PhoneMode.DENY -> "拒绝号码请求"
        })
        if (rules.any { it in Categories.network || it in Categories.sim }) {
            add(if (privacy.blanksOperator) "运营商留空" else "预设运营商")
        }
        if (rules.any { it in Categories.motion }) add("隐藏运动信息")
        if (rules.any { it in Categories.zone }) add("预设时区")
        if (rules.any { it in Categories.language }) add("预设语言")
        if (Rule.NO_ROAMING in rules) add("报告非漫游")
    }
    return parts.joinToString("，")
}

@Composable
internal fun StrategyPicker(
    store: MaskApplication,
    targets: Set<String?>,
    dismiss: () -> Unit,
    applied: () -> Unit,
) {
    val settings = store.settings
    val templates = presets + settings.templates
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val destination = if (targets.size > 1) "所选的 ${targets.size} 个应用"
        else targets.firstOrNull()?.let { appName(it) } ?: "默认方案"
    val copyFrom = if (targets.size == 1 && targets.first() == null) null else settings.global.strategy
    val copyLabel = "复制默认策略"
    val options = if (copyFrom == null) templates else templates + (copyLabel to copyFrom)
    ShadowSheet("选择策略模板", "关闭", dismiss) {
        Note("应用到$destination。各应用保留自己的号码、坐标和地区资料。", Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
        options.forEach { (name, template) ->
            val custom = name in settings.templates
            val current = targets.all { pkg ->
                (pkg == null || pkg in settings.apps) && settings.profile(pkg).strategy == template
            }
            val icon = when (name) {
                "仅审计" -> Symbol.Pulse
                "位置保护" -> Symbol.Pin
                "基础保护", "严格保护" -> Symbol.Shield
                else -> Symbol.Layers
            }
            ShadowDivider()
            ShadowRow(name, subtitle = template.summary(), leading = { Badge(icon) },
                onClick = { pending = name }, trailing = {
                    Row {
                        if (current) ShadowChip("当前", emphasized = true)
                        if (custom) ShadowIconButton("删除模板 $name", { deleting = name }) {
                            Glyph(Symbol.Trash, Shadow.colors.muted, 18.dp)
                        }
                    }
                })
        }
        Note("按需调整分类或高级规则即可自定义策略。未选中的接口将原样返回。", Modifier.padding(18.dp))
    }
    pending?.let { name ->
        options[name]?.let { strategy ->
            val changed = targets.count { pkg ->
                (pkg != null && pkg !in settings.apps) || settings.profile(pkg).strategy != strategy
            }
            val warning = when {
                strategy.privacy.auditOnly -> "只做统计，原有替换和拦截会暂停。"
                strategy.rules.any(strategy.privacy::blocks) -> "禁止读取可能导致部分应用退出。"
                !strategy.privacy.audit -> "此模板不记录访问统计。"
                else -> ""
            }
            val effect = if (null in targets) "跟随默认方案的应用也会使用新策略。" else "未单独配置的应用会获得独立方案。"
            ShadowConfirmation("应用$name？", if (changed > 0) "应用" else "完成", "取消", { pending = null }, {
                if (changed > 0) store.applyStrategy(targets, name, strategy)
                pending = null
                applied()
            }, if (changed == 0) "$destination 已使用相同策略。" else
                "$destination 将使用 ${strategy.rules.count { it in availableRules }} 项规则，其余接口放行。$effect$warning\n更改后请重启目标应用。")
        }
    }
    deleting?.let { name ->
        ShadowConfirmation("删除模板？", "删除", "取消", { deleting = null }, {
            store.deleteTemplate(name)
            deleting = null
        }, "删除「$name」不会改变已应用的方案。")
    }
}

@Composable
internal fun SaveTemplate(store: MaskApplication, dismiss: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val name = input.trim()
    val error = when {
        store.settings.templates.size >= Strategy.MAX_TEMPLATES -> "已达到 ${Strategy.MAX_TEMPLATES} 个模板，请先删除不用的模板。"
        name.isEmpty() -> null
        name in store.settings.templates || name in presets || name == "自定义" || name == "复制默认策略" -> "名称已占用，请换一个。"
        !Strategy.validName(name) -> "名称最多 24 个字符，请避免特殊符号。"
        else -> null
    }
    ShadowSheet("另存为模板", "关闭", dismiss) {
        Column(Modifier.padding(horizontal = 17.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Input("模板名称", input, hint = "例如 通勤") { input = it }
            Note(store.profile.strategy.summary())
            Note("保存当前规则、处理方式和审计开关。模板只存在本机，可随方案一起备份。")
            if (error != null) Note(error, warn = true)
            ShadowButton("保存模板", Modifier.fillMaxWidth(), primary = true, enabled = name.isNotEmpty() && error == null) {
                store.saveTemplate(name)
                dismiss()
            }
        }
    }
}
