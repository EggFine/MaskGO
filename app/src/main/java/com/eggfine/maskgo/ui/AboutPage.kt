package com.eggfine.maskgo.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.eggfine.maskgo.BuildConfig
import com.eggfine.maskgo.R
import com.eggfine.shadow.ui.*

private const val AUTHOR = "https://github.com/EggFine"
private const val REPO = "$AUTHOR/MaskGO"

@Composable
fun AboutPage(back: () -> Unit) {
    var support by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
        ShadowPageHeader("关于", Modifier.padding(horizontal = 12.dp), navigation = {
            ShadowIconButton("返回设置", onClick = back) { Glyph(Symbol.Back) }
            Spacer(Modifier.width(6.dp))
        })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = ShadowDimensions.pageInset).padding(top = 12.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BrandHeader()
            ShadowCard(emphasized = true) {
                ShadowRow("赞助 MaskGO", subtitle = "微信支付、支付宝、USDT", onClick = { support = true },
                    leading = {
                        Box(Modifier.size(40.dp).background(Color(0x20F06973), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center) {
                            Glyph(Symbol.Heart, Color(0xFFE25664), 22.dp)
                        }
                    }, trailing = { Glyph(Symbol.Next, Shadow.colors.muted, 17.dp) })
            }
            ShadowSection("项目") {
                ProjectLink("项目主页", Symbol.Code, REPO, "EggFine/MaskGO")
                ShadowDivider()
                ProjectLink("问题反馈与建议", Symbol.Message, "$REPO/issues/new/choose")
                ShadowDivider()
                ProjectLink("开发者", Symbol.User, AUTHOR, "EggFine")
            }
            ShadowSection("数据与隐私") {
                ShadowRow("访问统计只保存在本机", subtitle =
                    "审计不保存原始号码和坐标。可在隐私策略中关闭记录，或到审计页清除统计。")
                ShadowDivider()
                ProjectLink("规则与验证范围", Symbol.Shield, "$REPO/blob/main/docs/testing.md")
            }
            ShadowSection("组件与致谢") {
                ProjectLink("shadow-ui", Symbol.Layers, "$AUTHOR/shadow-ui", "界面组件")
                ShadowDivider()
                ProjectLink("libxposed", Symbol.Code, "https://github.com/libxposed/api", "模块接口")
                ShadowDivider()
                ProjectLink("Natural Earth", Symbol.Globe,
                    "https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/", "离线海岸线数据")
            }
            ShadowSection("更多项目") {
                ProjectLink("HyperGO", Symbol.Apps, "$AUTHOR/HyperGO", "HyperOS 系统增强与定制")
                ShadowDivider()
                ProjectLink("XGO", Symbol.Apps, "$AUTHOR/XGO", "X 应用个性化设置")
            }
        }
    }
    if (support) SupportSheet { support = false }
}

@Composable
private fun BrandHeader() {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(ShadowDimensions.surfaceRadius))
            .background(Brush.linearGradient(listOf(Color(0xFF072634), Color(0xFF0F4C54), Color(0xFF14786B)))),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val at = Offset(size.width * .8f, size.height * .5f)
            drawCircle(Brush.radialGradient(listOf(Color(0x403CF6D1), Color.Transparent),
                center = at, radius = size.height * .88f), size.height * .88f, at)
            for (i in 1..5) {
                val radius = size.height * (.24f + i * .153f)
                drawCircle(Color(0x1187FFDE), radius, at, style = Stroke(5.dp.toPx()))
                drawCircle(Color(0x3493F5DE), radius, at, style = Stroke(.7.dp.toPx()))
            }
        }
        Image(painterResource(R.drawable.orbit), contentDescription = null,
            modifier = Modifier.fillMaxWidth(.40f).height(138.dp))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.66f)
            .padding(start = 20.dp, top = 23.dp, bottom = 23.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            ShadowText("MaskGO", style = Shadow.type.display.copy(fontWeight = FontWeight.Bold), color = Color.White)
            ShadowText("分应用隐私保护与访问审计", style = Shadow.type.caption, color = Color(0xFFCDEDE9))
            Spacer(Modifier.height(5.dp))
            ShadowText(BuildConfig.VERSION_NAME, style = Shadow.type.label.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF86F1CF))
        }
    }
}

@Composable
private fun ProjectLink(title: String, icon: Symbol, url: String, subtitle: String? = null) {
    val context = LocalContext.current
    ShadowRow(title, subtitle = subtitle, leading = { Badge(icon) },
        onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                .onFailure { Toast.makeText(context, "未找到可打开链接的应用", Toast.LENGTH_SHORT).show() }
        },
        trailing = { Glyph(Symbol.External, Shadow.colors.muted, 18.dp) })
}
