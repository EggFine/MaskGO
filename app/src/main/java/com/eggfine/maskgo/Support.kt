package com.eggfine.maskgo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore

internal const val BINANCE_ID = "541486885"

internal enum class SupportChannel(
    val title: String,
    val appName: String,
    val packageName: String,
    val fileName: String? = null,
) {
    WECHAT("微信支付", "微信", "com.tencent.mm", "wechat.png"),
    ALIPAY("支付宝", "支付宝", "com.eg.android.AlipayGphone", "alipay.jpg"),
    USDT("USDT", "币安", "com.binance.dev");

    val asset get() = fileName?.let { "support/$it" }
    val mime get() = when (this) {
        WECHAT -> "image/png"
        ALIPAY -> "image/jpeg"
        USDT -> null
    }

    fun open(context: Context): Boolean = runCatching {
        val launcher = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        context.startActivity(launcher)
        true
    }.getOrDefault(false)
}

internal fun copyBinanceId(context: Context): Boolean = runCatching {
    val clipboard = requireNotNull(context.getSystemService(ClipboardManager::class.java))
    clipboard.setPrimaryClip(ClipData.newPlainText("币安 ID", BINANCE_ID))
    true
}.getOrDefault(false)

/** Keep the original encoded bytes, and never expose a partially written gallery item. */
internal fun saveSupportCode(context: Context, channel: SupportChannel): Boolean {
    val asset = channel.asset ?: return false
    val resolver = context.contentResolver
    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "MaskGO_${System.currentTimeMillis()}_${channel.fileName}")
        put(MediaStore.Images.Media.MIME_TYPE, channel.mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MaskGO")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    return runCatching {
        val uri = resolver.insert(collection, values) ?: return false
        var published = false
        try {
            context.assets.open(asset).use { input ->
                requireNotNull(resolver.openOutputStream(uri)).use { output ->
                    check(input.copyTo(output) > 0L)
                }
            }
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            published = resolver.update(uri, done, null, null) == 1
            published
        } finally {
            if (!published) runCatching { resolver.delete(uri, null, null) }
        }
    }.getOrDefault(false)
}
