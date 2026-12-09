package com.example.retropad

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LinkState {
    Starting,
    Ready,
    Connecting,
    Connected,
    Disconnecting,
    Unavailable,
}

enum class UnavailableReason {
    None,
    Permission,
    BluetoothOff,
    NotRegistered,
}

data class ConnectionSnapshot(
    val link: LinkState = LinkState.Starting,
    val devices: List<String> = emptyList(),
    val unavailableReason: UnavailableReason = UnavailableReason.None,
)

object ConnectionStatus {
    private val snapshotFlow = MutableStateFlow(ConnectionSnapshot())
    val snapshot: StateFlow<ConnectionSnapshot> = snapshotFlow.asStateFlow()

    fun update(
        link: LinkState,
        devices: List<String> = emptyList(),
        unavailableReason: UnavailableReason = UnavailableReason.None,
    ) {
        snapshotFlow.value = ConnectionSnapshot(link, devices, unavailableReason)
    }
}
