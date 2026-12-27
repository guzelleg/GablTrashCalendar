package at.gabl.calendar

import at.gabl.calendar.domain.currentDateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CurrentDateTest {

    @Test
    fun `emits the new date when the day changes`() = runTest {
        val monday = LocalDate.of(2027, 1, 11)
        val clock = listOf(monday, monday, monday.plusDays(1)).iterator()

        val dates = currentDateFlow(pollIntervalMillis = 1) { clock.next() }.take(2).toList()

        assertEquals(listOf(monday, monday.plusDays(1)), dates)
    }
}
