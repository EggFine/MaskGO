package com.eggfine.maskgo

import android.app.Application
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

enum class Connection(val label: String) {
    LOCAL("仅本地"), SAVING("同步中"), SYNCED("已同步"), ERROR("同步失败"), UNSUPPORTED("框架不兼容")
}

data class Framework(
    val status: Connection = Connection.LOCAL, val name: String? = null,
    val packages: List<String>? = null, val processes: Map<String, String> = emptyMap(),
)

class MaskApplication : Application(), XposedServiceHelper.OnServiceListener {
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sync = Channel<Unit>(Channel.CONFLATED)
    private var service: XposedService? = null
    private var debounce: Job? = null
    private lateinit var local: SharedPreferences
    private var fresh = false

    var settings by mutableStateOf(Settings(regions.random().create()))
        private set
    var framework by mutableStateOf(Framework())
        private set
    var selected by mutableStateOf<String?>(null)
        private set
    private var drafts by mutableStateOf(emptyMap<String?, Profile>())
    val profile get() = drafts[selected] ?: settings.profile(selected)
    var savedAt by mutableLongStateOf(0L)
        private set
    var appearance by mutableIntStateOf(0)
        private set
    val auditDatabase by lazy { AuditDatabase(this) }
    private val session by lazy {
        display.getString(AUDIT_KEY, null) ?: java.util.UUID.randomUUID().toString().also { id ->
            display.edit(commit = true) { putString(AUDIT_KEY, id) }
        }
    }
    private val display by lazy { getSharedPreferences("display", MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        if (getProcessName() != packageName) return
        local = getSharedPreferences(Settings.GROUP, MODE_PRIVATE)
        val existing = Settings.read(local.all)
        fresh = existing == null || display.getBoolean("fresh", false)
        if (existing != null) settings = existing else {
            local.replace(settings.values())
            display.edit { putBoolean("fresh", true) }
        }
        appearance = display.getInt("mode", 0).coerceIn(0, 2)
        savedAt = display.getLong("savedAt", 0L)
        selected = display.getString("target", null)?.takeIf { it in settings.apps }
        // One writer survives Activity recreation and coalesces edits while Binder is busy.
        main.launch {
            for (signal in sync) {
                val client = service ?: continue
                val snapshot = settings
                val restore = fresh
                val outcome = withContext(Dispatchers.IO) {
                    try {
                        publish(client, snapshot, restore)
                    } catch (_: Exception) {
                        Publication(Framework(Connection.ERROR))
                    }
                }
                if (client !== service || snapshot !== settings) continue
                outcome.restored?.let {
                    settings = it
                    local.replace(it.values())
                }
                framework = outcome.framework
                if (framework.status == Connection.SYNCED) {
                    fresh = false
                    display.edit { putBoolean("fresh", false) }
                }
            }
        }
        XposedServiceHelper.registerListener(this)
    }

    internal data class Publication(val framework: Framework, val restored: Settings? = null)

    internal fun publish(client: XposedService, snapshot: Settings, restore: Boolean): Publication {
        val api = client.apiVersion
        val name = "${client.frameworkName}（API $api）"
        if (api < 102 || client.frameworkProperties and XposedService.PROP_CAP_REMOTE == 0L) {
            return Publication(Framework(Connection.UNSUPPORTED, name))
        }
        val prefs = client.getRemotePreferences(Settings.GROUP)
        val restored = if (restore) Settings.read(prefs.all) else null
        val merged = (restored ?: snapshot).values() + (AUDIT_KEY to session) +
            (AUDIT_PING to android.os.SystemClock.elapsedRealtimeNanos().toString())
        val ok = prefs.replace(merged, blocking = true)
        val packages = runCatching { client.scope.filter(Targets::allowed).distinct().sorted() }.getOrNull()
        if (ok && packages != null) updateAuditGrants(packages, restored ?: snapshot)
        val processes = runCatching {
            client.runningTargets.associate { it.processName to it.state.name }
        }.getOrDefault(emptyMap())
        val status = if (ok) Connection.SYNCED else Connection.ERROR
        return Publication(Framework(status, name, packages, processes), restored)
    }

    // Grant one non-readable endpoint to scoped packages only. A URI grant also
    // makes this provider visible to modern clients without modifying their manifest.
    private fun updateAuditGrants(packages: List<String>, config: Settings) {
        val previous = display.getStringSet("writers", emptySet()).orEmpty()
        val wanted = packages.filter { config.enabled && config.profile(it).privacy.audit }.toSet()
        runCatching { auditDatabase.setWriters(wanted) }
        val remaining = (previous - wanted).filter { pkg ->
            runCatching { revokeUriPermission(pkg, auditUri, AUDIT_WRITE_GRANT) }.isFailure
        }
        wanted.forEach { pkg -> runCatching { grantUriPermission(pkg, auditUri, AUDIT_WRITE_GRANT or android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) } }
        display.edit { putStringSet("writers", wanted + remaining) }
    }

    // KTX edit(commit = true) discards the remote result. Only report a successful commit as synced.
    @android.annotation.SuppressLint("UseKtx")
    private fun SharedPreferences.replace(values: Map<String, String>, blocking: Boolean = false): Boolean {
        val editor = edit().clear()
        values.forEach { (key, value) -> editor.putString(key, value) }
        if (blocking) return editor.commit()
        editor.apply()
        return true
    }

    override fun onServiceBind(service: XposedService) {
        main.launch {
            this@MaskApplication.service = service
            framework = Framework(Connection.SAVING)
            refresh()
        }
    }

    override fun onServiceDied(service: XposedService) {
        main.launch {
            if (this@MaskApplication.service === service) {
                this@MaskApplication.service = null
                framework = Framework()
            }
        }
    }

    fun refresh() {
        debounce?.cancel()
        if (service == null) return
        framework = framework.copy(status = Connection.SAVING)
        sync.trySend(Unit)
    }

    fun flush() {
        if (debounce?.isActive == true) refresh()
    }

    private fun save(next: Settings, typing: Boolean = false) {
        if (next == settings) return
        val updated = next.copy(revision = settings.revision + 1)
        local.replace(updated.values())
        settings = updated
        savedAt = System.currentTimeMillis()
        fresh = false
        display.edit { putBoolean("fresh", false); putLong("savedAt", savedAt) }
        debounce?.cancel()
        if (service == null) return
        framework = framework.copy(status = Connection.SAVING)
        if (!typing) refresh() else debounce = main.launch {
            delay(450)
            sync.trySend(Unit)
        }
    }

    fun edit(p: Profile, typing: Boolean = false) {
        if (p.error() == null) {
            drafts = drafts - selected
            save(settings.change(selected, p), typing)
        } else {
            drafts = drafts + (selected to p)
            // Switches remain independent of an unfinished numeric or text field.
            val valid = settings.profile(selected)
            if (p.rules != valid.rules) save(settings.change(selected, valid.copy(rules = p.rules)))
        }
    }

    fun discard() { drafts = drafts - selected }
    fun restore(backup: Settings) {
        drafts = emptyMap()
        choose(null)
        save(backup.copy(revision = settings.revision, enabled = settings.enabled))
    }
    fun enable(value: Boolean) = save(settings.copy(enabled = value))
    fun choose(pkg: String?) {
        if (pkg != null && pkg !in settings.apps) save(settings.change(pkg, settings.global))
        selected = pkg
        display.edit { putString("target", pkg) }
    }
    fun remove(pkg: String) {
        if (selected == pkg) choose(null)
        drafts = drafts - pkg
        save(settings.copy(apps = settings.apps - pkg))
    }
    fun theme(index: Int) {
        appearance = index
        display.edit { putInt("mode", index) }
    }
}
