package com.v2ray.ang.ui.home

import com.v2ray.ang.handler.SpeedtestManager
import com.v2ray.ang.ui.main.MainServiceEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HomeStateTest {

    private val exitInfo = SpeedtestManager.RemoteEndpointInfo(country = "DE", ipAddress = "1.2.3.4")

    @Test
    fun stateRunningMarksRunningAndKeepsExitInfo() {
        val state = HomeUiState(isRunning = false, exitInfo = exitInfo)
        val next = reduceHomeEvent(state, MainServiceEvent.StateRunning)
        assertTrue(next.isRunning)
        assertEquals(exitInfo, next.exitInfo)
    }

    @Test
    fun startSuccessMarksRunningAndClearsExitInfo() {
        val state = HomeUiState(isRunning = false, exitInfo = exitInfo)
        val next = reduceHomeEvent(state, MainServiceEvent.StateStartSuccess)
        assertTrue(next.isRunning)
        assertNull(next.exitInfo)
    }

    @Test
    fun notRunningClearsState() {
        listOf(
            MainServiceEvent.StateNotRunning,
            MainServiceEvent.StateStopSuccess,
            MainServiceEvent.StateStartFailure()
        ).forEach { event ->
            val next = reduceHomeEvent(
                HomeUiState(isRunning = true, isConnecting = true, exitInfo = exitInfo),
                event
            )
            assertFalse(next.isRunning)
            assertFalse(next.isConnecting)
            assertNull(next.exitInfo)
        }
    }

    @Test
    fun serviceStateEventsClearConnecting() {
        listOf(
            MainServiceEvent.StateRunning,
            MainServiceEvent.StateStartSuccess,
            MainServiceEvent.StateNotRunning,
            MainServiceEvent.StateStopSuccess
        ).forEach { event ->
            val next = reduceHomeEvent(HomeUiState(isConnecting = true), event)
            assertFalse(next.isConnecting)
        }
    }

    @Test
    fun startFailureCarriesMessageWithoutStateChange() {
        val next = reduceHomeEvent(
            HomeUiState(isRunning = false),
            MainServiceEvent.StateStartFailure("boom")
        )
        assertFalse(next.isRunning)
        assertFalse(next.isConnecting)
        assertNull(next.exitInfo)
    }

    @Test
    fun unrelatedEventsLeaveStateUnchanged() {
        val state = HomeUiState(
            isRunning = true,
            isConnecting = true,
            selectedGuid = "guid",
            exitInfo = exitInfo
        )
        listOf(
            MainServiceEvent.MeasureConfigNotify("3/10", "req"),
            MainServiceEvent.MeasureConfigFinish("req"),
            MainServiceEvent.MeasureDelayCancelled("req")
        ).forEach { event ->
            assertEquals(state, reduceHomeEvent(state, event))
        }
    }

    @Test
    fun autoSelectKeepsCurrentServer() {
        assertEquals("current", resolveAutoSelectedServer("current", listOf("a"), listOf("b")))
    }

    @Test
    fun autoSelectFallsBackToFirstGroupServer() {
        assertEquals("a", resolveAutoSelectedServer(null, listOf("a", "b"), listOf("c")))
    }

    @Test
    fun autoSelectFallsBackToFirstServerOverall() {
        assertEquals("c", resolveAutoSelectedServer(null, emptyList(), listOf("c", "d")))
    }

    @Test
    fun autoSelectReturnsNullWithoutServers() {
        assertNull(resolveAutoSelectedServer(null, emptyList(), emptyList()))
    }

    @Test
    fun flagEmojiBuildsFromTwoLetterCode() {
        assertEquals("\uD83C\uDDE9\uD83C\uDDEA", countryFlagEmoji("de"))
        assertEquals("\uD83C\uDDFA\uD83C\uDDF8", countryFlagEmoji("US"))
    }

    @Test
    fun flagEmojiRejectsInvalidCodes() {
        listOf(null, "", "d", "deu", "d1", "d e", "deutschland").forEach { code ->
            assertEquals("", countryFlagEmoji(code))
        }
    }
}
