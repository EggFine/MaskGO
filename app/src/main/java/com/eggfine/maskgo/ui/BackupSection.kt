package com.eggfine.maskgo.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.Backup
import com.eggfine.maskgo.MaskApplication
import com.eggfine.maskgo.Settings
import com.eggfine.shadow.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupSection(store: MaskApplication) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Settings?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val snapshot = store.settings
            try {
                withContext(Dispatchers.IO) {
                    val bytes = Backup.write(snapshot)
                    requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
                message("已导出方案")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message("导出失败，请检查保存位置")
            } finally {
                busy = false
            }
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                pending = withContext(Dispatchers.IO) {
                    requireNotNull(resolver.openInputStream(uri)).use { Backup.read(it) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message("无法读取该备份，原方案已保留")
            } finally {
                busy = false
            }
        }
    }
    ShadowSection("本地备份") {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Note("文件包含策略模板、明文号码、坐标和应用包名，请妥善保管。导入不会修改总开关和作用域。")
            ShadowButtonGroup(listOf("导出方案", "导入方案"), onClick = {
                if (it == 0) export.launch("MaskGO-${store.settings.revision}.json")
                else importFile.launch(arrayOf("application/json", "text/plain"))
            }, enabled = !busy)
        }
    }
    pending?.let { backup ->
        ShadowConfirmation("替换本机方案？", "导入", "取消", { pending = null }, {
            store.restore(backup)
            pending = null
            message("已导入方案")
        }, "将用备份中的默认方案、${backup.apps.size} 个独立方案和 ${backup.templates.size} 个模板覆盖当前配置。未完成的修改将丢弃。")
    }
}
