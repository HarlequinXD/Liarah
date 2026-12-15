package com.harlequinxd.liarah.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harlequinxd.liarah.LifeUi
import com.harlequinxd.liarah.UiState
import com.harlequinxd.liarah.world.Lore
import java.text.DateFormat
import java.util.Date

private val lifeTabs = listOf("Today", "World", "Creatures", "Reading", "Her things")

/** Liarah's simulated life: what she's doing now, her needs, money, diary and discoveries. */
@Composable
fun LifeScreen(state: UiState) {
    val life = state.life
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("Her Life", style = androidx.compose.material3.MaterialTheme.typography.displaySmall) }
        item { NowCard(state, life) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lifeTabs.size) { i ->
                    val sel = i == tab
                    Text(
                        lifeTabs[i],
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (sel) Lia.Pink else Color.White)
                            .clickable(role = Role.Tab) { tab = i }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        color = if (sel) Color.White else Lia.PlumSoft, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    )
                }
            }
        }
        when (tab) {
            0 -> {
                item { NeedsCard(life) }
                item { SectionTitle("Today's diary") }
                if (life.today.isEmpty()) item { Muted("Her day is just beginning…") }
                items(life.today, key = { "${it.ts}-${it.text.hashCode()}" }) { e ->
                    val fmt = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (e.big) Lia.PinkSoft else Color.White.copy(alpha = 0.8f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(e.icon, fontSize = 16.sp)
                        Column(Modifier.weight(1f)) {
                            Text(e.text, fontSize = 14.sp, lineHeight = 19.sp, fontStyle = if (e.icon == "💭") FontStyle.Italic else FontStyle.Normal)
                            Text(fmt.format(Date(e.ts)), fontSize = 11.sp, color = Lia.PlumSoft)
                        }
                    }
                }
            }
            1 -> {
                item {
                    SoftCard {
                        Text("${Lore.CITY}, ${Lore.NATION}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("She has discovered ${life.visited} of ${life.totalPlaces} places.", fontSize = 13.sp, color = Lia.PlumSoft)
                        ProgressBar(life.visited.toFloat() / life.totalPlaces.coerceAtLeast(1))
                    }
                }
                items(life.districts) { (name, seen, total) ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.85f)).padding(12.dp)) {
                        Row {
                            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text("$seen / $total", fontSize = 12.sp, color = Lia.PlumSoft)
                        }
                        Text(Lore.districts.first { it.name == name }.vibe.replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = Lia.PlumSoft)
                        ProgressBar(seen.toFloat() / total.coerceAtLeast(1), Modifier.padding(top = 6.dp), height = 6.dp)
                    }
                }
                item { SectionTitle("Places she's been lately") }
                items(life.recentPlaces) { Muted("• $it") }
                item { SectionTitle("A little history of ${Lore.WORLD}") }
                items(Lore.history.sortedBy { it.year }) { h ->
                    Column(Modifier.padding(vertical = 2.dp)) {
                        Text("Year ${h.year} · ${h.title}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(h.text, fontSize = 12.sp, lineHeight = 17.sp, color = Lia.PlumSoft)
                    }
                }
            }
            2 -> {
                item {
                    Muted("She has met ${life.creatures.size} of ${Lore.creatures.size} creatures. Visit-the-zoo days and walks in the park help her find more.")
                }
                items(life.creatures) { c -> CreatureCard(c) }
                val unseen = Lore.creatures.size - life.creatures.size
                if (unseen > 0) item { Muted("$unseen creatures still waiting to be discovered… ✨") }
            }
            3 -> {
                item { SectionTitle("Things she's learned") }
                if (life.facts.isEmpty()) item { Muted("Nothing yet — she'll learn as she reads and explores.") }
                items(life.facts) { Muted("• $it") }
                item { SectionTitle("Read on ${Lore.NETWORK}") }
                items(life.reading) { Muted("📰 $it") }
                item { SectionTitle("Watched") }
                items(life.watched) { Muted("📺 $it") }
            }
            else -> {
                item {
                    SoftCard {
                        Text("Favourite things (learned from experience)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
                        if (life.favourites.isEmpty()) Muted("She's still figuring out what she loves most.")
                        else FlowChips(life.favourites)
                    }
                }
                item {
                    SoftCard {
                        Text("Kitchen", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft)
                        Text(life.pantry, fontSize = 13.sp)
                    }
                }
                item { SectionTitle("Things she's bought") }
                if (life.possessions.isEmpty()) item { Muted("Nothing yet — pay day is ${life.payday}.") }
                items(life.possessions) { Muted("🛍️ $it") }
            }
        }
        item { Box(Modifier.height(12.dp)) }
    }
}

@Composable
private fun NowCard(state: UiState, life: LifeUi) {
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LiarahAvatar(state.mood, 58.dp, talking = false)
            Column(Modifier.weight(1f)) {
                Text("${life.clock} · ${life.weather}", fontSize = 12.sp, color = Lia.PlumSoft, fontWeight = FontWeight.SemiBold)
                Text(life.doing, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        ProgressBar(life.progress, height = 6.dp)
        if (life.thought.isNotBlank()) {
            Text("💭 “${life.thought}”", fontSize = 13.sp, fontStyle = FontStyle.Italic, color = Lia.Action)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("${life.money} ${Lore.CURRENCY}")
            Chip("Pay day: ${life.payday}", bg = Lia.LavenderChip)
            Chip("Joy today ${life.todayJoy}", bg = Color(0xFFFFF0D9))
        }
    }
}

@Composable
private fun NeedsCard(life: LifeUi) {
    SoftCard {
        Row {
            Text("How she feels", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft, modifier = Modifier.weight(1f))
            Text(life.feelings, fontSize = 12.sp, color = Lia.RoseDeep)
        }
        life.needs.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { (label, v) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Lia.PinkTrack)) {
                            Box(
                                Modifier.fillMaxWidth(v.coerceIn(0f, 1f)).height(8.dp).background(
                                    when {
                                        v < 0.25f -> Color(0xFFE57373)
                                        v < 0.5f -> Color(0xFFF3B37C)
                                        else -> Color(0xFF9BD3AE)
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatureCard(c: Lore.Creature) {
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { open = !open }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(c.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Lia.Rose)
        Text(c.looks.replaceFirstChar { it.uppercase() } + ".", fontSize = 13.sp, lineHeight = 19.sp)
        if (open) {
            Text("Size: ${c.size}", fontSize = 12.sp, color = Lia.PlumSoft)
            Text("Nature: ${c.nature}", fontSize = 12.sp, color = Lia.PlumSoft)
            Text("Eats: ${c.diet}", fontSize = 12.sp, color = Lia.PlumSoft)
            Text("Did you know? ${c.fact}", fontSize = 12.sp, lineHeight = 17.sp, color = Lia.RoseDeep)
        } else Text("Tap for details", fontSize = 11.sp, color = Lia.PlumSoft)
    }
}

@Composable private fun SectionTitle(t: String) = Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Lia.PlumSoft, modifier = Modifier.padding(top = 6.dp))
@Composable private fun Muted(t: String) = Text(t, fontSize = 13.sp, lineHeight = 19.sp, color = Lia.Plum)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowChips(items: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { Chip(it) }
    }
}

