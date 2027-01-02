package com.lu4p.fokuslauncher.ui.navigation

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class LauncherHomeCoordinatorViewModel @Inject constructor() : ViewModel() {

    private val _goHomeRequests =
            MutableSharedFlow<Unit>(
                    extraBufferCapacity = 1,
                    onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )

    /** Broadcast when the system home affordance asks the launcher to return to the home surface. */
    val goHomeRequests: SharedFlow<Unit> = _goHomeRequests.asSharedFlow()

    private val _pendingOpenGlobalSearch = MutableStateFlow(false)

    /** Holds a one-shot request to open Global Search (safe across cold-start composition timing). */
    val pendingOpenGlobalSearch: StateFlow<Boolean> = _pendingOpenGlobalSearch.asStateFlow()

    fun requestGoHome() {
        _goHomeRequests.tryEmit(Unit)
    }

    fun requestOpenGlobalSearch() {
        _pendingOpenGlobalSearch.value = true
    }

    fun consumeOpenGlobalSearch() {
        _pendingOpenGlobalSearch.value = false
    }
}
