package com.example.retropad.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.retropad.ButtonMap
import com.example.retropad.GamepadBridge
import com.example.retropad.R
import com.example.retropad.ui.theme.Coral
import com.example.retropad.ui.theme.Ink
import com.example.retropad.ui.theme.RetroPadTheme
import com.example.retropad.ui.theme.Sage
import com.example.retropad.ui.theme.TileSolid
import androidx.compose.foundation.shape.RoundedCornerShape

private val buttonLabels = intArrayOf(
    R.string.pad_a,
    R.string.pad_b,
    R.string.pad_x,
    R.string.pad_y,
    R.string.pad_l1,
    R.string.pad_r1,
    R.string.pad_l2,
    R.string.pad_r2,
    R.string.pad_select,
    R.string.pad_start,
    R.string.pad_l3,
    R.string.pad_r3,
    R.string.pad_up,
    R.string.pad_down,
    R.string.pad_left,
    R.string.pad_right,
)

private sealed interface Picker {
    data class Button(val index: Int) : Picker
    data class Trigger(val isLeft: Boolean) : Picker
}

@Composable
fun MappingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    var picker by remember { mutableStateOf<Picker?>(null) }
    val destinations = remember(revision) { ButtonMap.buttons.copyOf() }
    val leftMode = remember(revision) { ButtonMap.leftTrigger }
    val rightMode = remember(revision) { ButtonMap.rightTrigger }

    fun publish() {
        ButtonMap.save(context)
        GamepadBridge.flush()
        revision++
    }

    AppScaffold(
        title = stringResource(R.string.button_mapping),
        showBack = true,
        onBack = onBack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .screenBottomInset(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.mapping_live),
                color = Sage,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.section_buttons),
                color = Sage,
                style = MaterialTheme.typography.labelLarge,
            )
            buttonLabels.toList().chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEachIndexed { offset, label ->
                        val index = buttonLabels.indexOf(label)
                        val target = destinations.getOrElse(index) { ButtonMap.UNMAPPED }
                        GlassTile(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 88.dp),
                            onClick = { picker = Picker.Button(index) },
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(label),
                                color = Sage,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = hidLabel(target),
                                color = Ink,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (offset == row.lastIndex && row.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.section_triggers),
                color = Sage,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.trigger_hint),
                color = Sage,
                style = MaterialTheme.typography.bodyMedium,
            )
            TriggerTile(stringResource(R.string.trigger_left), leftMode) {
                picker = Picker.Trigger(isLeft = true)
            }
            TriggerTile(stringResource(R.string.trigger_right), rightMode) {
                picker = Picker.Trigger(isLeft = false)
            }
            GlassTile(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.reset_mapping_hint),
                    color = Sage,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    text = stringResource(R.string.reset_mapping),
                    onClick = {
                        ButtonMap.resetToDefault()
                        publish()
                    },
                )
            }
        }
    }

    when (val current = picker) {
        is Picker.Button -> {
            val selected = destinations.getOrElse(current.index) { ButtonMap.UNMAPPED }
            OptionDialog(
                title = stringResource(R.string.mapping_sends, stringResource(buttonLabels[current.index])),
                options = buttonChoices(),
                selected = selected,
                onSelect = { dest ->
                    ButtonMap.setButton(current.index, dest)
                    publish()
                    picker = null
                },
                onDismiss = { picker = null },
            )
        }
        is Picker.Trigger -> {
            val selected = if (current.isLeft) leftMode else rightMode
            OptionDialog(
                title = stringResource(if (current.isLeft) R.string.trigger_left else R.string.trigger_right),
                options = triggerChoices(),
                selected = selected,
                onSelect = { mode ->
                    if (current.isLeft) ButtonMap.leftTrigger = mode else ButtonMap.rightTrigger = mode
                    publish()
                    picker = null
                },
                onDismiss = { picker = null },
            )
        }
        null -> Unit
    }
}

@Composable
private fun TriggerTile(title: String, mode: ButtonMap.TriggerMode, onClick: () -> Unit) {
    GlassTile(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Text(
            text = title,
            color = Sage,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(triggerModeLabel(mode)),
            color = Ink,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun hidLabel(index: Int): String {
    if (index !in buttonLabels.indices) return stringResource(R.string.mapping_none)
    return stringResource(buttonLabels[index])
}

@Composable
private fun buttonChoices(): List<Pair<Int, String>> {
    val choices = buttonLabels.mapIndexed { index, label -> index to stringResource(label) }
    return choices + (ButtonMap.UNMAPPED to stringResource(R.string.mapping_none))
}

@Composable
private fun triggerChoices(): List<Pair<ButtonMap.TriggerMode, String>> {
    return ButtonMap.TriggerMode.entries.map { mode -> mode to stringResource(triggerModeLabel(mode)) }
}

private fun triggerModeLabel(mode: ButtonMap.TriggerMode): Int = when (mode) {
    ButtonMap.TriggerMode.ANALOG_LEFT_AND_L2 -> R.string.trigger_analog_left_and_l2
    ButtonMap.TriggerMode.ANALOG_RIGHT_AND_R2 -> R.string.trigger_analog_right_and_r2
    ButtonMap.TriggerMode.ANALOG_LEFT -> R.string.trigger_analog_left
    ButtonMap.TriggerMode.ANALOG_RIGHT -> R.string.trigger_analog_right
    ButtonMap.TriggerMode.DIGITAL_L2 -> R.string.trigger_digital_l2
    ButtonMap.TriggerMode.DIGITAL_R2 -> R.string.trigger_digital_r2
    ButtonMap.TriggerMode.OFF -> R.string.trigger_off
}

@Composable
private fun <T> OptionDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = TileSolid,
        titleContentColor = Ink,
        textContentColor = Ink,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = { onSelect(value) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = Coral,
                                unselectedColor = Sage,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(label, color = Ink)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.mapping_done), color = Coral)
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun MappingScreenPreview() {
    RetroPadTheme {
        MappingScreen(onBack = {})
    }
}
