package com.example.ridertracking.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ridertracking.R
import com.example.ridertracking.model.RiderLocation
import com.example.ridertracking.model.RiderState
import com.example.ridertracking.model.RiderStatus
import com.example.ridertracking.model.TripStatus
import java.text.DateFormat
import java.util.Date

@Composable
fun RiderTheme(content: @Composable () -> Unit) {
    val primary = colorResource(R.color.seed)
    val onPrimary = colorResource(R.color.on_seed)
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = primary, onPrimary = onPrimary)
    } else {
        lightColorScheme(primary = primary, onPrimary = onPrimary)
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun RiderScreen(viewModel: RiderViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RiderContent(
        state = state,
        onOnline = viewModel::goOnline,
        onOffline = viewModel::goOffline,
        onStart = viewModel::startTrip,
        onComplete = viewModel::completeTrip,
        onRetry = viewModel::retryPendingEvents,
        modifier = modifier,
    )
}

@Composable
private fun RiderContent(
    state: RiderState,
    onOnline: () -> Unit,
    onOffline: () -> Unit,
    onStart: () -> Unit,
    onComplete: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val online = state.riderStatus == RiderStatus.ONLINE
    val tripLabel = when (state.tripStatus) {
        TripStatus.NOT_STARTED -> R.string.trip_not_started
        TripStatus.ACTIVE -> R.string.trip_active
        TripStatus.COMPLETED -> R.string.trip_completed
    }

    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.screen_title), style = MaterialTheme.typography.headlineMedium)
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.rider_status, state.riderStatus.name))
                    Text(stringResource(R.string.trip_status, stringResource(tripLabel)))
                    Text(stringResource(R.string.location_label), style = MaterialTheme.typography.labelLarge)
                    val location = state.location
                    if (location == null) {
                        Text(stringResource(R.string.location_placeholder))
                    } else {
                        Text(stringResource(R.string.coordinates, location.latitude, location.longitude))
                        val time = DateFormat.getDateTimeInstance().format(Date(location.capturedAt))
                        Text(stringResource(R.string.captured_at, time))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onOnline, Modifier.weight(1f), enabled = !online) {
                    Text(stringResource(R.string.go_online))
                }
                OutlinedButton(onOffline, Modifier.weight(1f), enabled = online) {
                    Text(stringResource(R.string.go_offline))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onStart, Modifier.weight(1f), enabled = state.tripStatus != TripStatus.ACTIVE) {
                    Text(stringResource(R.string.start_trip))
                }
                OutlinedButton(onComplete, Modifier.weight(1f), enabled = state.tripStatus == TripStatus.ACTIVE) {
                    Text(stringResource(R.string.complete_trip))
                }
            }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.pending_events, state.pendingCount))
                    Text(stringResource(R.string.error_label), style = MaterialTheme.typography.labelLarge)
                    Text(state.syncError ?: stringResource(R.string.error_placeholder))
                    OutlinedButton(onRetry, Modifier.fillMaxWidth(), enabled = online && state.pendingCount > 0) {
                        Text(stringResource(R.string.retry_pending))
                    }
                }
            }
        }
    }
}

@Preview(name = "Active trip", showBackground = true)
@Composable
private fun RiderScreenPreview() {
    RiderTheme {
        RiderContent(
            state = RiderState(
                riderStatus = RiderStatus.ONLINE,
                tripStatus = TripStatus.ACTIVE,
                location = RiderLocation(12.9716, 77.5946, 1_760_000_000_000L),
                pendingCount = 1,
            ),
            onOnline = {},
            onOffline = {},
            onStart = {},
            onComplete = {},
            onRetry = {},
        )
    }
}
