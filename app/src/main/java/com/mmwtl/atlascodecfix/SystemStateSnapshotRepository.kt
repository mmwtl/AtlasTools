package com.mmwtl.atlascodecfix

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SystemStateSnapshot(
    val savedAtMs: Long,
    val accessibilityServices: List<String>,
    val notificationListeners: List<String>,
    val homeComponent: String?
) {
    val isEmpty: Boolean
        get() = accessibilityServices.isEmpty() &&
            notificationListeners.isEmpty() &&
            homeComponent.isNullOrBlank()

    fun toJson(): String = JSONObject().apply {
        put("savedAtMs", savedAtMs)
        put("accessibilityServices", JSONArray(accessibilityServices))
        put("notificationListeners", JSONArray(notificationListeners))
        if (!homeComponent.isNullOrBlank()) put("homeComponent", homeComponent)
    }.toString()

    companion object {
        fun fromJson(raw: String?): SystemStateSnapshot? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val json = JSONObject(raw)
                SystemStateSnapshot(
                    savedAtMs = json.optLong("savedAtMs", 0L),
                    accessibilityServices = readStringList(json.optJSONArray("accessibilityServices")),
                    notificationListeners = readStringList(json.optJSONArray("notificationListeners")),
                    homeComponent = json.optString("homeComponent", "").trim().takeIf(String::isNotEmpty)
                )
            }.getOrNull()
        }

        private fun readStringList(array: JSONArray?): List<String> {
            if (array == null) return emptyList()
            val result = LinkedHashSet<String>()
            for (i in 0 until array.length()) {
                val item = array.optString(i, "").trim()
                if (item.contains('/')) result += item
            }
            return result.toList()
        }
    }
}

data class SystemStateDiff(
    val missingAccessibility: List<String>,
    val missingNotificationListeners: List<String>,
    val homeChanged: Boolean
) {
    val hasChanges: Boolean
        get() = missingAccessibility.isNotEmpty() ||
            missingNotificationListeners.isNotEmpty() ||
            homeChanged
}

data class ComponentMergeResult(
    val merged: List<String>,
    val added: List<String>,
    val skippedDisabled: List<String>
)

data class SystemStateCaptureResult(
    val success: Boolean,
    val saved: Boolean,
    val snapshot: SystemStateSnapshot?,
    val diff: SystemStateDiff?,
    val output: String = ""
)

data class SystemStateRestoreResult(
    val success: Boolean,
    val restoredAccessibilityCount: Int = 0,
    val restoredNotificationCount: Int = 0,
    val restoredHome: Boolean = false,
    val skippedDisabledPackages: Set<String> = emptySet(),
    val diffAfter: SystemStateDiff? = null,
    val output: String = ""
) {
    val anythingRestored: Boolean
        get() = restoredAccessibilityCount > 0 || restoredNotificationCount > 0 || restoredHome
}

/**
 * Pure parser, merge, diff and overwrite-protection rules for system permission snapshots
 * (used to survive app-hiding tools like DezzK/stealth that run `pm disable-user` / `pm enable`).
 */
object SystemStateParser {
    internal const val A11Y_START = "__SYS_A11Y_START__"
    internal const val NOTIF_START = "__SYS_NOTIF_START__"
    internal const val HOME_START = "__SYS_HOME_START__"
    internal const val END_MARKER = "__SYS_STATE_END__"
    internal const val ATLAS_LAUNCHER_PACKAGE = "com.geely.atlaslauncher"

    fun parseSnapshot(output: String, nowMs: Long): SystemStateSnapshot? {
        if (output.lineSequence().none { it.trim() == END_MARKER }) return null
        val a11yRaw = section(output, A11Y_START, NOTIF_START)
        val notifRaw = section(output, NOTIF_START, HOME_START)
        val homeRaw = section(output, HOME_START, END_MARKER)
        return SystemStateSnapshot(
            savedAtMs = nowMs,
            accessibilityServices = parseComponentList(a11yRaw),
            notificationListeners = parseComponentList(notifRaw),
            homeComponent = parseHomeComponent(homeRaw)
        )
    }

    fun parseComponentList(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return emptyList()
        val result = LinkedHashSet<String>()
        for (part in trimmed.split(':')) {
            val item = part.trim()
            if (isValidComponent(item)) result += item
        }
        return result.toList()
    }

    fun parseHomeComponent(raw: String): String? {
        return raw.lineSequence()
            .map(String::trim)
            .filter(::isValidComponent)
            .lastOrNull()
    }

    fun packageOf(component: String): String = component.substringBefore('/').trim()

    fun isValidComponent(value: String): Boolean {
        val slash = value.indexOf('/')
        if (slash <= 0 || slash >= value.length - 1) return false
        if (value.any { it.isWhitespace() || it == '\'' || it == '"' || it == ';' || it == ':' }) {
            return false
        }
        return AotPackage.isValidPackageName(value.substring(0, slash))
    }

