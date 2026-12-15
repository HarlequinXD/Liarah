package com.harlequinxd.liarah.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harlequinxd.liarah.ChatItem
import com.harlequinxd.liarah.EngineState
import com.harlequinxd.liarah.Phase
import com.harlequinxd.liarah.UiState
import com.harlequinxd.liarah.brain.Persona
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

/** Renders *actions* in soft italic plum, everything else as speech. */
fun styledMessage(text: String): AnnotatedString = buildAnnotatedString {
    val parts = text.split("*")
    parts.forEachIndexed { i, part ->
        if (i % 2 == 1 && i < parts.size - 1) {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Lia.Action)) { append(part) }
        } else {
            append(if (i % 2 == 1) "*$part" else part)
        }
    }
}

@Composable
fun ChatScreen(
    state: UiState,
    pops: SharedFlow<Int>,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onRegenerate: () -> Unit,
    onDelete: (Long) -> Unit,
    onScene: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var showScenes by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val busy = state.phase != Phase.IDLE
    val itemCount = state.messages.size + (if (busy) 1 else 0)

    LaunchedEffect(itemCount, state.streaming?.length) {
        if (itemCount > 0) listState.scrollToItem(itemCount - 1, Int.MAX_VALUE / 2)
    }

    Column(Modifier.fillMaxSize()) {
        ChatHeader(state, busy) { showScenes = true }

        if (state.engine != EngineState.READY) EngineBanner(state, onOpenSettings)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val lastUserId = state.messages.lastOrNull { it.role == "user" }?.id
                items(state.messages, key = { "${it.id}-${it.role}-${it.text.hashCode()}" }) { m ->
                    val isLastLiarah = m.role == "liarah" && m == state.messages.lastOrNull()
                    MessageRow(m, canRegenerate = isLastLiarah && !busy, onRegenerate, onDelete, state.roleplay)
                    if (!state.roleplay && m.role == "user" && m.id == lastUserId) {
                        Box(Modifier.fillMaxWidth().padding(top = 2.dp, end = 4.dp), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                if (m.read) "Read" else if (state.free) "Delivered" else "Delivered · ${state.status.lowercase()}",
                                fontSize = 11.sp, color = Lia.PlumSoft,
                            )
                        }
                    }
                }
                if (busy) {
                    item(key = "streaming") {
                        val s = state.streaming
                        if (s.isNullOrBlank()) TypingHearts(reading = state.phase == Phase.READING && state.roleplay)
                        else LiarahBubbles(s, state.roleplay)
                    }
                }
            }
            AffectionPops(pops, Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 12.dp))
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Say something sweet…", color = Lia.PlumSoft) },
                shape = RoundedCornerShape(26.dp),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Lia.Pink, unfocusedBorderColor = Lia.PinkLine,
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    cursorColor = Lia.Rose,
                ),
            )
            val canSend = input.isNotBlank()
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (busy || canSend) Lia.button else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Lia.PinkTrack, Lia.PinkTrack)))
                    .clickable(role = Role.Button) {
                        if (canSend) { onSend(input); input = "" } else if (busy) onStop()
                    }
                    .semantics { contentDescription = if (!canSend && busy) "Stop" else "Send" },
                contentAlignment = Alignment.Center,
            ) {
                if (!canSend && busy) Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(Color.White))
                else HeartIcon(Color.White, size = 24.dp)
            }
        }
    }

    if (showScenes) SceneDialog(state.scene, onDismiss = { showScenes = false }) { onScene(it); showScenes = false }
}

@Composable
private fun ChatHeader(state: UiState, talking: Boolean, onScene: () -> Unit) {
    val next = com.harlequinxd.liarah.brain.Stage.entries.getOrNull(state.stage.ordinal + 1)
    val progress = if (next == null) 1f
    else (state.affection - state.stage.threshold).toFloat() / (next.threshold - state.stage.threshold).coerceAtLeast(1)
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "meter")

    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.85f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LiarahAvatar(state.mood, 54.dp, talking = talking)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Liarah", fontFamily = Lia.Script, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Lia.Rose, lineHeight = 28.sp)
            if (state.roleplay) {
                Text(
                    "${state.stage.title} · feeling ${state.mood.label.lowercase()}",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Lia.PlumSoft,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (state.free) Color(0xFF6CC18A) else Color(0xFFB9A3C9)))
                    Text(
                        " ${if (talking) "typing…" else state.status}${if (state.statusDetail.isNotBlank()) " · ${state.statusDetail}" else ""}",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Lia.PlumSoft, maxLines = 1,
                    )
                }
            }
            ProgressBar(anim, Modifier.width(130.dp), height = 6.dp)
        }
        if (state.roleplay) Text(
            if (state.scene.isBlank()) "Scene" else "Scene ✓",
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Lia.PinkLine, RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = onScene)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = Lia.Rose, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun EngineBanner(state: UiState, onOpenSettings: () -> Unit) {
    val text = when (state.engine) {
        EngineState.LOADING -> "Liarah is waking up… (loading her mind)"
        EngineState.DOWNLOADING -> "Downloading Liarah's mind… ${((state.download?.fraction ?: 0f) * 100).toInt()}%"
        EngineState.IMPORTING -> "Importing model… ${(state.importProgress * 100).toInt()}%"
        EngineState.ERROR -> state.engineMessage.ifBlank { "Something went wrong loading her mind." }
        EngineState.NO_MODEL -> "Liarah needs a model to think with. Tap to choose one."
        EngineState.READY -> ""
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Lia.PinkSoft)
            .clickable(onClick = onOpenSettings)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Lia.RoseDeep)
        if (state.engine == EngineState.DOWNLOADING) ProgressBar(state.download?.fraction ?: 0f)
        if (state.engine == EngineState.IMPORTING) ProgressBar(state.importProgress)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(m: ChatItem, canRegenerate: Boolean, onRegenerate: () -> Unit, onDelete: (Long) -> Unit, roleplay: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    when (m.role) {
        "event" -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                m.text,
                Modifier.clip(RoundedCornerShape(14.dp)).background(Lia.PinkSoft).padding(horizontal = 14.dp, vertical = 6.dp),
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Lia.RoseDeep,
            )
        }
        else -> Box(Modifier.fillMaxWidth(), contentAlignment = if (m.role == "user") Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.combinedClickable(onClick = {}, onLongClick = { menu = true })) {
                if (m.role == "user") UserBubble(m.text) else LiarahBubbles(m.text, roleplay)
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Copy") }, onClick = { clipboard.setText(AnnotatedString(m.text)); menu = false })
                    if (canRegenerate) DropdownMenuItem(text = { Text("Ask her to say it differently") }, onClick = { onRegenerate(); menu = false })
                    if (m.id > 0) DropdownMenuItem(text = { Text("Delete") }, onClick = { onDelete(m.id); menu = false })
                }
            }
        }
    }
}

