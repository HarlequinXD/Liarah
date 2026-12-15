package com.harlequinxd.liarah.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harlequinxd.liarah.UiState
import com.harlequinxd.liarah.brain.NoteTaker
import com.harlequinxd.liarah.data.Note

@Composable
fun MemoryScreen(
    state: UiState,
    onAdd: (String) -> Unit,
    onEdit: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onApply: () -> Unit,
) {
    var editing by remember { mutableStateOf<Note?>(null) }
    var adding by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Memory Book", style = androidx.compose.material3.MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(Lia.button)
                        .clickable(role = Role.Button) { adding = true }
                        .semantics { contentDescription = "Add a memory" },
                    contentAlignment = Alignment.Center,
                ) { Text("+", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            }
        }
        item {
            Text(
                "Little notes Liarah keeps about you. Tap one to edit it, or remove anything you'd rather she forgot.",
                fontSize = 13.sp, lineHeight = 19.sp, color = Lia.PlumSoft,
            )
        }
        item {
            SoftCard {
                Text("Our story so far", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.RoseDeep)
                Text(
                    state.summary.ifBlank { "Once you've talked for a while, Liarah will write down your story together here." },
                    fontSize = 14.sp, lineHeight = 21.sp, color = if (state.summary.isBlank()) Lia.PlumSoft else Lia.Plum,
                )
            }
        }
        NoteTaker.categoryOrder.forEach { cat ->
            val notes = state.notes.filter { it.category == cat }
            if (notes.isNotEmpty()) {
                item(key = "h-$cat") {
                    Text(NoteTaker.categoryTitle(cat), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft, modifier = Modifier.padding(top = 6.dp))
                }
                items(notes, key = { it.id }) { n ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.85f))
                            .clickable { editing = n }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(dotColor(cat)))
                        Text(n.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (state.notes.isEmpty()) {
            item { Text("No notes yet — tell her about yourself!", fontSize = 13.sp, color = Lia.PlumSoft) }
        } else {
            item { OutlineButton("Make sure she remembers these now", Modifier.fillMaxWidth().padding(top = 8.dp), onClick = onApply) }
        }
    }

    editing?.let { n ->
        NoteDialog("Edit memory", n.text, onDismiss = { editing = null }, onDelete = { onDelete(n.id); editing = null }) {
            onEdit(n.id, it); editing = null
        }
    }
    if (adding) NoteDialog("Tell her something to remember", "", onDismiss = { adding = false }, onDelete = null) {
        onAdd(it); adding = false
    }
}

private fun dotColor(cat: String) = when (cat) {
    "about" -> Color(0xFFEE7FA9)
    "likes" -> Color(0xFFC98BE6)
    "dislikes" -> Color(0xFF9E8CB8)
    "people" -> Color(0xFF8FB8E6)
    "life" -> Color(0xFFF3B37C)
    else -> Color(0xFFB9A3E8)
}

@Composable
private fun NoteDialog(title: String, initial: String, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Lia.Plum) },
        text = {
            Column {
                OutlinedTextField(text, { text = it.take(120) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save", color = Lia.Rose, fontWeight = FontWeight.Bold) } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Forget this", color = Lia.RoseDeep) }
                TextButton(onClick = onDismiss) { Text("Cancel", color = Lia.PlumSoft) }
            }
        },
    )
}
