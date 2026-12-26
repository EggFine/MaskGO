package com.eggfine.maskgo.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.eggfine.maskgo.MaskApplication
import com.eggfine.maskgo.Targets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Launcher visibility plus explicitly configured packages. No installed-apps permission. */
internal data class AppCatalog(
    val names: Map<String, String> = emptyMap(),
    val loaded: Boolean = false,
    val icons: LruCache<String, ImageBitmap> = LruCache(80),
) {
    fun label(pkg: String) = names[pkg] ?: pkg
    fun matches(pkg: String, query: String) = pkg.contains(query, true) || label(pkg).contains(query, true)
}

internal val LocalApps = compositionLocalOf { AppCatalog() }

@Composable
internal fun appName(pkg: String) = LocalApps.current.label(pkg)

@Composable
internal fun rememberAppCatalog(store: MaskApplication): AppCatalog {
    val pm = LocalContext.current.applicationContext.packageManager
    val language = LocalConfiguration.current.locales.toLanguageTags()
    val known = store.settings.apps.keys + store.framework.packages.orEmpty()
    var generation by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { generation++ }
    val catalog by produceState(AppCatalog(), known, language, generation) {
        value = withContext(Dispatchers.IO) {
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val visible = runCatching {
                pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0L))
                    .map { it.activityInfo.packageName }.filter(Targets::allowed).toSet()
            }.getOrDefault(emptySet())
            val names = (visible + known).associateWith { pkg ->
                runCatching {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                        .loadLabel(pm).toString().filterNot { it.isISOControl() }.trim().take(60).ifEmpty { pkg }
                }.getOrDefault(pkg)
            }
            AppCatalog(names, loaded = true)
        }
    }
    return catalog
}

@Composable
internal fun AppIcon(pkg: String) {
    val cache = LocalApps.current.icons
    val pm = LocalContext.current.applicationContext.packageManager
    key(pkg, cache) {
        val icon by produceState<ImageBitmap?>(cache.get(pkg)) {
            if (value == null) value = withContext(Dispatchers.IO) {
                runCatching {
                    pm.getApplicationIcon(pkg).toBitmap(108, 108).asImageBitmap().also { cache.put(pkg, it) }
                }.getOrNull()
            }
        }
        icon?.let { Image(it, null, Modifier.size(39.dp)) } ?: Badge(Symbol.Apps)
    }
}
