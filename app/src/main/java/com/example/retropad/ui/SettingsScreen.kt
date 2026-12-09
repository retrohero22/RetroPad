package com.example.retropad.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retropad.GamepadBridge
import com.example.retropad.R
import com.example.retropad.ScreenDim
import com.example.retropad.StickProcessor
import com.example.retropad.ui.theme.RetroPadTheme
import com.example.retropad.ui.theme.Sage
import kotlin.math.roundToInt

private const val MAX_DEADZONE = 0.4f

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenMapping: () -> Unit) {
    AppScaffold(
        title = stringResource(R.string.settings),
        showBack = true,
        onBack = onBack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .screenBottomInset(),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            GlassTile(
                onClick = onOpenMapping,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.button_mapping),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.button_mapping_summary),
                            color = Sage,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(text = "›", color = Sage, fontSize = 22.sp)
                }
            }
            ScreenDimControl()
            DeadzoneControl()
            InvertControl()
            CenterSticksControl()
        }
    }
}

@Composable
private fun ScreenDimControl() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(ScreenDim.enabled) }
    var seconds by remember { mutableFloatStateOf(ScreenDim.seconds.toFloat()) }
    GlassTile(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.screen_dim),
                modifier = Modifier.weight(1f),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
            Switch(
                checked = enabled,
                onCheckedChange = { value ->
                    enabled = value
                    ScreenDim.enabled = value
                    ScreenDim.save(context)
                },
                colors = glassSwitchColors(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.screen_dim_summary),
            color = Sage,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.screen_dim_after),
                modifier = Modifier.weight(1f),
                color = Sage,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.screen_dim_seconds, seconds.roundToInt()),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Slider(
            value = seconds,
            onValueChange = { value ->
                val next = ScreenDim.clampSeconds(value.roundToInt())
                seconds = next.toFloat()
                ScreenDim.seconds = next
                ScreenDim.save(context)
            },
            valueRange = ScreenDim.MIN_SECONDS.toFloat()..ScreenDim.MAX_SECONDS.toFloat(),
            steps = ScreenDim.MAX_SECONDS - ScreenDim.MIN_SECONDS - 1,
            colors = glassSliderColors(),
        )
    }
}

@Composable
private fun DeadzoneControl() {
    val context = LocalContext.current
    var deadzone by remember {
        mutableFloatStateOf(StickProcessor.deadzone.coerceIn(0f, MAX_DEADZONE))
    }
    GlassTile(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.section_sticks),
            color = Sage,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.deadzone),
                modifier = Modifier.weight(1f),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.deadzone_value, (deadzone * 100).roundToInt()),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        Slider(
            value = deadzone,
            onValueChange = { value ->
                deadzone = value
                StickProcessor.deadzone = value
                StickProcessor.save(context)
            },
            valueRange = 0f..MAX_DEADZONE,
            colors = glassSliderColors(),
        )
    }
}

@Composable
private fun InvertControl() {
    GlassTile(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.section_invert),
            color = Sage,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(4.dp))
        StickSwitch(stringResource(R.string.invert_left_y), StickProcessor.invertLY) {
            StickProcessor.invertLY = it
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        StickSwitch(stringResource(R.string.invert_left_x), StickProcessor.invertLX) {
            StickProcessor.invertLX = it
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        StickSwitch(stringResource(R.string.invert_right_y), StickProcessor.invertRY) {
            StickProcessor.invertRY = it
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        StickSwitch(stringResource(R.string.invert_right_x), StickProcessor.invertRX) {
            StickProcessor.invertRX = it
        }
    }
}

@Composable
private fun StickSwitch(
    title: String,
    initial: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(initial) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(
            checked = checked,
            onCheckedChange = { value ->
                checked = value
                onChecked(value)
                StickProcessor.save(context)
            },
            colors = glassSwitchColors(),
        )
    }
}

@Composable
private fun CenterSticksControl() {
    val context = LocalContext.current
    var status by remember {
        mutableStateOf(
            context.getString(
                R.string.center_offsets,
                StickProcessor.centerLX,
                StickProcessor.centerLY,
                StickProcessor.centerRX,
                StickProcessor.centerRY,
            )
        )
    }
    GlassTile(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.center_sticks),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.center_sticks_hint),
            color = Sage,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(14.dp))
        GlassButton(
            text = stringResource(R.string.center_sticks),
            onClick = {
                if (StickProcessor.centerFromLatest()) {
                    StickProcessor.save(context)
                    GamepadBridge.flush()
                    status = context.getString(
                        R.string.center_offsets,
                        StickProcessor.centerLX,
                        StickProcessor.centerLY,
                        StickProcessor.centerRX,
                        StickProcessor.centerRY,
                    )
                } else {
                    status = context.getString(R.string.center_sticks_need_sample)
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = status,
            color = Sage,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    RetroPadTheme {
        SettingsScreen(onBack = {}, onOpenMapping = {})
    }
}
