package com.eggfine.maskgo

import org.json.JSONObject
import java.io.InputStream

/** A user-selected document. Do not include LSPosed permissions or the activation state. */
object Backup {
    private const val SIZE_LIMIT = 512 * 1024
    private const val FORMAT = "MaskGO/4"

    fun write(settings: Settings): ByteArray {
        val profiles = JSONObject(settings.values() - "enabled" - Settings.REVISION)
        val document = JSONObject().put("format", FORMAT).put("profiles", profiles)
        return document.toString(2).toByteArray().also { require(it.size <= SIZE_LIMIT) }
    }

    fun read(input: InputStream): Settings {
        val bytes = input.readNBytes(SIZE_LIMIT + 1)
        require(bytes.size in 1..SIZE_LIMIT)
        val json = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        val format = json.getString("format")
        require(format in setOf(FORMAT, "MaskGO/3", "MaskGO/2", "MaskGO/1"))
        val profiles = json.getJSONObject("profiles")
        val values = mutableMapOf("enabled" to "true", Settings.REVISION to "1")
        for (key in profiles.keys()) {
            require(key == "default" || key.startsWith("app.") ||
                (format == FORMAT && key.startsWith(Settings.TEMPLATE)))
            values[key] = profiles.get(key) as String
        }
        return requireNotNull(Settings.read(values))
    }
}
