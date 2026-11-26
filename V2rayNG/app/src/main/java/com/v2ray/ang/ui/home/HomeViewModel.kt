package com.v2ray.ang.ui.home

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.ui.base.BaseViewModel
import com.v2ray.ang.ui.main.MainServiceEvent
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(
    application: Application,
    private val dataSource: HomeDataSource
) : BaseViewModel(application) {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var exitInfoJob: Job? = null

    init {
        refreshSelectedServer()
        viewModelScope.launch {
            dataSource.mainServiceEvent.collect { event ->
                handleServiceEvent(event)
            }
        }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Refresh -> refreshSelectedServer()
            // ToggleConnection is handled by the Activity via its permission-aware start flow.
            HomeAction.ToggleConnection -> {}
        }
    }

    private fun handleServiceEvent(event: MainServiceEvent) {
        val previous = _uiState.value
        when (event) {
            MainServiceEvent.StateStartSuccess -> toastSuccess(R.string.toast_services_success)
            is MainServiceEvent.StateStartFailure -> {
                if (event.message.isNullOrBlank()) {
                    toastError(R.string.toast_services_failure)
                } else {
                    toastError(event.message)
                }
            }

            else -> {}
        }
        val next = reduceHomeEvent(previous, event)
        _uiState.value = next
        when {
            !next.isRunning -> cancelExitInfo()
            next.isRunning && (!previous.isRunning || event is MainServiceEvent.StateStartSuccess) ->
                fetchExitInfo()

            else -> {}
        }
    }

    private fun refreshSelectedServer() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                var guid = dataSource.getSelectServer()
                if (guid == null) {
                    guid = resolveAutoSelectedServer(
                        current = null,
                        groupServerGuids = dataSource.getServerGuidList(dataSource.getSelectedSubscriptionId()),
                        allServerGuids = dataSource.getServerGuidList("")
                    )
                    if (guid != null) {
                        dataSource.setSelectServer(guid)
                    }
                }
                val label = guid?.let { resolveServerLabel(it) }
                _uiState.update {
                    it.copy(selectedGuid = guid, serverLabel = label)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Home: failed to resolve selected server", error)
            }
        }
    }

    /** Marks a pending start so the UI can show the connecting animation until the service replies. */
    fun onConnectingStarted() {
        if (!_uiState.value.isRunning) {
            _uiState.update { it.copy(isConnecting = true) }
        }
    }

    private suspend fun resolveServerLabel(guid: String): String? =
        withContext(Dispatchers.Default) {
            val profile = dataSource.decodeServerConfig(guid) ?: return@withContext null
            profile.remarks.takeIf { it.isNotBlank() }
                ?: profile.server.takeIf { !it.isNullOrBlank() }
        }

    private fun fetchExitInfo() {
        exitInfoJob?.cancel()
        exitInfoJob = viewModelScope.launch {
            repeat(EXIT_INFO_MAX_ATTEMPTS) { attempt ->
                if (attempt > 0) delay(EXIT_INFO_RETRY_DELAY_MS)
                val info = try {
                    dataSource.fetchExitEndpoint()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    LogUtil.e(AppConfig.TAG, "Home: exit endpoint lookup failed", error)
                    null
                }
                if (!_uiState.value.isRunning) return@launch
                if (info != null) {
                    _uiState.update { it.copy(exitInfo = info) }
                    return@launch
                }
            }
        }
    }

    private fun cancelExitInfo() {
        exitInfoJob?.cancel()
        exitInfoJob = null
    }

    override fun onCleared() {
        cancelExitInfo()
        dataSource.close()
        super.onCleared()
    }

    class Factory(
        private val application: Application,
        private val dataSource: HomeDataSource
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                return HomeViewModel(application, dataSource) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private companion object {
        const val EXIT_INFO_MAX_ATTEMPTS = 3
        const val EXIT_INFO_RETRY_DELAY_MS = 2000L
    }
}