    fun mergeComponents(
        current: List<String>,
        saved: List<String>,
        isPackageEnabled: (String) -> Boolean
    ): ComponentMergeResult {
        val merged = LinkedHashSet<String>()
        current.filterTo(merged, ::isValidComponent)
        val added = mutableListOf<String>()
        val skippedDisabled = mutableListOf<String>()
        for (item in saved) {
            if (!isValidComponent(item) || item in merged) continue
            val pkg = packageOf(item)
            if (isPackageEnabled(pkg)) {
                merged += item
                added += item
            } else {
                skippedDisabled += item
            }
        }
        return ComponentMergeResult(
            merged = merged.toList(),
            added = added,
            skippedDisabled = skippedDisabled
        )
    }

    fun diff(saved: SystemStateSnapshot, current: SystemStateSnapshot): SystemStateDiff {
        val currentA11y = current.accessibilityServices.toSet()
        val currentNotif = current.notificationListeners.toSet()
        return SystemStateDiff(
            missingAccessibility = saved.accessibilityServices.filter { it !in currentA11y },
            missingNotificationListeners = saved.notificationListeners.filter { it !in currentNotif },
            homeChanged = !saved.homeComponent.isNullOrBlank() && saved.homeComponent != current.homeComponent
        )
    }

    /**
     * Prevents automatic background capture from overwriting a good snapshot with a degraded state
     * right after `pm disable-user` / `pm enable` (when accessibility services or AtlasLauncher HOME
     * were reset by Android).
     */
    fun shouldAutoUpdate(
        previous: SystemStateSnapshot?,
        current: SystemStateSnapshot,
        isPackageEnabled: (String) -> Boolean
    ): Boolean {
        if (current.isEmpty) return false
        if (previous == null || previous.isEmpty) return true

        val trackedPackages = buildSet {
            previous.accessibilityServices.mapTo(this, ::packageOf)
            previous.notificationListeners.mapTo(this, ::packageOf)
            previous.homeComponent?.let { add(packageOf(it)) }
        }
        if (trackedPackages.any { !isPackageEnabled(it) }) return false

        if (previous.accessibilityServices.isNotEmpty() && current.accessibilityServices.isEmpty()) {
            return false
        }
        val previousHome = previous.homeComponent
        if (previousHome != null &&
            packageOf(previousHome) == ATLAS_LAUNCHER_PACKAGE &&
            current.homeComponent != previousHome
        ) {
            return false
        }
        return true
    }

    private fun section(output: String, startMarker: String, endMarker: String): String {
        val lines = output.lines()
        val startIdx = lines.indexOfFirst { it.trim() == startMarker }
        if (startIdx < 0) return ""
        val endIdx = lines.indexOfFirst { it.trim() == endMarker }
        if (endIdx <= startIdx) return ""
        return lines.subList(startIdx + 1, endIdx).joinToString("\n")
    }
}

/**
 * Saves and restores Android system bindings that `pm disable-user` resets
 * (Accessibility services, Notification listeners, default HOME, and AtlasLauncher widget bind).
 * Uses plain ADB/Telnet shell commands without root and shares [DeviceOperationLock].
 */
