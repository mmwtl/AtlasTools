package com.mmwtl.atlascodecfix

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class HotspotRepositoryTest {
    @Test
    fun parserReadsSoftApManagerStateAndIgnoresOtherStateMachines() {
        val output = framedStatus(
            carplayStatus = "0",
            dumpsys = """
                ClientModeImpl:
                 curState=ConnectedState
                SoftApManager:
                 curState=StartedState
                WifiController:
                 curState=StaEnabledState
            """.trimIndent()
        )

        val parsed = HotspotStatusParser.parse(output, commandExitSucceeded = true)
        assertTrue(parsed.commandSuccess)
        assertFalse(parsed.isCarplayActive)
        assertEquals(HotspotState.ENABLED, parsed.hotspotState)
    }

    @Test
    fun parserReadsIdleStateAndNumericWifiApStateFallback() {
        val idle = HotspotStatusParser.parse(
            framedStatus(
                carplayStatus = "",
                dumpsys = "SoftApManager:\n curState=IdleState"
            ),
            commandExitSucceeded = true
        )
        assertEquals(HotspotState.DISABLED, idle.hotspotState)

        val numericEnabled = HotspotStatusParser.parse(
            framedStatus(
                carplayStatus = "1",
                dumpsys = "mWifiApState=13"
            ),
            commandExitSucceeded = true
        )
        assertTrue(numericEnabled.isCarplayActive)
        assertEquals(HotspotState.ENABLED, numericEnabled.hotspotState)

        val symbolicDisabled = HotspotStatusParser.parse(
            framedStatus(
                carplayStatus = "0",
                dumpsys = "WifiApState: WIFI_AP_STATE_DISABLED"
            ),
            commandExitSucceeded = true
        )
        assertEquals(HotspotState.DISABLED, symbolicDisabled.hotspotState)
    }

    @Test
    fun parserMarksIncompleteOrFailedOutputAsCommandFailure() {
        val truncated = HotspotStatusParser.parse(
            "${HotspotStatusParser.CARPLAY_STATUS_START}\n0\n",
            commandExitSucceeded = true
        )
        assertFalse(truncated.commandSuccess)
        assertEquals(HotspotState.UNKNOWN, truncated.hotspotState)

        val failedExit = HotspotStatusParser.parse(
            framedStatus(carplayStatus = "0", dumpsys = "mWifiApState=11"),
            commandExitSucceeded = false
        )
        assertFalse(failedExit.commandSuccess)
    }

    @Test
    fun bootGuardAllowsOncePerBootAndFallsBackWhenBootCountUnavailable() {
        assertTrue(HotspotBootGuard.shouldRun(currentBootCount = 5, lastHandledBootCount = -1, handledInProcess = false))
        assertFalse(HotspotBootGuard.shouldRun(currentBootCount = 5, lastHandledBootCount = 5, handledInProcess = false))
        assertTrue(HotspotBootGuard.shouldRun(currentBootCount = 6, lastHandledBootCount = 5, handledInProcess = true))

        assertTrue(HotspotBootGuard.shouldRun(currentBootCount = -1, lastHandledBootCount = 5, handledInProcess = false))
        assertFalse(HotspotBootGuard.shouldRun(currentBootCount = -1, lastHandledBootCount = -1, handledInProcess = true))
    }

    @Test
    fun disableIfNeededStopsActiveHotspotAndVerifiesDisabledState() = runBlocking {
        val device = FakeHotspotDevice(initialDumpsys = "SoftApManager:\n curState=StartedState")
        val repository = HotspotRepository(device)

        val result = repository.disableIfNeeded()

        assertEquals(HotspotDisableOutcome.DISABLED, result.outcome)
        assertTrue(result.succeeded)
        assertFalse(result.retryable)
        assertEquals(HotspotState.ENABLED, result.beforeStatus?.hotspotState)
        assertEquals(HotspotState.DISABLED, result.afterStatus?.hotspotState)
        assertEquals(3, device.commands.size)

        val disableCmd = device.commands[1]
        assertTrue(disableCmd.contains("ROOT_PREFIX='su root'"))
        assertTrue(disableCmd.contains("cmd wifi stop-softap"))
        assertFalse(disableCmd.contains("/vendor"))
    }

    @Test
    fun disableIfNeededSkipsWhenCarPlayActiveOrAlreadyDisabled() = runBlocking {
        val carplayDevice = FakeHotspotDevice(
            carplayStatus = "1",
            initialDumpsys = "SoftApManager:\n curState=StartedState"
        )
        val carplayResult = HotspotRepository(carplayDevice).disableIfNeeded()
        assertEquals(HotspotDisableOutcome.SKIPPED_CARPLAY_ACTIVE, carplayResult.outcome)
        assertTrue(carplayResult.succeeded)
        assertFalse(carplayResult.retryable)
        assertEquals(1, carplayDevice.commands.size)

        val disabledDevice = FakeHotspotDevice(
            carplayStatus = "0",
            initialDumpsys = "SoftApManager:\n curState=IdleState"
        )
        val disabledResult = HotspotRepository(disabledDevice).disableIfNeeded()
        assertEquals(HotspotDisableOutcome.ALREADY_DISABLED, disabledResult.outcome)
        assertTrue(disabledResult.succeeded)
        assertFalse(disabledResult.retryable)
        assertEquals(1, disabledDevice.commands.size)
    }

    @Test
    fun disableIfNeededStillStopsWhenStateUnknownAndSucceeds() = runBlocking {
        val unknownDevice = FakeHotspotDevice(
            carplayStatus = "0",
            initialDumpsys = "",
            afterDisableDumpsys = ""
        )
        val result = HotspotRepository(unknownDevice).disableIfNeeded()
        assertEquals(HotspotDisableOutcome.DISABLED, result.outcome)
        assertTrue(result.succeeded)
        assertEquals(3, unknownDevice.commands.size)
    }

    @Test
    fun disableIfNeededReportsRetryableAndNonRetryableFailures() = runBlocking {
        val statusTimeout = object : AdbCommandExecutor {
            override suspend fun execute(command: String, timeoutMs: Long): AdbCommandResult =
                AdbCommandResult.failure(AdbCommandFailureKind.TIMEOUT, "Timed out")
        }
        val r1 = HotspotRepository(statusTimeout).disableIfNeeded()
        assertEquals(HotspotDisableOutcome.FAILED, r1.outcome)
        assertTrue(r1.retryable)

        val unsupportedCmd = FakeHotspotDevice(
            initialDumpsys = "mWifiApState=13",
            disableExitCode = 1,
            disableStdout = "Unknown command"
        )
        val r2 = HotspotRepository(unsupportedCmd).disableIfNeeded()
        assertEquals(HotspotDisableOutcome.FAILED, r2.outcome)
        assertFalse(r2.retryable)

        val stuckActive = FakeHotspotDevice(
            initialDumpsys = "SoftApManager:\n curState=StartedState",
            afterDisableDumpsys = "SoftApManager:\n curState=StartedState"
        )
        val r3 = HotspotRepository(stuckActive).disableIfNeeded()
        assertEquals(HotspotDisableOutcome.FAILED, r3.outcome)
        assertTrue(r3.retryable)
    }

    @Test
    fun disableIfNeededSerializesThroughDeviceOperationLock() = runBlocking {
        val activeCalls = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        val executor = object : AdbCommandExecutor {
            override suspend fun execute(command: String, timeoutMs: Long): AdbCommandResult {
                val now = activeCalls.incrementAndGet()
                maxConcurrent.accumulateAndGet(now, ::maxOf)
                try {
                    delay(20)
                    return AdbCommandResult(
                        stdout = framedStatus(carplayStatus = "0", dumpsys = "mWifiApState=11"),
                        exitCode = 0
                    )
                } finally {
                    activeCalls.decrementAndGet()
                }
            }
        }
        val repo = HotspotRepository(executor)
        val results = listOf(
            async { repo.disableIfNeeded() },
            async { repo.disableIfNeeded() }
        ).awaitAll()

        assertTrue(results.all { it.outcome == HotspotDisableOutcome.ALREADY_DISABLED })
        assertEquals(1, maxConcurrent.get())
    }

    private class FakeHotspotDevice(
        private val carplayStatus: String = "0",
        initialDumpsys: String,
        private val afterDisableDumpsys: String = "SoftApManager:\n curState=IdleState",
        private val disableExitCode: Int = 0,
        private val disableStdout: String = ""
    ) : AdbCommandExecutor {
        val commands: MutableList<String> = Collections.synchronizedList(mutableListOf())
        private var currentDumpsys: String = initialDumpsys

        override suspend fun execute(command: String, timeoutMs: Long): AdbCommandResult {
            commands += command
            return when {
                command.contains(HotspotStatusParser.CARPLAY_STATUS_START) -> AdbCommandResult(
                    stdout = framedStatus(carplayStatus, currentDumpsys),
                    exitCode = 0
                )
                command.contains("cmd wifi stop-softap") -> {
                    if (disableExitCode == 0) {
                        currentDumpsys = afterDisableDumpsys
                    }
                    AdbCommandResult(stdout = disableStdout, exitCode = disableExitCode)
                }
                else -> error("Unexpected command: $command")
            }
        }
    }

    private companion object {
        fun framedStatus(carplayStatus: String, dumpsys: String): String = listOf(
            HotspotStatusParser.CARPLAY_STATUS_START,
            carplayStatus,
            HotspotStatusParser.WIFI_DUMPSYS_START,
            dumpsys,
            HotspotStatusParser.END_MARKER
        ).joinToString("\n")
    }
}
