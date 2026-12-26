package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import java.text.Collator
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*

internal fun Framework.description(pkg: String): String {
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
fun AppPage(store: MaskApplication, bottom: Dp, go: (Int) -> Unit, history: (String) -> Unit) {
    val apps = LocalApps.current
    val settings = store.settings
    val framework = store.framework
    val scope = framework.packages.orEmpty().toSet()
    val search = rememberTextFieldState()
    val term = search.text.toString().trim()
    val list = rememberLazyListState()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var multi by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var resetting by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val targets = remember(apps, scope, settings.apps.keys, term, filter, sort) {
        val all = when (filter) {
            1 -> scope
            2 -> settings.apps.keys
            else -> scope + settings.apps.keys + apps.names.keys
        }
        val collator = Collator.getInstance()
        val byName = compareBy<String, String>(collator) { apps.label(it) }.thenBy { it }
        val order = when (sort) {
            1 -> byName
            2 -> naturalOrder()
            else -> compareByDescending<String> { it in scope }
                .thenByDescending { it in settings.apps }.then(byName)
        }
        all.filter { apps.matches(it, term) }.sortedWith(order)
    }
    val picked = selected.toSet()
    val recipients = if (multi) picked else setOfNotNull(detail)
    val removable = recipients.intersect(settings.apps.keys)
    fun finish() {
        detail = null
        picking = false
        resetting = false
        multi = false
        selected = arrayListOf()
    }
    fun edit(pkg: String?) {
        focus.clearFocus()
        finish()
        store.choose(pkg)
        go(2)
    }
    BackHandler(multi && !picking && !resetting) { finish() }
    LaunchedEffect(term, filter, sort) {
        if (list.firstVisibleItemIndex > 0) list.scrollToItem(0)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = ShadowDimensions.pageInset).padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ShadowPageHeader(if (multi) "已选 ${picked.size} 个" else "应用", actions = {
            if (!multi) {
                RefreshButton(store, "刷新作用域")
                ShadowIconButton("输入应用包名", { adding = true }) { Glyph(Symbol.Plus) }
            }
            ShadowChip(if (multi) "取消" else "多选", emphasized = true, onClick = {
                focus.clearFocus()
                if (multi) finish() else multi = true
            })
        })
        ShadowSearchField(search, "搜索应用名称或包名", "清空")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ShadowSegments(listOf("全部", "作用域", "独立方案"), filter, { filter = it }, Modifier.weight(1f))
            ShadowIconButton("应用排序", { sorting = true }) { Glyph(Symbol.Sort) }
        }
        if (multi) {
            val allSelected = targets.isNotEmpty() && picked.containsAll(targets)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ShadowChip(if (allSelected) "取消全选" else "全选列表", onClick = {
                    selected = ArrayList(if (allSelected) picked - targets.toSet() else picked + targets)
                })
                ShadowButton("恢复默认", Modifier.weight(1f), enabled = removable.isNotEmpty()) { resetting = true }
                ShadowButton("套用模板", Modifier.weight(1f), primary = true, enabled = picked.isNotEmpty()) { picking = true }
            }
        }
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(bottom = bottom + 24.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (!multi) {
                item("undo") { UndoNotice(store) }
                item("default") {
                    ShadowCard(onClick = { edit(null) }, emphasized = true) {
                        ShadowRow("默认方案", subtitle = "${settings.templateName(settings.global)}，未独立配置时使用",
                            leading = { Badge(Symbol.Layers) }, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
                    }
                }
            }
            item("scope") {
                val scopeInfo = if (framework.packages == null) "作用域未知" else "作用域 ${scope.size} 个"
                Note("${targets.size} 个结果，$scopeInfo。作用域由 LSPosed 管理。", Modifier.padding(5.dp))
            }
            if (targets.isEmpty()) item("no-apps") {
                val info = when {
                    !apps.loaded -> "正在读取应用列表"
                    term.isNotEmpty() -> "请检查名称、包名或筛选条件。"
                    filter == 1 -> "在 LSPosed 中勾选目标应用后刷新列表。"
                    filter == 2 -> "在全部应用中选择应用，即可为它设置独立方案。"
                    else -> "可以输入包名手动配置。"
                }
                ShadowEmptyState("暂无匹配应用", info, artwork = { Badge(Symbol.Apps) })
            }
            items(targets, key = { it }) { pkg ->
                val own = settings.apps[pkg]
                val title = apps.label(pkg)
                val policy = if (own == null) "跟随默认" else settings.templateName(own)
                val status = "$policy，${framework.description(pkg)}"
                val caption = if (title == pkg) status else "$pkg\n$status"
                ShadowCard(emphasized = if (multi) pkg in picked else store.selected == pkg) {
                    if (multi) {
                        ShadowCheckboxRow(title, pkg in picked, { checked ->
                            selected = ArrayList(if (checked) picked + pkg else picked - pkg)
                        }, subtitle = caption, leading = { AppIcon(pkg) })
                    } else {
                        ShadowRow(title, subtitle = caption, onClick = {
                            focus.clearFocus()
                            detail = pkg
                        }, leading = { AppIcon(pkg) }, trailing = {
                            Glyph(if (store.selected == pkg) Symbol.Check else Symbol.Next, size = 17.dp)
                        })
                    }
                }
            }
        }
    }
    if (sorting) ShadowSheet("应用排序", "关闭", { sorting = false }) {
        ShadowOptionGroup(listOf("作用域与独立方案优先", "按应用名称", "按应用包名"), sort, {
            sort = it
            sorting = false
        })
    }
    if (adding) {
        var pkg by rememberSaveable { mutableStateOf("") }
        ShadowSheet("输入应用包名", "关闭", { adding = false }) {
            Column(Modifier.padding(horizontal = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Input("应用包名", pkg, hint = "com.example.app") { pkg = it.trim() }
                val valid = Targets.allowed(pkg)
                if (!valid && pkg.isNotEmpty()) Note("请输入完整包名。系统关键进程和模块自身不可用。", warn = true)
                else Note("添加方案不会变更 LSPosed 作用域。")
                ShadowButton("查看应用", Modifier.fillMaxWidth(), primary = true, enabled = valid) {
                    adding = false
                    detail = pkg
                }
            }
        }
    }
    if (!picking && !resetting) detail?.let { pkg ->
        val own = settings.apps[pkg]
        val profile = settings.profile(pkg)
        ShadowSheet(apps.label(pkg), "关闭", { detail = null }) {
            ShadowRow(pkg, subtitle = framework.description(pkg), leading = { AppIcon(pkg) })
            ShadowDivider()
            val source = if (own == null) "跟随默认" else "独立方案"
            ShadowRow("$source，${settings.templateName(profile)}", subtitle = profile.strategy.summary())
            ShadowRow("查看访问记录", onClick = { detail = null; history(pkg) },
                leading = { Badge(Symbol.Pulse) }, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
            Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                ShadowButton(if (own == null) "复制默认方案并编辑" else "编辑独立方案", Modifier.fillMaxWidth(),
                    primary = true) { edit(pkg) }
                ShadowButton("套用模板", Modifier.fillMaxWidth()) { picking = true }
                if (own != null) ShadowButton("恢复默认方案", Modifier.fillMaxWidth()) { resetting = true }
            }
        }
    }
    if (picking && recipients.isNotEmpty()) StrategyPicker(store, recipients, { picking = false }) { finish() }
    if (resetting) ShadowConfirmation("恢复默认方案？", "恢复", "取消", { resetting = false }, {
        store.reset(removable)
        finish()
    }, "删除 ${removable.size} 个独立方案及其预设资料，改为跟随默认方案。保留访问记录和作用域。")
}