class SystemStateSnapshotRepository(
    private val adb: AdbCommandExecutor,
    private val prefs: CodecFixPrefs,
    private val isPackageEnabled: (String) -> Boolean,
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    suspend fun capture(manual: Boolean): SystemStateCaptureResult = withContext(Dispatchers.IO) {
        DeviceOperationLock.mutex.withLock {
            val read = readCurrentLocked()
            if (read.snapshot == null) {
                return@withLock SystemStateCaptureResult(
                    success = false,
                    saved = false,
                    snapshot = prefs.systemStateSnapshot,
                    diff = null,
                    output = read.output
                )
            }
            val current = read.snapshot
            val previous = prefs.systemStateSnapshot
            val shouldSave = manual || SystemStateParser.shouldAutoUpdate(previous, current, isPackageEnabled)
            val effectiveSaved = if (shouldSave) {
                prefs.systemStateSnapshot = current
                current
            } else {
                previous
            }
            SystemStateCaptureResult(
                success = true,
                saved = shouldSave,
                snapshot = effectiveSaved,
                diff = effectiveSaved?.let { SystemStateParser.diff(it, current) },
                output = read.output
            )
        }
    }

    suspend fun restore(): SystemStateRestoreResult = withContext(Dispatchers.IO) {
        DeviceOperationLock.mutex.withLock {
            val saved = prefs.systemStateSnapshot
                ?: return@withLock SystemStateRestoreResult(success = false, output = "No saved snapshot")
            val read = readCurrentLocked()
            val current = read.snapshot
                ?: return@withLock SystemStateRestoreResult(success = false, output = read.output)

            val a11yMerge = SystemStateParser.mergeComponents(
                current.accessibilityServices,
                saved.accessibilityServices,
                isPackageEnabled
            )
            val notifMerge = SystemStateParser.mergeComponents(
                current.notificationListeners,
                saved.notificationListeners,
                isPackageEnabled
            )

            val skippedPackages = linkedSetOf<String>()
            a11yMerge.skippedDisabled.mapTo(skippedPackages, SystemStateParser::packageOf)
            notifMerge.skippedDisabled.mapTo(skippedPackages, SystemStateParser::packageOf)

            val commands = mutableListOf<String>()
            var willRestoreA11y = false
            var willRestoreNotif = false
            var willRestoreHome = false

            if (a11yMerge.added.isNotEmpty()) {
                val joined = a11yMerge.merged.joinToString(":")
                commands += "settings put secure enabled_accessibility_services ${joined.shellQuote()}"
                commands += "settings put secure accessibility_enabled 1"
                willRestoreA11y = true
            }
            if (notifMerge.added.isNotEmpty()) {
                val joined = notifMerge.merged.joinToString(":")
                commands += "settings put secure enabled_notification_listeners ${joined.shellQuote()}"
                willRestoreNotif = true
            }
            val savedHome = saved.homeComponent
            if (savedHome != null && SystemStateParser.isValidComponent(savedHome) &&
                savedHome != current.homeComponent
            ) {
                val homePkg = SystemStateParser.packageOf(savedHome)
                if (isPackageEnabled(homePkg)) {
                    commands += "cmd package set-home-activity ${savedHome.shellQuote()}"
                    willRestoreHome = true
                } else {
                    skippedPackages += homePkg
                }
            }
            if (isPackageEnabled(SystemStateParser.ATLAS_LAUNCHER_PACKAGE)) {
                commands += "appwidget grantbind --package ${SystemStateParser.ATLAS_LAUNCHER_PACKAGE} --user 0"
            }

            if (commands.isEmpty()) {
                return@withLock SystemStateRestoreResult(
                    success = true,
                    skippedDisabledPackages = skippedPackages,
                    diffAfter = SystemStateParser.diff(saved, current)
                )
            }

            val combinedOutput = StringBuilder()
            for (cmd in commands) {
                val result = executeCatching(cmd, COMMAND_TIMEOUT_MS)
                if (result.displayOutput.isNotBlank()) {
                    if (combinedOutput.isNotEmpty()) combinedOutput.append('\n')
                    combinedOutput.append(result.displayOutput)
                }
                if (!result.succeeded) {
                    return@withLock SystemStateRestoreResult(
                        success = false,
                        skippedDisabledPackages = skippedPackages,
                        output = combinedOutput.toString()
                    )
                }
            }

            val after = readCurrentLocked().snapshot
            SystemStateRestoreResult(
                success = true,
                restoredAccessibilityCount = if (willRestoreA11y) a11yMerge.added.size else 0,
                restoredNotificationCount = if (willRestoreNotif) notifMerge.added.size else 0,
                restoredHome = willRestoreHome,
                skippedDisabledPackages = skippedPackages,
                diffAfter = after?.let { SystemStateParser.diff(saved, it) },
                output = combinedOutput.toString()
            )
        }
    }

    private data class ReadResult(
        val snapshot: SystemStateSnapshot?,
        val output: String
    )

    private suspend fun readCurrentLocked(): ReadResult {
        val result = executeCatching(buildReadCommand(), COMMAND_TIMEOUT_MS)
        if (!result.succeeded) {
            return ReadResult(snapshot = null, output = result.displayOutput)
        }
        return ReadResult(
            snapshot = SystemStateParser.parseSnapshot(result.stdout, nowMs()),
            output = result.displayOutput
        )
    }

    private suspend fun executeCatching(command: String, timeoutMs: Long): AdbCommandResult {
        return try {
            adb.execute(command, timeoutMs)
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            Log.e(TAG, "ADB command invocation failed", t)
            AdbCommandResult.failure(
                AdbCommandFailureKind.TRANSPORT,
                t.message ?: t.javaClass.simpleName
            )
        }
    }

    internal companion object {
        private const val TAG = "AtlasToolsSysState"
        internal const val COMMAND_TIMEOUT_MS = 15_000L

        internal fun buildReadCommand(): String = listOf(
            "echo ${SystemStateParser.A11Y_START}",
            "settings get secure enabled_accessibility_services 2>/dev/null",
            "echo ${SystemStateParser.NOTIF_START}",
            "settings get secure enabled_notification_listeners 2>/dev/null",
            "echo ${SystemStateParser.HOME_START}",
            "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null",
            "echo ${SystemStateParser.END_MARKER}"
        ).joinToString("; ")

        private fun String.shellQuote(): String = "'" + replace("'", "'\"'\"'") + "'"
    }
}