/** Texting: each line she writes is its own little bubble, like separate texts. */
@Composable
fun LiarahBubbles(text: String, roleplay: Boolean) {
    if (roleplay) { LiarahBubble(text); return }
    val parts = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.ifEmpty { listOf(text) }.forEach { LiarahBubble(it) }
    }
}

@Composable
fun LiarahBubble(text: String) {
    Text(
        styledMessage(text),
        Modifier
            .widthIn(max = 300.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp))
            .background(Color.White)
            .border(1.dp, Lia.PinkLine, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        fontSize = 15.sp, lineHeight = 22.sp, color = Lia.Plum,
    )
}

@Composable
private fun UserBubble(text: String) {
    Text(
        text,
        Modifier
            .widthIn(max = 290.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp))
            .background(Lia.userBubble)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        fontSize = 15.sp, lineHeight = 22.sp, color = Color.White,
    )
}

@Composable
private fun TypingHearts(reading: Boolean) {
    val t = rememberInfiniteTransition(label = "typing")
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Lia.PinkLine, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { contentDescription = if (reading) "Liarah is reading" else "Liarah is typing" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(Lia.Pink, Color(0xFFE9A8D9), Color(0xFFC9A8F0)).forEachIndexed { i, c ->
            val dy by t.animateFloat(
                0f, -6f,
                infiniteRepeatable(tween(420, delayMillis = i * 140), RepeatMode.Reverse),
                label = "h$i",
            )
            HeartIcon(c, Modifier.offset(y = dy.dp), size = 14.dp)
        }
        if (reading) Text("  thinking…", fontSize = 12.sp, color = Lia.PlumSoft)
    }
}

/** "+3" hearts that float up when her affection changes. */
@Composable
private fun AffectionPops(pops: SharedFlow<Int>, modifier: Modifier) {
    val active = remember { mutableStateListOf<Pair<Long, Int>>() }
    LaunchedEffect(pops) {
        pops.collect { d -> active.add(System.nanoTime() to d) }
    }
    Box(modifier) {
        active.toList().forEach { (key, delta) ->
            androidx.compose.runtime.key(key) {
                val y = remember { Animatable(0f) }
                val a = remember { Animatable(1f) }
                val scope = rememberCoroutineScope()
                LaunchedEffect(Unit) {
                    scope.launch { y.animateTo(-90f, tween(1400)) }
                    a.animateTo(0f, tween(1400, delayMillis = 300))
                    active.removeAll { it.first == key }
                }
                Row(Modifier.offset(y = y.value.dp).alpha(a.value), verticalAlignment = Alignment.CenterVertically) {
                    HeartIcon(if (delta > 0) Lia.Pink else Lia.PlumSoft, size = 16.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(if (delta > 0) "+$delta" else "$delta", color = if (delta > 0) Lia.Rose else Lia.PlumSoft, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun SceneDialog(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var custom by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Choose a scene", fontFamily = Lia.Script, fontSize = 30.sp, color = Lia.Rose) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Persona.scenes.forEach { (name, desc) ->
                    val selected = current == desc
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Lia.PinkSoft else Color(0xFFF9F4FC))
                            .clickable { onPick(desc) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.Plum)
                    }
                }
                OutlinedTextField(
                    custom, { custom = it },
                    placeholder = { Text("Or describe your own scene…") },
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { if (custom.isNotBlank()) onPick(custom.trim()) else onDismiss() }) {
                Text(if (custom.isNotBlank()) "Start scene" else "Close", color = Lia.Rose, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (current.isNotBlank()) TextButton(onClick = { onPick("") }) { Text("End scene", color = Lia.PlumSoft) }
        },
    )
}
