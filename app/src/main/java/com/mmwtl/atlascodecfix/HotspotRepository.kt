package com.mmwtl.atlascodecfix

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

enum class HotspotState {
    ENABLED,
    ENABLING,
    DISABLING,
    DISABLED,
    UNKNOWN
}

enum class HotspotDisableOutcome {
    DISABLED,
    ALREADY_DISABLED,
    SKIPPED_CARPLAY_ACTIVE,
    FAILED
}

data class HotspotStatus(
    val hotspotState: HotspotState,
    val carplayStatusProp: String?,
    val output: String,
    val commandSuccess: Boolean
) {
    val isCarplayActive: Boolean
        get() = carplayStatusProp == "1"
}

data class HotspotDisableResult(
    val outcome: HotspotDisableOutcome,
    val beforeStatus: HotspotStatus? = null,
    val afterStatus: HotspotStatus? = null,
    val output: String = "",
    val retryable: Boolean = false
) {
    val succeeded: Boolean
        get() = outcome != HotspotDisableOutcome.FAILED
}

/**
 * Pure parser for the framed shell snapshot produced by [HotspotRepository.buildStatusCommand].
 */
object HotspotStatusParser {
    internal const val CARPLAY_STATUS_START = "__HOTSPOT_CARPLAY_START__"
    internal const val WIFI_DUMPSYS_START = "__HOTSPOT_WIFI_DUMPSYS_START__"
    internal const val END_MARKER = "__HOTSPOT_STATUS_END__"

    fun hasEndMarker(output: String): Boolean =
        output.lineSequence().any { it.trim() == END_MARKER }

    fun parse(output: String, commandExitSucceeded: Boolean): HotspotStatus {
        val complete = commandExitSucceeded && hasEndMarker(output)
        if (!complete) {
            return HotspotStatus(
                hotspotState = HotspotState.UNKNOWN,
                carplayStatusProp = null,
                output = output,
                commandSuccess = false
            )
        }

        val carplayRaw = section(output, CARPLAY_STATUS_START, WIFI_DUMPSYS_START).trim()
        val dumpsysRaw = section(output, WIFI_DUMPSYS_START, END_MARKER)

        return HotspotStatus(
            hotspotState = parseHotspotState(dumpsysRaw),
            carplayStatusProp = carplayRaw.takeIf(String::isNotEmpty),
            output = output,
            commandSuccess = true
        )
    }

    private fun section(output: String, startMarker: String, endMarker: String): String {
        val lines = output.lines()
        val startIdx = lines.indexOfFirst { it.trim() == startMarker }
        if (startIdx < 0) return ""
        val endIdx = lines.indexOfFirst { it.trim() == endMarker }
        if (endIdx <= startIdx) return ""
        return lines.subList(startIdx + 1, endIdx).joinToString("\n")
    }

    internal fun parseHotspotState(dumpsys: String): HotspotState {
        var softApManagerState: HotspotState? = null
        var wifiApState: HotspotState? = null
        var inSoftApManager = false

        for (line in dumpsys.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            if (trimmed.startsWith("SoftApManager:")) {
                inSoftApManager = true
                continue
            }
            if (inSoftApManager) {
                if (trimmed.startsWith("curState=")) {
                    val stateName = trimmed.removePrefix("curState=").trim()
                    softApManagerState = when (stateName) {
                        "StartedState" -> HotspotState.ENABLED
                        "IdleState" -> HotspotState.DISABLED
                        else -> softApManagerState
                    }
                    inSoftApManager = false
                    continue
                }
                if (!line.startsWith(" ") && !line.startsWith("\t") && trimmed.endsWith(":")) {
                    inSoftApManager = false
                }
            }

            parseWifiApStateLine(trimmed)?.let { wifiApState = it }
        }

        return softApManagerState ?: wifiApState ?: HotspotState.UNKNOWN
    }

    private fun parseWifiApStateLine(trimmedLine: String): HotspotState? {
        val upper = trimmedLine.uppercase(Locale.ROOT)
        return when {
            "WIFI_AP_STATE_ENABLED" in upper -> HotspotState.ENABLED
            "WIFI_AP_STATE_ENABLING" in upper -> HotspotState.ENABLING
            "WIFI_AP_STATE_DISABLING" in upper -> HotspotState.DISABLING
            "WIFI_AP_STATE_DISABLED" in upper -> HotspotState.DISABLED
            else -> {
                val match = WIFI_AP_NUMERIC_REGEX.find(trimmedLine) ?: return null
                when (match.groupValues[1].toIntOrNull()) {
                    WIFI_AP_STATE_DISABLING -> HotspotState.DISABLING
                    WIFI_AP_STATE_DISABLED -> HotspotState.DISABLED
                    WIFI_AP_STATE_ENABLING -> HotspotState.ENABLING
                    WIFI_AP_STATE_ENABLED -> HotspotState.ENABLED
                    else -> null
                }
            }
        }
    }

    private val WIFI_AP_NUMERIC_REGEX = Regex("""(?:mWifiApState|WifiApState)\s*[:=]\s*(\d+)""")
    private const val WIFI_AP_STATE_DISABLING = 10
    private const val WIFI_AP_STATE_DISABLED = 11
    private const val WIFI_AP_STATE_ENABLING = 12
    private const val WIFI_AP_STATE_ENABLED = 13
}

