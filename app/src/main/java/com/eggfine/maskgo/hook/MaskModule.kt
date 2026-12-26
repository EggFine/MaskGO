package com.eggfine.maskgo.hook

import android.app.Application
import android.app.Instrumentation
import android.util.Log
import com.eggfine.maskgo.AUDIT_KEY
import com.eggfine.maskgo.Profile
import com.eggfine.maskgo.Rule
import com.eggfine.maskgo.Settings
import com.eggfine.maskgo.Targets
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import io.github.libxposed.api.error.XposedFrameworkError
import java.util.concurrent.atomic.AtomicBoolean

class MaskModule : XposedModule() {
    private val started = AtomicBoolean()
    private lateinit var access: AccessPolicy
    private lateinit var profile: Profile
    @Volatile private var process: String? = null

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        process = if (param.isSystemServer) null else param.processName
    }

    override fun onPackageReady(param: PackageReadyParam) {
        val pkg = param.packageName
        if (!Targets.accepts(pkg, process, param.isFirstPackage) || !started.compareAndSet(false, true)) return
        try {
            if (frameworkProperties and XposedInterface.PROP_CAP_REMOTE == 0L) {
                report(Log.WARN, "remote_preferences_unavailable")
                return
            }
            val prefs = getRemotePreferences(Settings.GROUP)
            val values = prefs.all
            profile = Settings.forTarget(values, pkg) ?: return
            val recorder = if (profile.privacy.audit) attachRecorder(values[AUDIT_KEY] as? String) else null
            recorder?.observe(prefs)
            access = AccessPolicy(profile) { rule, outcome -> recorder?.add(rule, outcome) }
            val requests = plan(profile)
            val boundaries = if (profile.privacy.auditOnly) emptyMap() else installBoundaries(profile, param.classLoader)
            val installed = requests.count { install(it, param.classLoader, source = boundaries[it.owner]) }
            val revision = (values[Settings.REVISION] as? String)?.toLongOrNull()
            report(Log.INFO, "installed=$installed/${requests.size} revision=$revision")
        } catch (e: Exception) {
            report(Log.WARN, "setup_skipped reason=${e.javaClass.simpleName}")
        } catch (e: LinkageError) {
            report(Log.WARN, "setup_skipped reason=${e.javaClass.simpleName}")
        } catch (e: XposedFrameworkError) {
            report(Log.WARN, "setup_skipped reason=${e.javaClass.simpleName}")
        }
    }

    private fun attachRecorder(session: String?): AccessRecorder? {
        if (session.isNullOrBlank()) return null
        return runCatching {
            val recorder = AccessRecorder(session) { report(Log.WARN, "audit_delivery_unavailable") }
            val start = Instrumentation::class.java.getDeclaredMethod("callApplicationOnCreate", Application::class.java)
            hook(start).setId("maskgo.audit.context").intercept { chain ->
                (chain.getArg(0) as? Application)?.let(recorder::attach)
                chain.proceed()
            }
            recorder
        }.onFailure { report(Log.WARN,"audit_context_unavailable") }.getOrNull()
    }

    private fun installBoundaries(profile: Profile, loader: ClassLoader): Map<String, ReadBoundary> {
        val sources = mutableMapOf<String, ReadBoundary>()
        fun protect(root: Rule, owner: Class<*>, vararg readers: Rule) {
            if (root !in profile.rules) return
            val disabled = readers.toSet() - profile.rules
            if (disabled.isEmpty()) return
            val boundary = ReadBoundary()
            // Reuse the signature catalog only. These entry points always proceed
            // to the original implementation and never apply their replacement.
            val guards = plan(profile.copy(rules = disabled))
            val count = guards.count { install(it, loader, delegate = boundary) }
            if (count > 0) sources[owner.name] = boundary
            if (count != guards.size) report(Log.WARN, "isolation=$count/${guards.size} source=$root")
        }
        protect(Rule.DEFAULT_LOCALE, java.util.Locale::class.java, Rule.LOCALE_LIST, Rule.ICU_LOCALE)
        protect(Rule.TIME_ZONE, java.util.TimeZone::class.java, Rule.ICU_ZONE)
        return sources
    }

    private fun install(
        binding: Binding, loader: ClassLoader,
        source: ReadBoundary? = null, delegate: ReadBoundary? = null,
    ): Boolean {
        try {
            val type = Class.forName(binding.owner, false, loader)
            val method = type.getDeclaredMethod(binding.method, *binding.parameters.toTypedArray())
            val hasArguments = binding.parameters.isNotEmpty()
            val mode = if (profile.privacy.auditOnly || binding.rule?.let(profile.privacy::blocks) == true)
                XposedInterface.ExceptionMode.PASSTHROUGH else XposedInterface.ExceptionMode.DEFAULT
            hook(method).setId(binding.id)
                .setExceptionMode(mode)
                .intercept { chain ->
                    if (delegate != null) return@intercept delegate.original { chain.proceed() }
                    if (source?.active == true) return@intercept chain.proceed()
                    val result = access.evaluate(binding, if (hasArguments) chain.getArg(0) else null) { chain.proceed() }
                    result
                }
            return true
        } catch (e: Exception) {
            report(Log.WARN, "skip=${binding.id} reason=${e.javaClass.simpleName}")
        } catch (e: LinkageError) {
            report(Log.WARN, "skip=${binding.id} reason=${e.javaClass.simpleName}")
        } catch (e: XposedFrameworkError) {
            report(Log.WARN, "skip=${binding.id} reason=${e.javaClass.simpleName}")
        }
        return false
    }

    private fun report(level: Int, message: String) {
        runCatching { log(level, "MaskGO", message) }
    }
}
