package com.pebbly.app.feature.routineimport

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.scheduleparser.ParsedScheduleItem
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineImportSheet(
    parsedItems: List<ParsedScheduleItem>,
    inProgress: Boolean,
    onPickUri: (Uri, Boolean) -> Unit,
    onParseRawText: (String) -> Unit,
    onConfirmImport: (List<ParsedScheduleItem>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPebblyColors.current
    var pasteText by remember { mutableStateOf("") }
    var dayFilter by remember { mutableStateOf("All") }
    val editableItems = remember(parsedItems) {
        mutableStateListOf<ParsedScheduleItem>().apply { addAll(parsedItems) }
    }

    val filteredItems = remember(editableItems.toList(), dayFilter) {
        when (dayFilter) {
            "Weekdays" -> editableItems.filter { item -> item.daysOfWeek.any { it in 1..5 } }
            "Weekend" -> editableItems.filter { item -> item.daysOfWeek.any { it == 6 || it == 7 } }
            "Mon" -> editableItems.filter { 1 in it.daysOfWeek }
            "Tue" -> editableItems.filter { 2 in it.daysOfWeek }
            "Wed" -> editableItems.filter { 3 in it.daysOfWeek }
            "Thu" -> editableItems.filter { 4 in it.daysOfWeek }
            "Fri" -> editableItems.filter { 5 in it.daysOfWeek }
            "Sat" -> editableItems.filter { 6 in it.daysOfWeek }
            "Sun" -> editableItems.filter { 7 in it.daysOfWeek }
            else -> editableItems.toList()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickUri(uri, false)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickUri(uri, true)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.canvas) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Schedule & Routine Importer (On-Device)", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(
                text = "Upload a timetable photo or PDF (like routine.pdf). ML Kit OCR + ScheduleTextParser extract tasks 100% offline.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Pick Photo")
                }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Pick PDF")
                }
            }

            OutlinedTextField(
                value = pasteText,
                onValueChange = { pasteText = it },
                label = { Text("Or paste schedule lines (e.g. 08:30 AM Morning Yoga)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            if (pasteText.isNotBlank()) {
                OutlinedButton(onClick = { onParseRawText(pasteText) }) {
                    Text("Parse Pasted Lines")
                }
            }

            if (inProgress) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = colors.honeyAmber)
                    Text("Scanning schedule on-device...", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }
            }

            if (editableItems.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("All", "Weekdays", "Weekend", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { filter ->
                        FilterChip(
                            selected = dayFilter == filter,
                            onClick = { dayFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.height(210.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(filteredItems) { _, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.card)
                                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = colors.ink, fontWeight = FontWeight.Medium)
                                val timeText = item.dueMinuteOfDay?.let { min ->
                                    String.format(Locale.US, "%02d:%02d • ", min / 60, min % 60)
                                } ?: ""
                                Text(
                                    text = "$timeText${item.dayLabel} • ${item.effortTier.name} • ${item.category.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }
                            IconButton(onClick = { editableItems.remove(item) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove item", tint = colors.mutedText)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onConfirmImport(filteredItems, false) },
                        enabled = filteredItems.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Today (${filteredItems.size})")
                    }
                    Button(
                        onClick = { onConfirmImport(filteredItems, true) },
                        enabled = filteredItems.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint)
                    ) {
                        Text("Save Recurring", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
