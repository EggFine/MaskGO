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

@Composable
private fun MaskScreen(store: MaskApplication) {
    var current by rememberSaveable { mutableIntStateOf(0) }
    var about by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val state = rememberSaveableStateHolder()
    val go: (Int) -> Unit = { focus.clearFocus(); current = it }
    BackHandler(about || current != 0) {
        if (about) about = false else go(0)
    }
    val icons = listOf(Symbol.Globe, Symbol.Tune, Symbol.Apps, Symbol.Pulse, Symbol.Settings)
    Box(Modifier.fillMaxSize().background(Shadow.colors.canvas).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        ShadowTransition(
            showDetail = about,
            modifier = Modifier.widthIn(max = 620.dp),
            main = {
                ShadowNavigation(
                    labels = listOf("方案", "规则", "应用", "审计", "设置"), selectedIndex = current,
                    onSelected = go,
                    icon = { index, active ->
                        Glyph(icons[index], if (active) Shadow.colors.accent else Shadow.colors.muted, 23.dp)
                    },
                ) { bottom ->
                    ShadowPage(current) { page ->
                        state.SaveableStateProvider(page) {
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                    .padding(horizontal = ShadowDimensions.pageInset).padding(top = 10.dp, bottom = bottom + 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                when (page) {
                                    0 -> ProfilePage(store, go)
                                    1 -> RulePage(store, go)
                                    2 -> AppPage(store, go)
                                    3 -> AuditPage(store, go)
                                    else -> SettingsPage(store, go) { focus.clearFocus(); about = true }
                                }
                            }
                        }
                    }
                }
            },
            detail = { AboutPage { about = false } },
        )
    }
}
