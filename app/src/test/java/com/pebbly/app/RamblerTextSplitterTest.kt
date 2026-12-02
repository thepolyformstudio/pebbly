package com.pebbly.app

import com.pebbly.app.domain.scheduleparser.RamblerTextSplitter
import org.junit.Assert.assertEquals
import org.junit.Test

class RamblerTextSplitterTest {

    @Test
    fun `splits brain dump ramble into tasks with extracted times`() {
        val transcript = "Um I need to study biology at 5 PM, also buy groceries and call mom at 7:30 pm"
        val tasks = RamblerTextSplitter.extractTasks(transcript)

        assertEquals(3, tasks.size)
        assertEquals("Study biology", tasks[0].title)
        assertEquals(17 * 60, tasks[0].dueMinuteOfDay)

        assertEquals("Buy groceries", tasks[1].title)
        assertEquals(null, tasks[1].dueMinuteOfDay)

        assertEquals("Call mom", tasks[2].title)
        assertEquals(19 * 60 + 30, tasks[2].dueMinuteOfDay)
    }

    @Test
    fun `does not confuse quantities like read 2 chapters as time`() {
        val transcript = "Remember to read 2 chapters and drink water"
        val tasks = RamblerTextSplitter.extractTasks(transcript)

        assertEquals(2, tasks.size)
        assertEquals("Read 2 chapters", tasks[0].title)
        assertEquals(null, tasks[0].dueMinuteOfDay)
        assertEquals("Drink water", tasks[1].title)
    }
}
