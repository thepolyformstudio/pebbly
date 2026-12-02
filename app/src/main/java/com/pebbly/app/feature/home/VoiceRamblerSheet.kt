package com.pebbly.app.feature.home

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.domain.scheduleparser.RamblerParsedTask
import com.pebbly.app.domain.scheduleparser.RamblerTextSplitter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRamblerSheet(
    initialText: String = "",
    onInsertSingleText: (String) -> Unit,
    onAddSplitTasks: (List<RamblerParsedTask>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPebblyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var transcript by remember { mutableStateOf(initialText) }
    var livePartial by remember { mutableStateOf("") }
    var isRambling by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("Tap Start Rambling — pauses won't cut you off!") }
    var recognizerInstance by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var restartSignal by remember { mutableIntStateOf(0) }

    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val latestRambling by rememberUpdatedState(isRambling)

    fun appendPhrase(phrase: String) {
        val clean = phrase.trim()
        if (clean.isEmpty()) return
        transcript = if (transcript.isBlank()) clean else "${transcript.trimEnd()}, $clean"
    }

    // Fallback system dialog with extended silence timeout
    val systemFallbackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) appendPhrase(spoken)
        }
    }

    fun launchExtendedSystemMic() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 30_000L)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ramble freely — long pauses allowed...")
        }
        runCatching { systemFallbackLauncher.launch(intent) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted && speechAvailable) {
            isRambling = true
            restartSignal++
        } else if (!granted) {
            statusText = "Mic permission denied — using system voice popup or type below."
            launchExtendedSystemMic()
        }
    }

    DisposableEffect(speechAvailable) {
        if (!speechAvailable) {
            onDispose {}
        } else {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    statusText = "Listening continuously... pause anytime to think"
                }

                override fun onBeginningOfSpeech() {
                    statusText = "Hearing you..."
                }

                override fun onRmsChanged(rmsdB: Float) {
                    rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    statusText = "Processing phrase..."
                    rmsLevel = 0f
                }

                override fun onError(error: Int) {
                    rmsLevel = 0f
                    livePartial = ""
                    if (!latestRambling) return
                    when (error) {
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            statusText = "Still listening... take your time"
                            scope.launch {
                                delay(220L)
                                if (latestRambling) restartSignal++
                            }
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            isRambling = false
                            statusText = "Microphone permission needed."
                        }
                        else -> {
                            statusText = "Pausing mic ($error). Tap Resume or System Mic."
                            isRambling = false
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) appendPhrase(spoken)
                    livePartial = ""
                    rmsLevel = 0f
                    if (latestRambling) {
                        scope.launch {
                            delay(160L)
                            if (latestRambling) restartSignal++
                        }
                    } else {
                        statusText = "Stopped. Edit, insert, or split into tasks!"
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) livePartial = partial
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizerInstance = recognizer
            onDispose {
                runCatching { recognizer.destroy() }
                recognizerInstance = null
            }
        }
    }

    LaunchedEffect(restartSignal, isRambling) {
        val rec = recognizerInstance ?: return@LaunchedEffect
        if (isRambling && hasMicPermission && speechAvailable) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 30_000L)
            }
            runCatching { rec.startListening(intent) }
        }
    }

    // Auto-start listening cleanly if mic permission is already granted
    LaunchedEffect(Unit) {
        if (hasMicPermission && speechAvailable) {
            isRambling = true
            restartSignal++
        }
    }

    val combinedDisplay = remember(transcript, livePartial) {
        if (livePartial.isBlank()) transcript
        else if (transcript.isBlank()) livePartial
        else "$transcript $livePartial"
    }
    val parsedTasks = remember(combinedDisplay) {
        RamblerTextSplitter.extractTasks(combinedDisplay)
    }
    val pulseScale by animateFloatAsState(
        targetValue = if (isRambling) 1f + rmsLevel * 0.25f else 1f,
        label = "mic_pulse"
    )

    ModalBottomSheet(
        onDismissRequest = {
            isRambling = false
            runCatching { recognizerInstance?.stopListening() }
            onDismiss()
        },
        containerColor = colors.canvas
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("🎙️ Voice Rambler", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text(statusText, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(if (isRambling) Color(0xFFD96B43) else colors.sageMint),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = {
                            if (isRambling) {
                                isRambling = false
                                runCatching { recognizerInstance?.stopListening() }
                                if (livePartial.isNotBlank()) {
                                    appendPhrase(livePartial)
                                    livePartial = ""
                                }
                                statusText = "Paused listening."
                            } else if (!speechAvailable) {
                                launchExtendedSystemMic()
                            } else if (!hasMicPermission) {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                isRambling = true
                                restartSignal++
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isRambling) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isRambling) "Stop Rambling" else "Start Rambling",
                            tint = Color.White
                        )
                    }
                }
            }

            OutlinedTextField(
                value = transcript,
                onValueChange = { transcript = it },
                label = { Text("Your brain dump (no rush — keep speaking or edit)") },
                placeholder = { Text("e.g., Study math at 5 PM, call mom at 7 PM, buy milk...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            if (livePartial.isNotBlank()) {
                Text(
                    text = "Hearing: \"$livePartial\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.honeyAmber
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { launchExtendedSystemMic() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("System Mic (+15s)", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        transcript = ""
                        livePartial = ""
                    },
                    enabled = transcript.isNotBlank() || livePartial.isNotBlank()
                ) {
                    Text("Clear", fontSize = 12.sp, color = colors.mutedText)
                }
            }

            if (parsedTasks.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "✨ Split Preview (${parsedTasks.size} tasks)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.ink
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        parsedTasks.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.cardAlt)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${item.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.ink,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                item.dueMinuteOfDay?.let { min ->
                                    Text(
                                        text = "⏰ ${formatRamblerMinutes(min)}",
                                        fontSize = 11.sp,
                                        color = colors.honeyAmber,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = combinedDisplay.isNotBlank(),
                    onClick = {
                        isRambling = false
                        runCatching { recognizerInstance?.stopListening() }
                        onInsertSingleText(combinedDisplay.trim())
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Put in Box", fontSize = 12.sp)
                }
                Button(
                    enabled = parsedTasks.isNotEmpty(),
                    onClick = {
                        isRambling = false
                        runCatching { recognizerInstance?.stopListening() }
                        onAddSplitTasks(parsedTasks)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Add ${parsedTasks.size} Task${if (parsedTasks.size == 1) "" else "s"}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun formatRamblerMinutes(totalMinutes: Int): String {
    val hour24 = (totalMinutes / 60) % 24
    val minute = totalMinutes % 60
    val period = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
}
