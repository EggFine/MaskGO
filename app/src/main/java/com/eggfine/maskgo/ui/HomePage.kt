package com.eggfine.maskgo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.eggfine.maskgo.*
import com.eggfine.maskgo.R
import com.eggfine.shadow.ui.*
import kotlinx.coroutines.*

@Composable
fun HomePage(store: MaskApplication, go: (Int) -> Unit, history: (String) -> Unit) {
    val settings = store.settings
    val fw = store.framework
    val lifecycle = LocalLifecycleOwner.current
    var data by remember { mutableStateOf<AuditOverview?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                try {
                    data = withContext(Dispatchers.IO) { store.auditDatabase.overview() }
                    failed = false
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { failed = true }
                delay(4000)
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Image(painterResource(R.drawable.orbit), null, Modifier.size(40.dp).background(Color(0xFF072C36), CircleShape))
        ShadowText("MaskGO", Modifier.weight(1f), style = Shadow.type.display.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold))
        Status(store, go)
    }
    val enabled = settings.enabled
    val title = when {
        !enabled -> "策略已暂停"
        fw.status == Connection.LOCAL -> "等待框架连接"
        fw.status == Connection.UNSUPPORTED -> "框架不兼容"
        fw.status == Connection.ERROR -> "策略同步失败"
        fw.status == Connection.SAVING -> "正在同步策略"
        fw.packages?.isEmpty() == true -> "尚未选择应用"
        else -> "策略已同步"
    }
    ShadowCard(emphasized = true) {
        ShadowSwitchRow(title, enabled, store::enable,
            subtitle = fw.name ?: "在 LSPosed 中启用模块并选择应用", leading = { Badge(Symbol.Tune) })
        ShadowDivider()
        ShadowRow("管理应用", subtitle = (fw.packages?.let { "作用域 ${it.size} 个" } ?: "作用域未知") +
            "，独立方案 ${settings.apps.size} 个", onClick = { go(1) }, leading = { Badge(Symbol.Apps) },
            trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
        Note("总开关控制策略与审计。更改后请重启目标应用。", Modifier.padding(horizontal = 18.dp).padding(bottom = 16.dp))
    }
    val overview = data
    ShadowCard(onClick = { go(3) }) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ShadowText("今日访问", Modifier.weight(1f), style = Shadow.type.title)
                ShadowText("查看审计", style = Shadow.type.label, color = Shadow.colors.accent)
                Glyph(Symbol.Next, size = 16.dp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShadowMetric("敏感接口调用", overview?.total?.toString() ?: "—", Modifier.weight(1f), emphasized = true)
                ShadowMetric("策略与系统拒绝", overview?.refused?.toString() ?: "—", Modifier.weight(1f))
            }
            when {
                failed -> Note("统计读取失败，请前往审计页刷新。", warn = true)
                overview == null -> Note("正在读取本机统计")
                overview.total == 0L -> Note("今天还没有记录到所选接口的调用。")
                else -> {
                    ShadowBarChart(overview.hourly, "今日逐小时访问量", Modifier.height(64.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Note("00:00")
                        Note("12:00")
                        Note("24:00")
                    }
                }
            }
        }
    }
    ShadowCard(onClick = { store.choose(null); go(2) }) {
        ShadowRow("默认策略", subtitle = "${settings.templateName(settings.global)}，已选 ${settings.global.enabledCount} 项规则",
            leading = { Badge(Symbol.Layers) }, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
    }
    UndoNotice(store)
    if (overview != null) ShadowSection("最近访问") {
        if (overview.recent.isEmpty()) {
            ShadowRow("暂无应用记录", subtitle = "为作用域内的应用启用访问统计后，可在这里查看最近访问。",
                onClick = { go(1) }, leading = { Badge(Symbol.Pulse) })
        }
        overview.recent.forEachIndexed { i, item ->
            if (i > 0) ShadowDivider()
            ShadowRow(appName(item.pkg), subtitle = "${stamp(item.last, "MM-dd HH:mm")}，近 7 天 ${item.count} 次",
                onClick = { history(item.pkg) }, leading = { AppIcon(item.pkg) },
                trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
        }
    }
}
