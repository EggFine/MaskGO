package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun stamp(ms: Long, fmt: String = "MM-dd HH:mm:ss") =
    SimpleDateFormat(fmt, Locale.ROOT).format(Date(ms))

@Composable
fun AuditPage(store: MaskApplication, go: (Int) -> Unit, requested: String?, handled: () -> Unit) {
    val apps = LocalApps.current
    var rows by remember { mutableStateOf<List<AuditRow>?>(null) }
    var error by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirm by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var days by rememberSaveable { mutableIntStateOf(0) }
    var hour by remember { mutableStateOf<Int?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val query = rememberTextFieldState()
    val term = query.text.toString().trim()
    LaunchedEffect(requested) {
        requested?.let {
            query.edit { replace(0, length, "") }
            days = 1
            hour = null
            selected = it
            handled()
        }
    }
    LaunchedEffect(refresh, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                try {
                    rows = withContext(Dispatchers.IO) { store.auditDatabase.rows() }
                    now = System.currentTimeMillis()
                    error = false
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = true }
                delay(4000)
            }
        }
    }
    val all = rows.orEmpty()
    val start = AuditFormat.start(now) - (if (days == 0) 23 else 167) * AUDIT_HOUR
    val period = remember(rows, start, term, apps) { all.filter { it.hour >= start && apps.matches(it.pkg, term) } }
    val summary = remember(period) { AuditSummary(period) }
    val hours = remember(period, now / AUDIT_HOUR) { summary.hours(now) }
    ShadowPageHeader("访问审计", actions = {
        ShadowIconButton("刷新访问统计", { store.refresh(); refresh++ }) { Glyph(Symbol.Refresh) }
        if (all.isNotEmpty()) ShadowIconButton("清除所有统计", { confirm = true }) { Glyph(Symbol.Trash) }
    })
    ShadowSegments(listOf("近 24 小时", "近 7 天"), days, { days = it; hour = null })
    ShadowCard(emphasized = true) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 17.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShadowMetric("访问次数", "${summary.total}", Modifier.weight(1.25f), emphasized = true)
                ShadowMetric("应用数", "${summary.apps}", Modifier.weight(1f))
                ShadowMetric("已拒绝", "${summary.refused}", Modifier.weight(1f))
            }
            val bars = if (days == 0) hours else List(7) { i ->
                val left = start + i * 24 * AUDIT_HOUR
                period.filter { it.hour in left until left + 24 * AUDIT_HOUR }.sumOf { it.count }
            }
            val idx = hour?.takeIf { it in bars.indices }
            val block = if (days == 0) AUDIT_HOUR else 24 * AUDIT_HOUR
            val desc = if (idx == null) "点按柱形查看时段" else
                "${stamp(start + idx * block, "MM-dd HH:mm")} 起，${bars[idx]} 次"
            ShadowBarChart(bars, desc, Modifier.height(94.dp), idx) { hour = if (idx == it) null else it }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Note(stamp(start, if (days == 0) "HH:mm" else "MM-dd"))
                ShadowText(desc, Modifier.padding(horizontal = 6.dp).weight(1f, false), style = Shadow.type.caption,
                    color = Shadow.colors.accent)
                Note("现在")
            }
        }
    }
    if (error) Note("读取或清除统计失败，请稍后刷新。", warn = true)
    if (all.isNotEmpty() || term.isNotEmpty()) ShadowSearchField(query, "按应用名称或包名筛选", "清空")
    when {
        rows == null && !error -> Note("正在读取本机统计")
        all.isEmpty() -> ShadowEmptyState("还没有访问记录",
            "在方案中打开访问统计，启用模块并重新启动目标应用。只有访问选中接口后才会出现记录。",
            artwork = { Badge(Symbol.Pulse) }, action = { ShadowChip("查看应用方案", onClick = { go(1) }) })
        period.isEmpty() -> Note("所选范围没有记录。")
        else -> {
            val groups = period.groupBy { it.pkg }.entries.sortedByDescending { it.value.sumOf(AuditRow::count) }
            ShadowSection("按应用查看") {
                groups.take(30).forEachIndexed { i, (pkg, records) ->
                    if (i > 0) ShadowDivider()
                    ShadowRow(appName(pkg), subtitle = "${records.sumOf { it.count }} 次，最近 ${stamp(records.maxOf { it.last })}",
                        onClick = { selected = pkg }, leading = { AppIcon(pkg) },
                        trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
                }
            }
            if (groups.size > 30) Note("显示访问最多的 30 个应用，可输入包名查看其他应用。")
        }
    }
    Note("只统计作用域内已选接口的调用，包含系统和库的间接调用。遇到后台限制时请回到本页刷新。进程过早结束可能漏记。统计保留 7 天，不保存原始数据。", Modifier.padding(horizontal = 5.dp))
    selected?.let { pkg ->
        val items = period.filter { it.pkg == pkg }.groupBy { it.rule }.entries.sortedByDescending { it.value.sumOf(AuditRow::count) }
        ShadowSheet("访问明细", "关闭", { selected = null }) {
            val range = if (days == 0) "近 24 小时" else "近 7 天"
            ShadowRow(appName(pkg), subtitle = "$pkg\n$range", leading = { AppIcon(pkg) })
            if (items.isEmpty()) Note(when {
                error -> "读取统计失败"
                rows == null -> "正在读取本机统计"
                else -> "这段时间内没有记录。"
            }, Modifier.padding(18.dp))

            items.forEach { (rule, events) ->
                ShadowDivider()
                val detail = events.groupBy { it.outcome }.entries.joinToString("，") { (outcome, list) ->
                    "${outcome.title} ${list.sumOf { it.count }} 次"
                }
                ShadowRow(rule.title, subtitle = "$detail\n最近 ${stamp(events.maxOf { it.last })}",
                    trailing = { ShadowChip("${events.sumOf { it.count }} 次", emphasized = true) })
            }
            if (items.isNotEmpty()) ShadowButton("清除此应用的全部统计", Modifier.fillMaxWidth().padding(14.dp)) { confirm = true }
        }
    }
    if (confirm) {
        val pkg = selected
        ShadowConfirmation("清除访问统计？", "清除", "取消", { confirm = false }, {
            confirm = false
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { store.auditDatabase.clear(pkg) }
                    selected = null
                    refresh++
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = true }
            }
        }, if (pkg == null) "将删除所有应用的本地统计，保留方案和规则。" else "将删除 $pkg 的所有本地统计。")
    }
}
