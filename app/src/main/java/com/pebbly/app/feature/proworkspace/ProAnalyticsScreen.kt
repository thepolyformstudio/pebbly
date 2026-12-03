package com.pebbly.app.feature.proworkspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebbly.app.HomeUiState
import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.designsystem.LocalPebblyColors
import java.time.LocalDate

@Composable
fun ProAnalyticsScreen(uiState: HomeUiState) {
    val colors = LocalPebblyColors.current
    val today = LocalDate.now().toEpochDay()
    val todayTasks = uiState.allTasks.filter { it.scheduledDateEpochDay == today }
    val todayDone = todayTasks.count { it.isCompleted }
    val todayRate = if (todayTasks.isEmpty()) 0 else (todayDone * 100) / todayTasks.size

    val last7Start = today - 6L
    val last7Done = uiState.allTasks.count { it.isCompleted && it.scheduledDateEpochDay in last7Start..today }
    val totalCompleted = uiState.allTasks.count { it.isCompleted }
    val deepFocusDone = uiState.allTasks.count { it.isCompleted && it.effortTier == EffortTier.BOSS }

    val workDone = uiState.allTasks.count { it.isCompleted && it.category == TaskCategory.WORK_STUDY }
    val healthDone = uiState.allTasks.count { it.isCompleted && it.category == TaskCategory.HEALTH }
    val restDone = uiState.allTasks.count { it.isCompleted && it.category == TaskCategory.REST }
    val maxDomain = maxOf(workDone, healthDone, restDone, 1)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Execution Analytics", style = MaterialTheme.typography.headlineSmall, color = colors.ink)
                Text("Completion velocity, domain balance & 14-day output", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
            }
        }

        // KPI Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProKpiCard(title = "Today Rate", value = "$todayRate%", modifier = Modifier.weight(1f))
                ProKpiCard(title = "Done (7d)", value = "$last7Done", modifier = Modifier.weight(1f))
                ProKpiCard(title = "P1 Focus", value = "$deepFocusDone", modifier = Modifier.weight(1f))
            }
        }

        // Domain Breakdown
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Breakdown by Domain", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text("$totalCompleted total", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = colors.mutedText)
                }
                ProDomainRow("Work & Study", workDone, maxDomain, colors.honeyAmber)
                ProDomainRow("Health & Movement", healthDone, maxDomain, colors.sageMint)
                ProDomainRow("Rest & Personal", restDone, maxDomain, colors.skyPeriwinkle)
            }
        }

        // 14-Day Execution Consistency Heatmap
        item {
            val todayDate = LocalDate.now()
            val recentDays = (13 downTo 0).map { todayDate.minusDays(it.toLong()) }
            val countsByDay = uiState.allTasks
                .filter { it.isCompleted }
                .groupingBy { it.scheduledDateEpochDay }
                .eachCount()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("14-Day Output", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text("Tasks completed/day", fontSize = 11.sp, color = colors.mutedText)
                }

                recentDays.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEach { d ->
                            val count = countsByDay[d.toEpochDay()] ?: 0
                            val bg = when {
                                count >= 4 -> colors.honeyAmber
                                count > 0 -> colors.honeyAmber.copy(alpha = 0.22f)
                                else -> colors.cardAlt
                            }
                            val fg = when {
                                count >= 4 -> Color.White
                                count > 0 -> colors.ink
                                else -> colors.mutedText
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("${d.dayOfMonth}", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = fg.copy(alpha = 0.8f))
                                Text(if (count > 0) "$count" else "–", fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = fg)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProKpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalPebblyColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(title, fontSize = 11.sp, color = colors.mutedText)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = colors.ink)
    }
}

@Composable
private fun ProDomainRow(label: String, count: Int, maxCount: Int, barColor: Color) {
    val colors = LocalPebblyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.ink)
            Text("$count tasks", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = colors.mutedText)
        }
        LinearProgressIndicator(
            progress = { if (count == 0) 0.04f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = colors.cardAlt
        )
    }
}