/**
 * Pure guard ensuring boot-time hotspot disable runs at most once per cold boot, even when
 * [AutoApplyJobService] is later re-triggered by an idle accessibility event or another setting.
 */
object HotspotBootGuard {
    fun shouldRun(
        currentBootCount: Int,
        lastHandledBootCount: Int,
        handledInProcess: Boolean
    ): Boolean = if (currentBootCount > 0) {
        currentBootCount != lastHandledBootCount
    } else {
        !handledInProcess
    }
}

/**
 * Disables the Wi-Fi hotspot (SoftAP) after cold boot when CarPlay is not active.
 * Shares [DeviceOperationLock] with Codec Fix, AOT, and BT fallback, uses finite timeouts,
 * follows `ADB transport -> su root sh -c -> command`, and never touches `/vendor`.
 */
class HotspotRepository(
    private val adb: AdbCommandExecutor
) {
    suspend fun disableIfNeeded(): HotspotDisableResult = withContext(Dispatchers.IO) {
        DeviceOperationLock.mutex.withLock {
            val before = queryStatusLocked()
            if (!before.commandSuccess) {
                return@withLock HotspotDisableResult(
                    outcome = HotspotDisableOutcome.FAILED,
                    beforeStatus = before,
                    output = before.output,
                    retryable = true
                )
            }
            if (before.isCarplayActive) {
                return@withLock HotspotDisableResult(
                    outcome = HotspotDisableOutcome.SKIPPED_CARPLAY_ACTIVE,
                    beforeStatus = before,
                    output = before.output
                )
            }
            if (before.hotspotState == HotspotState.DISABLED) {
                return@withLock HotspotDisableResult(
                    outcome = HotspotDisableOutcome.ALREADY_DISABLED,
                    beforeStatus = before,
                    output = before.output
                )
            }

            val stopResult = executeCatching(buildDisableCommand(), DISABLE_TIMEOUT_MS)
            if (!stopResult.succeeded) {
                return@withLock HotspotDisableResult(
                    outcome = HotspotDisableOutcome.FAILED,
                    beforeStatus = before,
                    output = stopResult.displayOutput,
                    retryable = stopResult.failure != null
                )
            }

            val after = queryStatusLocked()
            val combinedOutput = listOf(stopResult.displayOutput, after.output)
                .filter(String::isNotBlank)
                .joinToString("\n")
            if (!after.commandSuccess) {
                return@withLock HotspotDisableResult(
                    outcome = HotspotDisableOutcome.FAILED,
                    beforeStatus = before,
                    afterStatus = after,
                    output = combinedOutput,
                    retryable = true
                )
            }

            val stillActive = after.hotspotState == HotspotState.ENABLED ||
                after.hotspotState == HotspotState.ENABLING
            HotspotDisableResult(
                outcome = if (stillActive) HotspotDisableOutcome.FAILED else HotspotDisableOutcome.DISABLED,
                beforeStatus = before,
                afterStatus = after,
                output = combinedOutput,
                retryable = stillActive
            )
        }
    }

    private suspend fun queryStatusLocked(): HotspotStatus {
        val result = executeCatching(buildStatusCommand(), STATUS_TIMEOUT_MS)
        if (!result.succeeded) {
            return HotspotStatus(
                hotspotState = HotspotState.UNKNOWN,
                carplayStatusProp = null,
                output = result.displayOutput,
                commandSuccess = false
            )
        }
        return HotspotStatusParser.parse(result.stdout, commandExitSucceeded = true)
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
        private const val TAG = "AtlasToolsHotspot"
        internal const val STATUS_TIMEOUT_MS = 15_000L
        internal const val DISABLE_TIMEOUT_MS = 20_000L
        internal const val PROP_CARPLAY_STATUS = "sys.autolink.carplay.status"

        internal fun buildStatusCommand(): String = listOf(
            "echo ${HotspotStatusParser.CARPLAY_STATUS_START}",
            "getprop $PROP_CARPLAY_STATUS 2>&1",
            "echo ${HotspotStatusParser.WIFI_DUMPSYS_START}",
            "(dumpsys wifi 2>&1 | grep -E '(SoftApManager:|curState=|mWifiApState|WifiApState|WIFI_AP_STATE_)' | head -n 120 || true)",
            "echo ${HotspotStatusParser.END_MARKER}"
        ).joinToString("; ")

        internal fun buildDisableCommand(): String {
            val script = listOf(
                "STOP_OUT=\$(cmd wifi stop-softap 2>&1)",
                "STOP_RC=\$?",
                "printf '%s\\n' \"\$STOP_OUT\"",
                "if [ \"\$STOP_RC\" -ne 0 ]; then exit \"\$STOP_RC\"; fi",
                "case \"\$STOP_OUT\" in *Error:*|*Exception:*|*'Unknown command'*) exit 1 ;; esac",
                "sleep 1"
            ).joinToString("\n")
            return buildRootShellCommand(script)
        }

        internal fun buildRootShellCommand(script: String): String {
            return "ROOT_PREFIX='su root'; " +
                "if [ \"\$(id -u 2>/dev/null)\" = '0' ]; then ROOT_PREFIX=''; fi; " +
                "\$ROOT_PREFIX sh -c ${script.shellQuote()}"
        }

        private fun String.shellQuote(): String = "'" + replace("'", "'\"'\"'") + "'"
    }
}
