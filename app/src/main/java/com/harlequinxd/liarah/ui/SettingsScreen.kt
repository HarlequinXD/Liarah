package com.harlequinxd.liarah.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harlequinxd.liarah.EngineState
import com.harlequinxd.liarah.UiState

@Composable
fun SettingsScreen(
    state: UiState,
    onDownload: (String) -> Unit,
    onImport: () -> Unit,
    onUseInstalled: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onTemperature: (Float) -> Unit,
    onMaxTokens: (Int) -> Unit,
    onPerformance: (threads: Int, ctx: Int) -> Unit,
    onLlmNotes: (Boolean) -> Unit,
    onRomance: (Boolean) -> Unit,
    onConfirmAdult: () -> Unit,
    onExtraPersona: (String) -> Unit,
    onUserName: (String) -> Unit,
    onReset: () -> Unit,
    onLifeMessages: (Boolean) -> Unit,
    onLifeLlm: (Boolean) -> Unit,
    onRoleplay: (Boolean) -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }
    var askAdult by remember { mutableStateOf(false) }
    val sliderColors = SliderDefaults.colors(thumbColor = Lia.Rose, activeTrackColor = Lia.Pink, inactiveTrackColor = Lia.PinkTrack)
    val switchColors = SwitchDefaults.colors(checkedTrackColor = Lia.Pink, checkedThumbColor = Color.White)

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = androidx.compose.material3.MaterialTheme.typography.displaySmall)

        if (state.engine == EngineState.READY) {
            SoftCard {
                Text("Her mind is awake", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
                Text(state.modelName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (state.engineMessage.isNotBlank()) Text(state.engineMessage, fontSize = 12.sp, color = Lia.PlumSoft)
            }
        }
        ModelPicker(state, onDownload, onImport, onUseInstalled, onDeleteModel)
        if (state.engine == EngineState.DOWNLOADING) OutlineButton("Cancel download", Modifier.fillMaxWidth(), onClick = onCancelDownload)

        SoftCard {
            Text("How she talks", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
            var temp by remember(state.temperature) { mutableFloatStateOf(state.temperature) }
            LabeledValue("Creativity", when { temp < 0.6f -> "calm"; temp < 0.95f -> "balanced"; else -> "playful" })
            Slider(temp, { temp = it }, valueRange = 0.4f..1.2f, onValueChangeFinished = { onTemperature(temp) }, colors = sliderColors)

            var len by remember(state.maxTokens) { mutableFloatStateOf(state.maxTokens.toFloat()) }
            LabeledValue("Reply length", when { len < 200 -> "short"; len < 400 -> "medium"; else -> "long" })
            Slider(len, { len = it }, valueRange = 120f..600f, onValueChangeFinished = { onMaxTokens(len.toInt()) }, colors = sliderColors)

            var name by remember(state.userName) { mutableStateOf(state.userName) }
            OutlinedTextField(
                name, { name = it.take(30) }, label = { Text("Your name") }, singleLine = true,
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
            )
            var extra by remember(state.extraPersona) { mutableStateOf(state.extraPersona) }
            OutlinedTextField(
                extra, { extra = it.take(300) }, label = { Text("Add to her personality") },
                placeholder = { Text("e.g. She loves astronomy puns") },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(), maxLines = 4,
            )
            if (name != state.userName || extra != state.extraPersona) {
                OutlineButton("Save", Modifier.fillMaxWidth()) {
                    if (name != state.userName) onUserName(name)
                    if (extra != state.extraPersona) onExtraPersona(extra)
                }
            }
        }

        SoftCard {
            ToggleRow("Smart note-taking", "She re-reads your chats in the background to remember important things.", state.llmNotes, onLlmNotes, switchColors)
            ToggleRow(
                "Allow romance (18+)",
                if (state.isAdult) "Lets your friendship slowly grow into a love story." else "Only available for adults.",
                state.romanceEnabled,
                { v -> if (v && !state.isAdult) askAdult = true else onRomance(v) },
                switchColors,
            )
        }

        SoftCard {
            Text("Her life", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
            ToggleRow("Let her message me", "When she's bored, lonely or excited she may text you (and notify you when the app is closed).", state.lifeMessages, onLifeMessages, switchColors)
            ToggleRow("Roleplay mode", "Off: you're texting her and she replies when she's free. On: she's right there with you, with *actions* and scenes.", state.roleplay, onRoleplay, switchColors)
            ToggleRow("Her mind makes her choices", "While the app is open, her language model decides what she does next. Off = her instincts decide (saves battery).", state.lifeLlm, onLifeLlm, switchColors)
        }

        SoftCard {
            Text("Performance", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
            var threads by remember(state.threads) { mutableFloatStateOf(state.threads.toFloat()) }
            LabeledValue("CPU threads", threads.toInt().toString())
            Slider(threads, { threads = it }, valueRange = 2f..8f, steps = 5, colors = sliderColors,
                onValueChangeFinished = { onPerformance(threads.toInt(), state.contextSize) })
            var ctx by remember(state.contextSize) { mutableFloatStateOf(state.contextSize.toFloat()) }
            LabeledValue("Memory window", "${ctx.toInt()} tokens")
            Slider(ctx, { ctx = (Math.round(it / 1024f) * 1024).toFloat() }, valueRange = 2048f..8192f, steps = 5, colors = sliderColors,
                onValueChangeFinished = { onPerformance(state.threads, ctx.toInt()) })
            Text("4 threads and 4096 tokens is the sweet spot for most phones. Bigger windows remember more but use more memory.", fontSize = 12.sp, color = Lia.PlumSoft)
        }

        OutlineButton("Start over with Liarah", Modifier.fillMaxWidth(), color = Lia.RoseDeep) { confirmReset = true }
        Text("Liarah runs entirely on your phone. Your chats never leave this device.", fontSize = 12.sp, color = Lia.PlumSoft, modifier = Modifier.padding(bottom = 16.dp))
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        containerColor = Color.White,
        title = { Text("Start over?", fontWeight = FontWeight.Bold) },
        text = { Text("This erases your chats, her notes about you, and your bond. It can't be undone.") },
        confirmButton = { TextButton(onClick = { onReset(); confirmReset = false }) { Text("Erase everything", color = Lia.RoseDeep, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Keep our story", color = Lia.Rose) } },
    )
    if (askAdult) AlertDialog(
        onDismissRequest = { askAdult = false },
        containerColor = Color.White,
        title = { Text("Are you 18 or older?", fontWeight = FontWeight.Bold) },
        text = { Text("Romance with Liarah is only available to adults.") },
        confirmButton = { TextButton(onClick = { onConfirmAdult(); askAdult = false }) { Text("Yes, I'm 18+", color = Lia.Rose, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { askAdult = false }) { Text("No", color = Lia.PlumSoft) } },
    )
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = Lia.PlumSoft)
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit, colors: androidx.compose.material3.SwitchColors) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(sub, fontSize = 12.sp, lineHeight = 17.sp, color = Lia.PlumSoft)
        }
        Switch(checked, onChange, colors = colors)
    }
}
