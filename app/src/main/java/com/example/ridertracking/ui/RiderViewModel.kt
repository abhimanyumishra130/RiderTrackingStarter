package com.example.ridertracking.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ridertracking.data.RiderRepository
import com.example.ridertracking.model.RiderState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class RiderViewModel @Inject constructor(
    private val repository: RiderRepository,
) : ViewModel() {
    val state: StateFlow<RiderState> = repository.observeRiderState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RiderState())

    fun goOnline() {
        viewModelScope.launch { repository.goOnline() }
    }

    fun goOffline() {
        viewModelScope.launch { repository.goOffline() }
    }

    fun startTrip() {
        viewModelScope.launch { repository.startTrip() }
    }

    fun completeTrip() {
        viewModelScope.launch { repository.completeTrip() }
    }

    fun retryPendingEvents() = repository.retryPendingEvents()
}
