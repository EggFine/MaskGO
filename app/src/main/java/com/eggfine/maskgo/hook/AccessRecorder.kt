package com.eggfine.maskgo.hook

import android.app.Application
import android.os.Bundle
import android.content.SharedPreferences
import java.util.concurrent.ScheduledFuture
import com.eggfine.maskgo.*
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Aggregate in-process. Never retain the intercepted argument, return value or exception. */
internal class AccessRecorder(private val session: String, private val warn: () -> Unit) {
    private var counts = IntArray(AuditFormat.size)
    private var times = LongArray(AuditFormat.size)
    private var pending: ScheduledFuture<*>? = null
    private val retryOnRefresh = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == AUDIT_PING && app != null) synchronized(this) {
            if (failures > 0 && counts.any { it > 0 }) {
                failures = 0
                if (pending?.cancel(false) == true) pending = null
                schedule()
            }
        }
    }

    fun observe(preferences: SharedPreferences) {
        runCatching { preferences.registerOnSharedPreferenceChangeListener(retryOnRefresh) }
    }
    private var warned = false
    private var persisted = false
    private var failures = 0
    @Volatile private var app: Application? = null
    @Volatile private var worker: Thread? = null
    private val queue = ScheduledThreadPoolExecutor(1) { job ->
        Thread(job, "MaskGO audit").apply { isDaemon = true; worker = this }
    }.apply { setKeepAliveTime(15, TimeUnit.SECONDS); allowCoreThreadTimeOut(true) }

    fun attach(application: Application) {
        app = application
        synchronized(this) { if (counts.any { it != 0 }) schedule() }
    }

    fun add(rule: Rule, outcome: Outcome) {
        if (Thread.currentThread() === worker) return
        try {
            synchronized(this) {
                val i = AuditFormat.index(rule, outcome)
                times[i] = System.currentTimeMillis()
                if (counts[i] < AUDIT_LIMIT) counts[i]++
                if (app != null) schedule()
            }
        } catch (_: RuntimeException) { /* Telemetry must not change a host result. */ }
    }

    private fun schedule() {
        if (pending != null) return
        val delay = if (failures == 0) 350L else (2_000L shl minOf(4, failures - 1))
        pending = queue.schedule(::flush, delay, TimeUnit.MILLISECONDS)
    }

    private fun flush() {
        val data = synchronized(this) {
            val snapshot = counts to times
            counts = IntArray(AuditFormat.size)
            times = LongArray(AuditFormat.size)
            pending = null
            snapshot
        }
        if (data.first.none { it != 0 }) return
        val success = runCatching {
            val args = Bundle().apply { putIntArray("counts", data.first); putLongArray("times", data.second) }
            val context = app ?: return@runCatching false
            if (!persisted) {
                persisted = runCatching {
                    context.contentResolver.takePersistableUriPermission(auditUri, AUDIT_WRITE_GRANT)
                }.isSuccess
            }
            context.contentResolver.call(auditUri, AUDIT_WRITE, session, args)?.getBoolean("ok") == true
        }.getOrDefault(false)
        if (success) {
            synchronized(this) { failures = 0 }
        } else {
            persisted = false
            synchronized(this) {
                failures++
                if (failures <= 4) schedule()
                for (i in data.first.indices) {
                    counts[i] = minOf(AUDIT_LIMIT, data.first[i] + counts[i])
                    times[i] = maxOf(times[i], data.second[i])
                }
            }
            if (!warned) { warned = true; warn() }
        }
    }
}
