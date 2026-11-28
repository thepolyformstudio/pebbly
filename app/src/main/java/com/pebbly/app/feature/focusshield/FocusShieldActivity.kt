package com.pebbly.app.feature.focusshield

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebbly.app.MainActivity
import com.pebbly.app.core.designsystem.LocalPebblyColors
import com.pebbly.app.core.designsystem.PebblyTheme

class FocusShieldActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val taskTitle = intent?.getStringExtra(FocusShieldService.EXTRA_TASK_TITLE) ?: "Deep Focus"

        setContent {
            PebblyTheme {
                val colors = LocalPebblyColors.current
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvas)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.card)
                            .border(2.dp, colors.honeyAmber, RoundedCornerShape(24.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("🐾 Cozy Deep Focus Shield", color = colors.honeyAmber, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Focusing on: $taskTitle",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Distracting social & entertainment apps are gently paused right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                startActivity(Intent(this@FocusShieldActivity, MainActivity::class.java))
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.sageMint)
                        ) {
                            Text("Back to Pebbly", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                FocusShieldService.takeBreak(this@FocusShieldActivity)
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Take 5m Break (Zero Guilt)")
                        }
                        OutlinedButton(
                            onClick = {
                                FocusShieldService.stopSession(this@FocusShieldActivity)
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("End Focus Session")
                        }
                    }
                }
            }
        }
    }
}
