package com.pebbly.app

import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.feature.alerts.AlertReceiver
import com.pebbly.app.feature.alerts.AlertTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class AlarmSchedulerTest {

    @Test
    fun `schedules pre-due, 1m bubble, and exact due-now alerts with unique codes`() {
        val zone = ZoneId.of("UTC")
        val date = LocalDate.of(2026, 12, 2)
        val task = TaskEntity(
            id = 42L,
            title = "Morning Study Block",
            scheduledDateEpochDay = date.toEpochDay(),
            dueMinuteOfDay = 10 * 60, // 10:00 AM
            alertsEnabled = true
        )
        val nowMillis = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

        val triggers = AlertTimeCalculator.computeTriggers(
            task = task,
            preDueEnabled = true,
            leadMinutes = 15,
            bubbleEnabled = true,
            nowMillis = nowMillis,
            zoneId = zone
        )

        assertEquals(3, triggers.size)
        assertEquals(3, triggers.map { it.requestCode }.toSet().size)
        assertEquals(AlertReceiver.ACTION_PRE_DUE_ALERT, triggers[0].action)
        assertEquals(AlertReceiver.ACTION_START_BUBBLE, triggers[1].action)
        assertEquals(AlertReceiver.ACTION_DUE_NOW_ALERT, triggers[2].action)
    }

    @Test
    fun `task due in 5 minutes still schedules bubble and exact due-now alert when pre-due passed`() {
        val zone = ZoneId.of("UTC")
        val date = LocalDate.of(2026, 12, 2)
        val task = TaskEntity(
            id = 7L,
            title = "Standup Call",
            scheduledDateEpochDay = date.toEpochDay(),
            dueMinuteOfDay = 9 * 60 + 5,
            alertsEnabled = true
        )
        val nowMillis = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

        val triggers = AlertTimeCalculator.computeTriggers(
            task = task,
            preDueEnabled = true,
            leadMinutes = 15,
            bubbleEnabled = true,
            nowMillis = nowMillis,
            zoneId = zone
        )

        assertEquals(listOf(AlertReceiver.ACTION_START_BUBBLE, AlertReceiver.ACTION_DUE_NOW_ALERT), triggers.map { it.action })
    }

    @Test
    fun `completed or alerts-disabled tasks schedule no alerts`() {
        val zone = ZoneId.of("UTC")
        val date = LocalDate.of(2026, 12, 2)
        val nowMillis = date.atTime(LocalTime.of(8, 0)).atZone(zone).toInstant().toEpochMilli()

        val disabled = TaskEntity(id = 1L, title = "Break", scheduledDateEpochDay = date.toEpochDay(), dueMinuteOfDay = 12 * 60, alertsEnabled = false)
        val completed = disabled.copy(id = 2L, alertsEnabled = true, isCompleted = true)

        assertTrue(AlertTimeCalculator.computeTriggers(disabled, true, 15, true, nowMillis, zone).isEmpty())
        assertTrue(AlertTimeCalculator.computeTriggers(completed, true, 15, true, nowMillis, zone).isEmpty())
    }
}
