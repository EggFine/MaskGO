package com.eggfine.maskgo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.eggfine.maskgo.ui.*
import com.eggfine.shadow.ui.*

class MainActivity : ComponentActivity() {
    private val store get() = application as MaskApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = when (store.appearance) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(0, 0) { dark }
                enableEdgeToEdge(style, style)
            }
            ShadowTheme(
                dark, lightColors = ShadowDay.copy(
                    canvas = Color(0xFFF1F5F5), accent = Color(0xFF007367),
                    ink = Color(0xFF122E32), muted = Color(0xFF556C70), stroke = Color(0xFFE1EBEA),
                ),
                darkColors = ShadowNight.copy(
                    canvas = Color(0xFF081112), surface = Color(0xFF132022), accent = Color(0xFF76E4CC),
                    ink = Color(0xFFF1FAF9), muted = Color(0xFFA1B9B9), stroke = Color(0xFF263638),
                ),
            ) { MaskScreen(store) }
        }
    }

    override fun onResume() {
        super.onResume()
        store.refresh()
    }

    override fun onStop() {
        store.flush()
        super.onStop()
    }
}

private enum class Detail { ABOUT, PROFILE, RULES }

@Composable
private fun MaskScreen(store: MaskApplication) {
    var current by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf(Detail.ABOUT) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var auditRequest by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    val state = rememberSaveableStateHolder()
    val go: (Int) -> Unit = {
        focus.clearFocus()
        expanded = false
        current = it
    }
    val history: (String) -> Unit = {
        auditRequest = it
        go(3)
    }
    fun open(page: Detail) {
        focus.clearFocus()
        detail = page
        expanded = true
    }
    fun back() {
        focus.clearFocus()
        expanded = false
    }
    BackHandler(expanded || current != 0) {
        if (expanded) back() else go(0)
    }
    val icons = listOf(Symbol.Home, Symbol.Apps, Symbol.Tune, Symbol.Pulse, Symbol.Settings)
    CompositionLocalProvider(LocalApps provides rememberAppCatalog(store)) {
        Box(Modifier.fillMaxSize().background(Shadow.colors.canvas).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            ShadowTransition(
                showDetail = expanded,
                modifier = Modifier.widthIn(max = 620.dp),
                main = {
                    ShadowNavigation(
                        labels = listOf("首页", "应用", "策略", "审计", "设置"), selectedIndex = current,
                        onSelected = go,
                        icon = { index, active ->
                            Glyph(icons[index], if (active) Shadow.colors.accent else Shadow.colors.muted, 23.dp)
                        },
                    ) { bottom ->
                        ShadowPage(current) { page ->
                            state.SaveableStateProvider(page) {
                                if (page == 1) {
                                    AppPage(store, bottom, go, history)
                                } else {
                                    Column(
                                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                            .padding(horizontal = ShadowDimensions.pageInset).padding(top = 10.dp, bottom = bottom + 24.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        when (page) {
                                            0 -> HomePage(store, go, history)
                                            2 -> PolicyPage(store, go, { open(Detail.PROFILE) }, { open(Detail.RULES) })
                                            3 -> AuditPage(store, go, auditRequest) { auditRequest = null }
                                            else -> SettingsPage(store, go) { open(Detail.ABOUT) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                detail = {
                    if (detail == Detail.ABOUT) AboutPage(::back)
                    else Column(
                        Modifier.fillMaxSize().padding(horizontal = ShadowDimensions.pageInset).padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShadowPageHeader(if (detail == Detail.RULES) "高级规则" else "地区与预设资料",
                            navigation = { ShadowIconButton("返回策略", ::back) { Glyph(Symbol.Back) } },
                            actions = { Status(store, go) })
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (detail == Detail.RULES) RulePage(store, go) else ProfilePage(store, go)
                        }
                    }
                },
            )
        }
    }
}
