package com.harlequinxd.liarah.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harlequinxd.liarah.EngineState
import com.harlequinxd.liarah.UiState
import com.harlequinxd.liarah.brain.Mood
import com.harlequinxd.liarah.engine.ModelCatalog
import java.io.File

@Composable
fun OnboardingScreen(
    state: UiState,
    onDownload: (String) -> Unit,
    onImport: () -> Unit,
    onUseInstalled: (String) -> Unit,
    onDone: (name: String, adult: Boolean) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(state.userName) }
    var adult by rememberSaveable { mutableStateOf(state.isAdult) }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LiarahAvatar(Mood.BUBBLY, 120.dp, ring = true)
        Text("Liarah", style = androidx.compose.material3.MaterialTheme.typography.displaySmall.copy(fontSize = 52.sp))
        Text(
            "A soft, kind companion who lives on your phone. She remembers you, has her own likes and dislikes, " +
                "and grows closer the more you talk. Everything stays private, on this device.",
            textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp, color = Lia.PlumSoft,
        )

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("What should she call you?", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Lia.PlumSoft)
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(30) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Your name") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Lia.Pink, unfocusedBorderColor = Lia.PinkLine,
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                ),
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.7f))
                .clickable(role = Role.Checkbox) { adult = !adult }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(adult, { adult = it }, colors = CheckboxDefaults.colors(checkedColor = Lia.Rose))
            Text(
                "I'm 18 or older. Romance can only blossom for adults; otherwise Liarah stays your dear friend.",
                fontSize = 13.sp, lineHeight = 19.sp, color = Lia.Plum,
            )
        }

        ModelPicker(state, onDownload, onImport, onUseInstalled)

        val ready = state.engine == EngineState.READY || state.engine == EngineState.LOADING ||
            state.engine == EngineState.DOWNLOADING || state.engine == EngineState.IMPORTING
        PrettyButton(
            text = if (ready) "Meet Liarah" else "Choose her mind first",
            modifier = Modifier.fillMaxWidth(),
            enabled = ready && name.isNotBlank(),
        ) { onDone(name, adult) }
        Spacer(Modifier.height(8.dp))
    }
}

/** Model chooser shared by onboarding and settings. */
@Composable
fun ModelPicker(
    state: UiState,
    onDownload: (String) -> Unit,
    onImport: () -> Unit,
    onUseInstalled: (String) -> Unit,
    onDeleteInstalled: ((String) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    SoftCard {
        Text("Choose her mind · runs fully offline", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
        val installedNames = state.installed.map { it.name }.toSet()
        ModelCatalog.options.forEach { opt ->
            val isInstalled = opt.fileName in installedNames
            val isCurrent = state.modelPath.endsWith("/" + opt.fileName)
            val isDownloading = state.engine == EngineState.DOWNLOADING && state.downloadingModelId == opt.id
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent || isDownloading) Lia.PinkSoft else Color(0xFFF9F4FC))
                    .border(if (isCurrent) 1.5.dp else 0.dp, if (isCurrent) Lia.Pink else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, enabled = state.engine != EngineState.DOWNLOADING) {
                        if (isInstalled) onUseInstalled(File(ModelCatalog.modelsDir(ctx), opt.fileName).absolutePath)
                        else onDownload(opt.id)
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(opt.name + if (opt.recommended) " · recommended" else "", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(
                        when {
                            isCurrent -> "in use"
                            isInstalled -> "installed"
                            else -> "${opt.approxGb} GB"
                        },
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Lia.PlumSoft,
                    )
                }
                Text(opt.blurb, fontSize = 12.sp, lineHeight = 17.sp, color = Lia.PlumSoft)
                if (isDownloading) {
                    val d = state.download
                    ProgressBar(d?.fraction ?: 0f)
                    Text(
                        if (d != null && d.total > 0) "%.2f of %.2f GB".format(d.bytes / 1e9, d.total / 1e9) else "Starting download…",
                        fontSize = 12.sp, color = Lia.PlumSoft,
                    )
                }
            }
        }
        // models imported by hand
        state.installed.filter { f -> ModelCatalog.options.none { it.fileName == f.name } }.forEach { f ->
            val isCurrent = state.modelPath == f.absolutePath
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent) Lia.PinkSoft else Color(0xFFF9F4FC))
                    .clickable { onUseInstalled(f.absolutePath) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(f.name.removeSuffix(".gguf"), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(if (isCurrent) "in use" else "%.1f GB".format(f.length() / 1e9), fontSize = 12.sp, color = Lia.PlumSoft)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton("Import .gguf file", Modifier.weight(1f), onClick = onImport)
            if (onDeleteInstalled != null && state.modelPath.isNotBlank()) {
                OutlineButton("Delete current", Modifier.weight(1f), color = Lia.RoseDeep) { onDeleteInstalled(state.modelPath) }
            }
        }
        if (state.engine == EngineState.ERROR) {
            Text(state.engineMessage, fontSize = 12.sp, color = Lia.RoseDeep)
        }
        if (state.engine == EngineState.IMPORTING) {
            ProgressBar(state.importProgress)
        }
    }
}
