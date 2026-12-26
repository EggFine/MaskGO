package com.eggfine.maskgo.ui

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.BINANCE_ID
import com.eggfine.maskgo.SupportChannel
import com.eggfine.maskgo.copyBinanceId
import com.eggfine.maskgo.saveSupportCode
import com.eggfine.shadow.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SupportSheet(close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var channel by rememberSaveable { mutableStateOf(SupportChannel.WECHAT) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<SupportChannel?>(null) }
    fun notify(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    ShadowSheet("赞助 MaskGO", "关闭", close) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ShadowText("赞助自愿，所有功能均可免费使用。",
                style = Shadow.type.label.copy(textAlign = TextAlign.Center), color = Shadow.colors.muted)
            ShadowSegments(SupportChannel.entries.map { it.title }, channel.ordinal,
                onSelected = { channel = SupportChannel.entries[it] })

            val current = channel
            val file = current.asset
            if (file == null) {
                Column(Modifier.fillMaxWidth().shadowInset().padding(19.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Note("币安 ID")
                    SelectionContainer {
                        ShadowText(BINANCE_ID, style = Shadow.type.display.copy(fontWeight = FontWeight.Bold))
                    }
                }
                Note("仅限币安支付使用。请核对收款人和币种，勿将此 ID 作为链上地址。")
            } else key(current) {
                val image by produceState<Result<android.graphics.Bitmap>?>(null) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            context.assets.open(file).use { checkNotNull(BitmapFactory.decodeStream(it)) }
                        }
                    }
                }
                val code = image?.getOrNull()
                if (code != null) {
                    Image(code.asImageBitmap(), contentDescription = "${current.title}收款码",
                        modifier = Modifier.heightIn(max = 316.dp).widthIn(max = 244.dp)
                            .aspectRatio(code.width.toFloat() / code.height)
                            .clip(RoundedCornerShape(13.dp)).background(Color.White))
                } else if (image == null) {
                    Spacer(Modifier.height(316.dp))
                } else {
                    Note("预览加载失败，可将收款码原图保存至相册。", warn = true)
                }
                Note(if (saved == current) "已保存至相册的 MaskGO 目录，可在${current.appName}中识别。"
                    else "保存收款码后，在${current.appName}中从相册识别。请核对收款人。")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (file == null) {
                    ShadowButton("复制币安 ID", Modifier.weight(1f), primary = true) {
                        if (!copyBinanceId(context)) notify("复制失败，请长按 ID 手动复制")
                    }
                } else {
                    ShadowButton(if (saving) "保存中" else "保存收款码", Modifier.weight(1f), enabled = !saving, primary = true) {
                        saving = true
                        scope.launch {
                            try {
                                val ok = withContext(Dispatchers.IO) { saveSupportCode(context, current) }
                                if (ok) saved = current
                                notify(if (ok) "${current.title}收款码已保存到相册" else "保存失败，请检查相册和可用空间")
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
                ShadowButton("打开${current.appName}", Modifier.weight(1f)) {
                    if (!current.open(context)) notify("未找到可打开的${current.appName}应用")
                }
            }
        }
    }
}
