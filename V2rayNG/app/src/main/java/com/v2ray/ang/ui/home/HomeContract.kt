package com.v2ray.ang.ui.home

import com.v2ray.ang.handler.SpeedtestManager
import com.v2ray.ang.ui.main.MainServiceEvent
import kotlinx.coroutines.flow.Flow
import java.io.Closeable

/**
 * Home UI state
 */
data class HomeUiState(
    val isRunning: Boolean = false,
    val isConnecting: Boolean = false,
    val selectedGuid: String? = null,
    val serverLabel: String? = null,
    val exitInfo: SpeedtestManager.RemoteEndpointInfo? = null
)

/**
 * All possible user interaction intents
 */
sealed interface HomeAction {
    data object ToggleConnection : HomeAction
    data object Refresh : HomeAction
}

/**
 * Narrow service-facing surface the home screen needs; implemented by [com.v2ray.ang.ui.main.MainRepository].
 */
interface HomeDataSource : Closeable {
    val mainServiceEvent: Flow<MainServiceEvent>
    fun getSelectedSubscriptionId(): String
    fun getSelectServer(): String?
    fun setSelectServer(guid: String)
    fun getServerGuidList(groupId: String): List<String>
    fun decodeServerConfig(guid: String): com.v2ray.ang.dto.entities.ProfileItem?
    suspend fun fetchExitEndpoint(): SpeedtestManager.RemoteEndpointInfo?
}

internal fun reduceHomeEvent(state: HomeUiState, event: MainServiceEvent): HomeUiState =
    when (event) {
        MainServiceEvent.StateRunning -> state.copy(isRunning = true, isConnecting = false)
        MainServiceEvent.StateStartSuccess ->
            state.copy(isRunning = true, isConnecting = false, exitInfo = null)

        MainServiceEvent.StateNotRunning,
        MainServiceEvent.StateStopSuccess,
        is MainServiceEvent.StateStartFailure ->
            state.copy(isRunning = false, isConnecting = false, exitInfo = null)

        else -> state
    }

internal fun countryFlagEmoji(countryCode: String?): String {
    val code = countryCode?.trim()?.uppercase() ?: return ""
    if (code.length != 2) return ""
    code.forEach { c -> if (c !in 'A'..'Z') return "" }
    return buildString {
        code.forEach { c ->
            append(Character.toChars(0x1F1E6 + (c - 'A')))
        }
    }
}

/**
 * Falls back to the first server of the selected group, then the first server overall, when no
 * server is selected.
 */
internal fun resolveAutoSelectedServer(
    current: String?,
    groupServerGuids: List<String>,
    allServerGuids: List<String>
): String? = when {
    current != null -> current
    groupServerGuids.isNotEmpty() -> groupServerGuids.first()
    allServerGuids.isNotEmpty() -> allServerGuids.first()
    else -> null
}
