package com.eggfine.maskgo

import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import org.junit.Assert.*
import org.junit.Test

class SupportTest {
    @Test fun qrAssetsMatchThePublishedChannels() {
        val original = mapOf(
            SupportChannel.WECHAT to "70370901df1b8f39c1ff0493b2e8a5a209b9bf8e5ca0523ea20d78ffe10be2a1",
            SupportChannel.ALIPAY to "e1d32f445cf4fcf5b39e74addc3e03ea559e44cadc157a049b842f1711aedc42",
        )
        for ((channel, expected) in original) {
            val file = File("src/main/assets", requireNotNull(channel.asset))
            val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            assertEquals(expected, HexFormat.of().formatHex(hash))
        }
        assertEquals("image/png", SupportChannel.WECHAT.mime)
        assertEquals("image/jpeg", SupportChannel.ALIPAY.mime)
        assertNull(SupportChannel.USDT.asset)
        assertNull(SupportChannel.USDT.mime)
    }

    @Test fun supportPageAndAppUseTheSamePaymentDetails() {
        val page = File("../docs/support.md").readText()
        assertEquals("541486885", BINANCE_ID)
        assertEquals(2, page.split(BINANCE_ID).size - 1)
        for (channel in SupportChannel.entries) {
            channel.asset?.let { assertTrue(page.contains("assets/$it")) }
        }
        assertEquals("com.tencent.mm", SupportChannel.WECHAT.packageName)
        assertEquals("com.eg.android.AlipayGphone", SupportChannel.ALIPAY.packageName)
        assertEquals("com.binance.dev", SupportChannel.USDT.packageName)
    }
}
