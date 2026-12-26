package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*

private fun Framework.description(pkg: String): String {
    if (packages == null) return "作用域未知"
    if (pkg !in packages) return "未加入作用域"
    val state = processes[pkg] ?: processes.entries.firstOrNull { it.key.startsWith("$pkg:") }?.value
    return when (state) {
        "UP_TO_DATE" -> "模块已加载"
        "STALE" -> "需重启应用"
        "RELOADING" -> "模块加载中"
        "FAILED" -> "模块加载失败"
        else -> "已加入作用域"
    }
}

@Composable
fun AppPage(store: MaskApplication, go: (Int) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val search = rememberTextFieldState()
    val framework = store.framework
    val all = (store.settings.apps.keys + framework.packages.orEmpty()).distinct()
    val targets = all.filter { it.contains(search.text.toString().trim(), true) }
    val select: (String?) -> Unit = {
        store.choose(it)
        go(0)
    }
    ShadowPageHeader("应用方案", actions = {
        RefreshButton(store, "刷新作用域")
        ShadowIconButton("添加独立方案", { adding = true }) { Glyph(Symbol.Plus) }
    })
    ShadowCard(onClick = { select(null) }) {
        ShadowRow("默认方案", subtitle = "作用域内未单独配置的应用共用",
            leading = { Badge(Symbol.Layers) },
            trailing = { Glyph(if (store.selected == null) Symbol.Check else Symbol.Next) })
    }
    if (all.isNotEmpty()) ShadowSearchField(search, "搜索应用包名", "清空")
    ShadowSection("应用列表（${store.settings.apps.size} 个独立方案）") {
        if (targets.isEmpty()) {
            ShadowRow(if (all.isEmpty()) "暂无应用" else "没有匹配的应用",
                subtitle = if (all.isEmpty()) "在 LSPosed 中勾选目标应用后刷新，或先用包名创建方案。" else null,
                leading = { Badge(Symbol.Apps) })
        }
        targets.forEachIndexed { index, pkg ->
            if (index != 0) ShadowDivider()
            val own = store.settings.apps[pkg]
            val summary = if (own != null) "${own.region?.name ?: own.iso}，${own.privacy.location.title}，${own.privacy.phone.title}" else "使用默认方案"
            ShadowRow(pkg, subtitle = "$summary\n${framework.description(pkg)}", onClick = { select(pkg) },
                leading = if (store.selected == pkg) ({ Glyph(Symbol.Check) }) else null,
                trailing = {
                    if (own == null) Glyph(Symbol.Plus)
                    else ShadowIconButton("删除 $pkg 的独立方案", { removing = pkg }) { Glyph(Symbol.Trash, Shadow.colors.muted, 18.dp) }
                })
        }
        ShadowDivider()
        ShadowButton("输入应用包名", Modifier.fillMaxWidth().padding(10.dp), primary = all.isEmpty()) { adding = true }
    }
    Note("点选应用会复制一份默认方案，之后可独立编辑地区和全部规则。删除独立方案后恢复使用默认方案。",
        Modifier.padding(horizontal = 5.dp))
    ShadowCard {
        ShadowRow("作用域由 LSPosed 管理", subtitle = "在这里添加方案不会扩大作用域。请勿让两个同类模块同时作用于同一应用。",
            leading = { Badge(Symbol.Tune) })
    }
    if (adding) {
        var pkg by rememberSaveable { mutableStateOf("") }
        val focus = LocalFocusManager.current
        ShadowSheet("独立方案", "关闭", { adding = false }) {
            Column(Modifier.padding(horizontal = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Input("应用包名", pkg, hint = "com.example.app") { pkg = it.trim() }
                val valid = Targets.allowed(pkg)
                if (!valid && pkg.isNotEmpty()) Note("请输入完整包名。系统关键进程和模块自身不可用。", warn = true)
                else Note("方案只在 LSPosed 已授权的目标应用中生效。")
                ShadowButton(if (pkg in store.settings.apps) "打开方案" else "复制默认方案并编辑",
                    Modifier.fillMaxWidth(), primary = true, enabled = valid) {
                    focus.clearFocus()
                    adding = false
                    select(pkg)
                }
            }
        }
    }
    removing?.let { target ->
        ShadowConfirmation("删除独立方案？", "恢复默认", "取消", { removing = null }, {
            store.remove(target)
            removing = null
        }, "$target 将改用默认方案，LSPosed 作用域不会改变。")
    }
}
