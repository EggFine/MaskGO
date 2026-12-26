package com.eggfine.maskgo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.*
import com.eggfine.shadow.ui.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsPage(store: MaskApplication, go: (Int) -> Unit) {
    val framework = store.framework
    val status = when (framework.status) {
        Connection.LOCAL -> "尚未连接框架。请在 LSPosed 中启用 MaskGO、勾选目标应用，再重新打开本页。"
        Connection.SAVING -> "正在将本机方案写入框架。"
        Connection.ERROR -> "写入失败，配置仍在本机。请检查框架连接后重试。"
        Connection.UNSUPPORTED -> "需要支持远程配置的 libxposed API 102 或更高版本。"
        Connection.SYNCED -> "配置已写入框架。对运行中的应用，请强行停止后重新打开。"
    }
    ShadowPageHeader("设置", actions = { ShadowChip(BuildConfig.VERSION_NAME) })
    ShadowCard {
        ShadowSwitchRow("启用隐私保护", store.settings.enabled, store::enable,
            subtitle = "全局控制默认方案和所有独立方案", leading = { Badge(Symbol.Tune) })
        ShadowDivider()
        ShadowRow(framework.name ?: "LSPosed", subtitle = status, trailing = {
            RefreshButton(store, "重新同步")
        })
        ShadowDivider()
        ShadowRow("应用作用域", subtitle = framework.packages?.let { "可用应用 ${it.size} 个" } ?: "连接后可查看",
            onClick = { go(2) }, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
        ShadowDivider()
        val time = if (store.savedAt > 0L)
            SimpleDateFormat("MM-dd HH:mm:ss", Locale.ROOT).format(Date(store.savedAt)) else "初始方案"
        ShadowRow("本机配置", subtitle = "$time（第 ${store.settings.revision} 版）", trailing = {
            ShadowChip(framework.status.label, emphasized = framework.status == Connection.SYNCED)
        })
    }
    ShadowSection("外观") {
        ShadowAppearancePicker("跟随系统", "浅色", "深色", store.appearance, store::theme, Modifier.padding(10.dp))
    }
    BackupSection(store)
    ShadowSection("使用说明") {
        ShadowRow("应用与撤销", subtitle = "打开或暂停替换、修改方案后，都需要重启目标应用。也可在 LSPosed 中移除作用域后重启目标应用。")
        ShadowDivider()
        ShadowRow("权限与策略", subtitle = "Android 拒绝的读取仍会被拒绝。禁止读取可能影响依赖相关权限的应用，建议先使用返回空值。")
        ShadowDivider()
        ShadowRow("保护范围", subtitle = "仅替换已选的 Android 方法和系统属性读取。无法改变 IP 地址、网络出口、原生接口或服务端记录。")
        ShadowDivider()
        ShadowRow("数据与权限", subtitle = "方案通过框架同步，访问统计仅在本机保存，不写入备份。不申请定位、电话或联网权限。随机号码只作示例，请勿用于实际联系。")
    }
    Note("界面使用 shadow-ui 0.5.0，离线地图来自 Natural Earth。", Modifier.padding(horizontal = 5.dp))
}
