package com.pebbly.app.feature.proworkspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.HomeUiState
import com.pebbly.app.core.database.DiaryEntryEntity
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.feature.home.VoiceRamblerSheet
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun ProDiaryScreen(
    uiState: HomeUiState,
    onSaveEntry: (Long, String, String, Long) -> Unit,
    onDeleteEntry: (Long) -> Unit
) {
    val colors = LocalPebblyColors.current
    var activeEpochDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var selectedTag by remember { mutableStateOf("Deep Work") }
    var noteInput by remember { mutableStateOf("") }
    var editingId by remember { mutableLongStateOf(0L) }
    var showDictationSheet by remember { mutableStateOf(false) }

    val activeDate = LocalDate.ofEpochDay(activeEpochDay)
    val completedOnDate = uiState.allTasks.filter {
        it.scheduledDateEpochDay == activeEpochDay && it.isCompleted
    }
    val tags = listOf("Deep Work", "Win", "Blocker", "Lesson", "Personal")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Date Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily Diary", style = MaterialTheme.typography.headlineSmall, color = colors.ink)
                    Text("Record work completed, notes & reflections", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    DiaryNavPill("<") { activeEpochDay -= 1L }
                    DiaryNavPill(activeDate.format(DateTimeFormatter.ofPattern("MMM d")), selected = true) {
                        activeEpochDay = LocalDate.now().toEpochDay()
                    }
                    DiaryNavPill(">") { activeEpochDay += 1L }
                }
            }
        }

        // Completed tasks reference banner with 1-tap import into diary
        if (completedOnDate.isNotEmpty()) {
            item {
                val summaryTitles = completedOnDate.joinToString(" · ") { it.title }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.honeyAmber.copy(alpha = 0.14f))
                        .border(1.dp, colors.honeyAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${completedOnDate.size} Completed on ${activeDate.format(DateTimeFormatter.ofPattern("MMM d"))}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.softLavender)
                        Text(summaryTitles, fontSize = 11.sp, color = colors.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = {
                        val bulletBlock = completedOnDate.joinToString("\n") { "- ${it.title}" }
                        noteInput = if (noteInput.isBlank()) bulletBlock else "${noteInput.trimEnd()}\n$bulletBlock"
                    }) {
                        Text("+ Log tasks", fontSize = 11.sp, color = colors.ink)
                    }
                }
            }
        }

        // Daily Note Composer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (editingId != 0L) "Editing Entry" else "New Note",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink
                    )
                    Text(
                        text = activeDate.format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.mutedText
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tags.forEach { tag ->
                        val active = selectedTag == tag
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.honeyAmber.copy(alpha = 0.22f) else colors.cardAlt)
                                .border(1.dp, if (active) colors.honeyAmber else colors.hairlineBorder, RoundedCornerShape(8.dp))
                                .clickable { selectedTag = tag }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(tag, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) colors.softLavender else colors.mutedText)
                        }
                    }
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    placeholder = { Text("What did you get done or want to note for today?") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (editingId != 0L) {
                        OutlinedButton(onClick = { editingId = 0L; noteInput = "" }) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(onClick = { showDictationSheet = true }) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Dictate note", modifier = Modifier.size(16.dp), tint = colors.honeyAmber)
                        Text(" Dictate", fontSize = 12.sp)
                    }
                    Button(
                        enabled = noteInput.isNotBlank(),
                        onClick = {
                            onSaveEntry(activeEpochDay, selectedTag, noteInput, editingId)
                            noteInput = ""
                            editingId = 0L
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.honeyAmber),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (editingId != 0L) "Update" else "Save Entry", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent Entries (${uiState.diaryEntries.size})",
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink
            )
        }

        if (uiState.diaryEntries.isEmpty()) {
            item {
                Text(
                    text = "No diary entries yet—log your first highlight or daily note above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
            }
        } else {
            items(uiState.diaryEntries, key = { it.id }) { entry ->
                ProDiaryEntryCard(
                    entry = entry,
                    onEdit = {
                        editingId = entry.id
                        activeEpochDay = entry.entryDateEpochDay
                        selectedTag = entry.tag
                        noteInput = entry.content
                    },
                    onDelete = { onDeleteEntry(entry.id) }
                )
            }
        }
    }

    if (showDictationSheet) {
        VoiceRamblerSheet(
            initialText = noteInput,
            onInsertSingleText = { text -> noteInput = text; showDictationSheet = false },
            onAddSplitTasks = { split ->
                val bulletText = split.joinToString("\n") { "- ${it.title}" }
                noteInput = if (noteInput.isBlank()) bulletText else "${noteInput.trimEnd()}\n$bulletText"
                showDictationSheet = false
            },
            onDismiss = { showDictationSheet = false }
        )
    }
}

@Composable
private fun ProDiaryEntryCard(
    entry: DiaryEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val date = LocalDate.ofEpochDay(entry.entryDateEpochDay)
    val accent = when (entry.tag) {
        "Win" -> colors.sageMint
        "Blocker" -> colors.goldenMarigold
        else -> colors.honeyAmber
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
            .clickable { onEdit() }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Column(modifier = Modifier.width(50.dp)) {
            Text(
                text = date.format(DateTimeFormatter.ofPattern("MMM d")),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = colors.ink
            )
            Text(
                text = date.format(DateTimeFormatter.ofPattern("EEE")),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = colors.mutedText
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(entry.tag, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
            Text(entry.content, style = MaterialTheme.typography.bodySmall, color = colors.ink)
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete entry", tint = colors.mutedText, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DiaryNavPill(text: String, selected: Boolean = false, onClick: () -> Unit) {
    val colors = LocalPebblyColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.honeyAmber else colors.card)
            .border(1.dp, if (selected) colors.honeyAmber else colors.hairlineBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            color = if (selected) Color.White else colors.ink,
            maxLines = 1,
            softWrap = false
        )
    }
}
