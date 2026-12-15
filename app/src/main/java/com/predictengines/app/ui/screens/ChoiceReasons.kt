package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import com.predictengines.app.data.ListChoices
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary

/** "Why I chose it": a dropdown of reasons (several can be ticked) saved with the choice for [gameId]. */
@Composable
internal fun ChoiceReasons(gameId: String, notes: List<String>, prompt: Boolean = false, onPrompted: () -> Unit = {}) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(prompt) { if (prompt) { open = true; onPrompted() } }
    var typing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    fun save(list: List<String>) { ListChoices.onNotes?.invoke(gameId, list) }
    val shown = notes.map { it.removePrefix("Other: ").let { r -> if (it.startsWith("Other: ")) "Other: $r" else it } }
    Column {
        TextButton(onClick = { open = true }) {
            Text(
                if (notes.isEmpty()) "Why did you choose it? ▾" else "Why: ${shown.joinToString(", ")} ▾",
                color = IndigoPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ListChoices.REASONS.forEach { (label, meaning) ->
                val on = if (label == "Other") notes.any { it.startsWith("Other") } else label in notes
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = on, onCheckedChange = null)
                            Column {
                                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(meaning, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    },
                    onClick = {
                        if (label == "Other") {
                            if (on) save(notes.filter { !it.startsWith("Other") }) else { text = ""; typing = true; open = false }
                        } else save(if (on) notes - label else notes + label)
                    }
                )
            }
            DropdownMenuItem(text = { Text("Done", color = IndigoPrimary, fontWeight = FontWeight.Bold) }, onClick = { open = false })
        }
    }
    if (typing) AlertDialog(
        onDismissRequest = { typing = false },
        title = { Text("Your reason") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it.take(80) }, singleLine = true, placeholder = { Text("Type it in a few words") }) },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) save(notes.filter { !it.startsWith("Other") } + "Other: ${text.trim()}"); typing = false }) { Text("Save", color = IndigoPrimary) }
        },
        dismissButton = { TextButton(onClick = { typing = false }) { Text("Cancel") } }
    )
}
