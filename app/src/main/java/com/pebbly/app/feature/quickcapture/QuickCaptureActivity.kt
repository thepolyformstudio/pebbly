package com.pebbly.app.feature.quickcapture

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebbly.app.MainActivity
import com.pebbly.app.PebblyApplication
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.PebblyPreferences
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.core.designsystem.PebblyTheme
import com.pebbly.app.feature.widget.PebblyGlanceWidget
import kotlinx.coroutines.launch
import java.time.LocalDate

class QuickCaptureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        @Suppress("DEPRECATION")
        val sharedUri: Uri? = intent?.getParcelableExtra(Intent.EXTRA_STREAM)

        if (sharedUri != null) {
            val forward = Intent(this, MainActivity::class.java).apply {
                putExtra("shared_schedule_uri", sharedUri.toString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(forward)
            finish()
            return
        }

        val container = (application as PebblyApplication).container

        setContent {
            val prefs by container.preferences.preferences.collectAsState(initial = PebblyPreferences())
            val isProMode = prefs.experienceMode == AppExperienceMode.PROFESSIONAL
            PebblyTheme(professionalMode = isProMode, proDarkMode = prefs.proDarkTheme) {
                val colors = LocalPebblyColors.current
                val scope = rememberCoroutineScope()
                var title by remember { mutableStateOf(sharedText) }
                var tier by remember { mutableStateOf(EffortTier.QUICK_WIN) }

                val voiceLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val spoken = result.data
                            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                            ?.firstOrNull()
                        if (!spoken.isNullOrBlank()) {
                            title = if (title.isBlank()) spoken else "${title.trimEnd()} $spoken"
                        }
                    }
                }

                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    color = colors.canvas,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Quick Capture", color = colors.ink)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = { Text("What's on your mind?") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EffortTier.entries.forEach { option ->
                                val label = if (isProMode) {
                                    when (option) {
                                        EffortTier.QUICK_WIN -> "P3 Quick"
                                        EffortTier.STANDARD -> "P2 Standard"
                                        EffortTier.BOSS -> "P1 Focus"
                                    }
                                } else {
                                    when (option) {
                                        EffortTier.QUICK_WIN -> "🍓 Quick"
                                        EffortTier.STANDARD -> "🍲 Standard"
                                        EffortTier.BOSS -> "✨ Boss"
                                    }
                                }
                                FilterChip(
                                    selected = tier == option,
                                    onClick = { tier = option },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val voiceIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15_000L)
                                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
                                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 30_000L)
                                    }
                                    runCatching { voiceLauncher.launch(voiceIntent) }
                                }
                            ) {
                                Text("Voice")
                            }
                            Button(
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint),
                                enabled = title.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        val energy = when (tier) {
                                            EffortTier.QUICK_WIN -> EnergyLevel.LOW
                                            EffortTier.STANDARD -> EnergyLevel.MEDIUM
                                            EffortTier.BOSS -> EnergyLevel.DEEP_FOCUS
                                        }
                                        container.database.taskDao().insert(
                                            TaskEntity(
                                                title = title.trim(),
                                                effortTier = tier,
                                                requiredEnergy = energy,
                                                scheduledDateEpochDay = LocalDate.now().toEpochDay()
                                            )
                                        )
                                        PebblyGlanceWidget.refreshAll(this@QuickCaptureActivity)
                                        finish()
                                    }
                                }
                            ) {
                                Text("Save Task")
                            }
                        }
                    }
                }
            }
        }
    }
}
