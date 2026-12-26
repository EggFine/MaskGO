package com.eggfine.maskgo

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import java.time.Instant
import java.time.ZoneId
import android.os.Bundle
import android.os.Binder
import android.os.Process
import androidx.core.database.sqlite.transaction
import androidx.core.net.toUri

internal val auditUri: Uri get() = "content://$AUDIT_AUTHORITY/counts".toUri()
internal const val AUDIT_WRITE_GRANT = Intent.FLAG_GRANT_WRITE_URI_PERMISSION

/** Write-only endpoint. No access to profiles or history is exposed to calling apps. */
class AuditProvider : ContentProvider() {
    private val database by lazy { AuditDatabase(requireNotNull(context)) }
    private val display by lazy { requireNotNull(context).getSharedPreferences("display", Context.MODE_PRIVATE) }
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != AUDIT_WRITE || !Process.myUserHandle().equals(Binder.getCallingUserHandle())) return null
        return try {
            // ContentProvider verifies the attribution package against Binder's UID.
            val pkg = callingPackage?.takeIf(Targets::allowed) ?: return null
            val grant = requireNotNull(context).checkUriPermission(auditUri, Binder.getCallingPid(),
                Binder.getCallingUid(), AUDIT_WRITE_GRANT)
            if (grant != PackageManager.PERMISSION_GRANTED) return null
            val session = display.getString(AUDIT_KEY, null) ?: return null
            if (session != arg || session.isBlank()) return null
            val counts = extras?.getIntArray("counts") ?: return null
            val times = extras.getLongArray("times") ?: return null
            if (!AuditFormat.valid(counts) || times.size != counts.size) return null
            if (!database.allowed(pkg)) return null
            database.increment(pkg, counts, times)
            Bundle().apply { putBoolean("ok", true) }
        } catch (_: Exception) { null }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

/** Private per-hour counters. Both processes use the same SQLite transactions. */
class AuditDatabase(context: Context) : SQLiteOpenHelper(context, "access.db", null, 2) {
    init { setWriteAheadLoggingEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        installWriters(db)
        db.execSQL("""CREATE TABLE activity (
            bucket INTEGER NOT NULL, pkg TEXT NOT NULL, item TEXT NOT NULL,
            outcome TEXT NOT NULL, hits INTEGER NOT NULL, last INTEGER NOT NULL,
            PRIMARY KEY(bucket,pkg,item,outcome)) WITHOUT ROWID""")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) installWriters(db)
    }
    private fun installWriters(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE writers(pkg TEXT PRIMARY KEY) WITHOUT ROWID")
    }
    fun allowed(pkg: String): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM writers WHERE pkg=?", arrayOf(pkg),
    ).use { it.moveToFirst() }
    fun setWriters(wanted: Set<String>) {
        writableDatabase.transaction(exclusive = false) {
            delete("writers", null, null)
            for (pkg in wanted) execSQL("INSERT INTO writers VALUES (?)", arrayOf(pkg))
        }
    }
    private fun expire(db: SQLiteDatabase, now: Long) {
        db.delete("activity","bucket < ?",arrayOf(AuditFormat.oldest(now).toString()))
    }

    fun increment(pkg: String, counts: IntArray, times: LongArray) {
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.transaction(exclusive = false) {
            expire(db, now)
            db.compileStatement("""INSERT INTO activity(bucket,pkg,item,outcome,hits,last)
                VALUES(?,?,?,?,?,?) ON CONFLICT(bucket,pkg,item,outcome)
                DO UPDATE SET hits=hits+excluded.hits,last=MAX(last,excluded.last)""").use { insert ->
                insert.bindString(2, pkg)
                val width = counts.size / Rule.entries.size
                for ((i, n) in counts.withIndex()) if (n > 0) {
                    val at = times[i].coerceAtMost(now)
                    if (at < AuditFormat.oldest(now)) continue
                    insert.bindLong(1, AuditFormat.start(at))
                    insert.bindLong(6, at)
                    insert.bindString(3, AuditFormat.rule(i, width).name)
                    insert.bindString(4, AuditFormat.outcome(i, width).name)
                    insert.bindLong(5, n.toLong())
                    insert.execute()
                }
            }
        }
    }

    /** Only fetch aggregated numbers for the dashboard, even with a full week of history. */
    fun overview(now: Long = System.currentTimeMillis()): AuditOverview {
        val db = writableDatabase
        expire(db, now)
        val zone = ZoneId.systemDefault()
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val midnight = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val hourly = LongArray(24)
        var refused = 0L
        db.rawQuery("""SELECT bucket, SUM(hits), SUM(CASE WHEN outcome IN (?,?) THEN hits ELSE 0 END)
            FROM activity WHERE last BETWEEN ? AND ? GROUP BY bucket""",
            arrayOf(Outcome.BLOCKED.name, Outcome.DENIED.name, midnight.toString(), now.toString())).use { c ->
            while (c.moveToNext()) {
                val localHour = Instant.ofEpochMilli(maxOf(midnight, c.getLong(0))).atZone(zone).hour
                hourly[localHour] += c.getLong(1)
                refused += c.getLong(2)
            }
        }
        val recent = buildList {
            db.rawQuery("""SELECT pkg, MAX(last), SUM(hits) FROM activity WHERE last <= ?
                GROUP BY pkg ORDER BY MAX(last) DESC LIMIT 4""", arrayOf(now.toString())).use { c ->
                while (c.moveToNext()) add(RecentAccess(c.getString(0), c.getLong(1), c.getLong(2)))
            }
        }
        return AuditOverview(hourly.toList(), refused, recent)
    }

    fun rows(): List<AuditRow> = buildList {
        val db = writableDatabase
        expire(db, System.currentTimeMillis())
        db.rawQuery("SELECT pkg,item,outcome,hits,last,bucket FROM activity ORDER BY last DESC, hits DESC", null).use { c ->
            while (c.moveToNext()) {
                val rule = runCatching { Rule.valueOf(c.getString(1)) }.getOrNull() ?: continue
                val result = runCatching { Outcome.valueOf(c.getString(2)) }.getOrNull() ?: continue
                add(AuditRow(c.getString(0), rule, result, c.getLong(3), c.getLong(4), c.getLong(5)))
            }
        }
    }

    fun clear(pkg: String?) {
        if (pkg == null) writableDatabase.delete("activity", null, null)
        else writableDatabase.delete("activity", "pkg=?", arrayOf(pkg))
    }
}
