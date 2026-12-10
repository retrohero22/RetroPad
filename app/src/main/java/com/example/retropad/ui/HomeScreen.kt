package com.example.retropad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.retropad.ConnectionSnapshot
import com.example.retropad.LinkState
import com.example.retropad.R
import com.example.retropad.UnavailableReason
import com.example.retropad.ui.theme.ButtonLabel
import com.example.retropad.ui.theme.Connected
import com.example.retropad.ui.theme.Coral
import com.example.retropad.ui.theme.CoralDeep
import com.example.retropad.ui.theme.Ink
import com.example.retropad.ui.theme.RetroPadTheme
import com.example.retropad.ui.theme.Sage

@Composable
fun HomeScreen(
    status: ConnectionSnapshot,
    onPair: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AppScaffold(
        title = stringResource(R.string.app_name),
        onOpenSettings = onOpenSettings,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .screenBottomInset(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ConnectionCard(status)
            Button(
                onClick = onPair,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralDeep,
                    contentColor = ButtonLabel,
                ),
            ) {
                Text(
                    text = stringResource(R.string.pair_device),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (status.link == LinkState.Connected || status.link == LinkState.Connecting) {
                GlassButton(
                    text = stringResource(R.string.disconnect_device),
                    onClick = onDisconnect,
                )
            }
            Text(
                text = stringResource(R.string.keep_open),
                style = MaterialTheme.typography.bodyMedium,
                color = Sage,
            )
        }
    }
}

@Composable
private fun ConnectionCard(status: ConnectionSnapshot) {
    GlassTile(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(statusColor(status.link)),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    text = stringResource(R.string.connection_heading),
                    style = MaterialTheme.typography.labelLarge,
                    color = Sage,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = connectionTitle(status),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                )
                Spacer(Modifier.height(6.dp))
                DeviceLines(status)
            }
        }
    }
}

@Composable
private fun DeviceLines(status: ConnectionSnapshot) {
    if (status.link == LinkState.Connected && status.devices.size > 1) {
        status.devices.forEach { name ->
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = Sage,
            )
        }
    } else {
        Text(
            text = connectionDetail(status),
            style = MaterialTheme.typography.bodyLarge,
            color = Sage,
        )
    }
}

@Composable
private fun connectionTitle(status: ConnectionSnapshot): String {
    return when (status.link) {
        LinkState.Starting -> stringResource(R.string.status_starting)
        LinkState.Ready -> stringResource(R.string.status_not_connected)
        LinkState.Connecting -> stringResource(R.string.status_connecting)
        LinkState.Connected -> stringResource(R.string.status_connected)
        LinkState.Disconnecting -> stringResource(R.string.status_disconnecting)
        LinkState.Unavailable -> stringResource(R.string.status_not_working)
    }
}

@Composable
private fun connectionDetail(status: ConnectionSnapshot): String {
    return when (status.link) {
        LinkState.Starting -> stringResource(R.string.status_starting_detail)
        LinkState.Ready -> stringResource(R.string.status_no_device)
        LinkState.Connecting, LinkState.Disconnecting ->
            status.devices.singleOrNull() ?: stringResource(R.string.status_unknown_device)
        LinkState.Connected ->
            status.devices.singleOrNull() ?: stringResource(R.string.status_unnamed_device)
        LinkState.Unavailable -> when (status.unavailableReason) {
            UnavailableReason.Permission -> stringResource(R.string.status_permission)
            UnavailableReason.BluetoothOff -> stringResource(R.string.status_bluetooth_off)
            UnavailableReason.NotRegistered, UnavailableReason.None ->
                stringResource(R.string.status_not_registered)
        }
    }
}

@Composable
private fun statusColor(link: LinkState): Color {
    return when (link) {
        LinkState.Connected -> Connected
        LinkState.Connecting, LinkState.Disconnecting -> Color(0xFFE6A100)
        LinkState.Starting, LinkState.Ready -> Sage
        LinkState.Unavailable -> MaterialTheme.colorScheme.error
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeConnectedPreview() {
    RetroPadTheme {
        HomeScreen(
            status = ConnectionSnapshot(
                link = LinkState.Connected,
                devices = listOf("MacBook Pro"),
            ),
            onPair = {},
            onDisconnect = {},
            onOpenSettings = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeWaitingPreview() {
    RetroPadTheme {
        HomeScreen(
            status = ConnectionSnapshot(link = LinkState.Ready),
            onPair = {},
            onDisconnect = {},
            onOpenSettings = {},
        )
    }
}
