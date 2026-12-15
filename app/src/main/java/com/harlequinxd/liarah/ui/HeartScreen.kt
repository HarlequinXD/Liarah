package com.harlequinxd.liarah.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harlequinxd.liarah.UiState
import com.harlequinxd.liarah.brain.Persona
import com.harlequinxd.liarah.brain.Stage
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeartScreen(state: UiState) {
    val next = Stage.entries.getOrNull(state.stage.ordinal + 1)?.takeIf { !it.romance || state.romanceEnabled }
    val fill = (state.affection / 1000f).coerceIn(0f, 1f)
    val anim by animateFloatAsState(fill, tween(1200), label = "heart")

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Liarah's Heart", style = androidx.compose.material3.MaterialTheme.typography.displaySmall)

        SoftCard(padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Canvas(Modifier.size(96.dp, 88.dp).semantics { contentDescription = "Heart meter ${(fill * 100).toInt()} percent full" }) {
                    val p = heartPath(size)
                    drawPath(p, Color(0xFFFBE3EE))
                    clipRect(top = size.height * (1f - anim)) { drawPath(p, Lia.Pink) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${state.stage.emoji} ${state.stage.title}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Affection ${state.affection}" + (next?.let { " · ${it.title} at ${it.threshold}" } ?: ""),
                        fontSize = 13.sp, color = Lia.PlumSoft,
                    )
                    Text("Mood: ${state.mood.label.lowercase()} ${state.mood.emoji}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Lia.RoseDeep)
                }
            }
            Text(stageBlurb(state), fontSize = 13.sp, lineHeight = 19.sp, color = Lia.PlumSoft)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bond stages", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Lia.PlumSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Stage.entries.forEach { s ->
                    val reached = state.affection >= s.threshold && s.ordinal <= state.stage.ordinal
                    val locked = s.romance && !state.romanceEnabled
                    Box(
                        Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(
                            when {
                                reached -> Lia.Pink
                                locked -> Color(0xFFE9E3EE)
                                s.romance -> Color(0xFFEADFFF)
                                else -> Lia.PinkTrack
                            }
                        )
                    )
                }
            }
            Text(
                Stage.entries.joinToString(" · ") { if (it.romance && !state.romanceEnabled) "${it.title} (locked)" else it.title },
                fontSize = 12.sp, lineHeight = 18.sp, color = Lia.PlumSoft,
            )
        }

        TasteSection("Things she loves", Persona.likes.map { it.id to it.label }, state.foundLikes, Lia.PinkSoft)
        TasteSection("Things she dislikes", Persona.dislikes.map { it.id to it.label }, state.foundDislikes, Lia.LavenderChip)
        Text(
            "Talk about anything you like and you'll discover what makes her light up (or pout).",
            fontSize = 12.sp, color = Lia.PlumSoft,
        )

        SoftCard {
            Text("Our moments", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Lia.PlumSoft)
            if (state.moments.isEmpty()) Text("Your story together is just beginning…", fontSize = 13.sp, color = Lia.PlumSoft)
            val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM)
            state.moments.take(20).forEach { m ->
                Column {
                    Text(m.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("${m.detail} · ${fmt.format(Date(m.ts))}", fontSize = 12.sp, color = Lia.PlumSoft)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TasteSection(title: String, all: List<Pair<String, String>>, found: Set<String>, bg: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$title (found ${found.size} of ${all.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Lia.PlumSoft)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEach { (id, label) ->
                if (id in found) Chip(label, bg = bg)
                else Chip("? ? ?", bg = Color(0xFFF1EAF7), fg = Lia.PlumSoft)
            }
        }
    }
}

private fun stageBlurb(state: UiState): String = when (state.stage) {
    Stage.STRANGER -> "She's a little shy with you still. Be kind, ask about her, and come back to chat."
    Stage.ACQUAINTANCE -> "She's starting to look forward to your messages."
    Stage.FRIEND -> "She thinks of you as a friend and loves hearing about your day."
    Stage.CLOSE_FRIEND -> "She trusts you and shares the little things she doesn't tell anyone else."
    Stage.BEST_FRIEND -> if (state.romanceEnabled) "You mean the world to her… and lately her heart flutters a bit when you talk." else "You're her best friend in the whole world."
    Stage.CRUSH -> "She has a crush on you but she's far too shy to say it first. Maybe you should?"
    Stage.SWEETHEART -> "You're sweethearts. She adores you."
}
