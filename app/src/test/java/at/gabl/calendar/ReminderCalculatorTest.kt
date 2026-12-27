package at.gabl.calendar

import at.gabl.calendar.data.model.I18nText
import at.gabl.calendar.data.model.ReminderConfig
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.domain.PickupOccurrence
import at.gabl.calendar.domain.ResolvedSchedule
import at.gabl.calendar.domain.ScheduleResolver
import at.gabl.calendar.notifications.AddressSchedulePair
import at.gabl.calendar.notifications.ReminderCalculator
import at.gabl.calendar.notifications.ScheduledPerPickupTrigger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime

class ReminderCalculatorTest {

    private val repository = TestAssetLoader.createRepository()

    @Test
    fun `per-pickup reminder schedules 1 day before at configured evening time`() = runTest {
        val (cal, addr) = repository.getReferenceCalendarAndAddress(
            municipalityId = "berg",
            addressId = "berg",
            preferredYear = 2026
        )!!
        val configAddr = SavedAddressConfig(
            id = "berg-1",
            municipalityId = cal.municipalityId,
            municipalityName = cal.municipality,
            addressId = addr.id,
            addressLabel = addr.label,
            locality = addr.locality,
            categorySelections = ScheduleResolver.buildDefaultSelections(cal, addr)
        )
        val schedule = repository.resolveSchedule(configAddr)

        // Berg 2026 has RM & BIO on 2026-01-13
        val now = ZonedDateTime.of(
            LocalDate.of(2026, 1, 10),
            LocalTime.of(12, 0),
            ReminderCalculator.VIENNA_ZONE
        )
        val reminderConfig = ReminderConfig(
            enabled = true,
            perPickupEnabled = true,
            daysBefore = 1,
            perPickupHour = 18,
            perPickupMinute = 30
        )

        val trigger = ReminderCalculator.computeNextPerPickupTrigger(
            now = now,
            schedules = listOf(AddressSchedulePair(configAddr.copy(reminderConfig = reminderConfig), schedule))
        )

        assertNotNull(trigger)
        assertEquals(LocalDate.of(2026, 1, 13), trigger!!.pickupDate)
        assertEquals(
            ZonedDateTime.of(LocalDate.of(2026, 1, 12), LocalTime.of(18, 30), ReminderCalculator.VIENNA_ZONE),
            trigger.triggerAt
        )
        val bodyDe = ReminderCalculator.formatPerPickupBody(trigger.itemsByAddress, "de", totalAddressCount = 1)
        assertTrue(bodyDe.contains("Restmüll"))
        assertTrue(bodyDe.contains("Biotonne"))
    }

    @Test
    fun `weekly summary finds next chosen weekday and aggregates 7-day window across multiple addresses`() = runTest {
        val (calBerg, addrBerg) = repository.getReferenceCalendarAndAddress("berg", "berg", 2026)!!
        val (calAu, addrAu) = repository.getReferenceCalendarAndAddress("au-am-leithaberge", "au-am-leithaberge", 2026)!!

        val savedBerg = SavedAddressConfig(
            id = "1",
            municipalityId = calBerg.municipalityId,
            municipalityName = calBerg.municipality,
            addressId = addrBerg.id,
            addressLabel = addrBerg.label,
            locality = addrBerg.locality,
            categorySelections = ScheduleResolver.buildDefaultSelections(calBerg, addrBerg)
        )
        val savedAu = SavedAddressConfig(
            id = "2",
            municipalityId = calAu.municipalityId,
            municipalityName = calAu.municipality,
            addressId = addrAu.id,
            addressLabel = addrAu.label,
            locality = addrAu.locality,
            categorySelections = ScheduleResolver.buildDefaultSelections(calAu, addrAu)
        )

        val pairs = listOf(
            AddressSchedulePair(savedBerg, repository.resolveSchedule(savedBerg)),
            AddressSchedulePair(savedAu, repository.resolveSchedule(savedAu))
        )

        // Sunday 2026-01-11 at 19:00 -> next Sunday 18:00 must be 2026-01-18 at 18:00
        val sundayEveningAfter18 = ZonedDateTime.of(
            LocalDate.of(2026, 1, 11),
            LocalTime.of(19, 0),
            ReminderCalculator.VIENNA_ZONE
        )
        val reminderConfig = ReminderConfig(
            enabled = true,
            weeklySummaryEnabled = true,
            weeklyDayOfWeekIso = DayOfWeek.SUNDAY.value,
            weeklyHour = 18,
            weeklyMinute = 0
        )

        val nextWeekly = ReminderCalculator.computeNextWeeklyTriggerTime(sundayEveningAfter18, reminderConfig)
        assertEquals(
            ZonedDateTime.of(LocalDate.of(2026, 1, 18), LocalTime.of(18, 0), ReminderCalculator.VIENNA_ZONE),
            nextWeekly
        )

        val payload = ReminderCalculator.buildWeeklySummaryPayload(
            windowStart = LocalDate.of(2026, 1, 12),
            schedules = pairs
        )
        assertTrue(payload.entries.isNotEmpty())
        val formattedEn = ReminderCalculator.formatWeeklyBody(payload, "en", totalAddressCount = 2)
        assertTrue("Expected multi-address labels in weekly summary", formattedEn.contains("Berg"))
        assertTrue("Expected multi-address labels in weekly summary", formattedEn.contains("Au am Leithaberge"))
    }

    // Pickups on two consecutive Mondays and one Tuesday, bins out by 06:00
    private val monday = LocalDate.of(2027, 1, 11)

    private fun schedules(
        vararg dates: LocalDate,
        reminders: ReminderConfig = dayBefore,
        id: String = "1"
    ): List<AddressSchedulePair> {
        val occurrences = dates.map {
            PickupOccurrence(it, "RM", I18nText("Restmüll"), "#000000", "pickup", "RM", "RM", "06:00", null)
        }
        val schedule = ResolvedSchedule(
            occurrences = occurrences,
            occurrencesByDate = occurrences.groupBy { it.date },
            activeCategories = emptyList(),
            minYearMonth = YearMonth.of(2027, 1),
            maxYearMonth = YearMonth.of(2027, 12)
        )
        val address = SavedAddressConfig(id, "m", "M", "a$id", "Street $id", "M", reminderConfig = reminders)
        return listOf(AddressSchedulePair(address, schedule))
    }

    private fun at(date: LocalDate, hour: Int, minute: Int): ZonedDateTime =
        date.atTime(hour, minute).atZone(ReminderCalculator.VIENNA_ZONE)

    private val dayBefore = ReminderConfig(enabled = true, perPickupEnabled = true, daysBefore = 1)

    @Test
    fun `same-day reminders always fire before bins have to be out`() {
        // An already saved config with the evening default is corrected as well
        val trigger = ReminderCalculator.computeNextPerPickupTrigger(
            now = at(monday.minusDays(2), 12, 0),
            schedules = schedules(monday, reminders = dayBefore.copy(daysBefore = 0))
        )
        assertEquals(at(monday, 5, 30), trigger!!.triggerAt)

        val sameDay = dayBefore.withDaysBefore(0)
        assertEquals(LocalTime.of(5, 30), sameDay.perPickupTime)
        assertEquals(LocalTime.of(18, 30), sameDay.withDaysBefore(1).perPickupTime)
        assertEquals(LocalTime.of(4, 45), sameDay.copy(perPickupHour = 4, perPickupMinute = 45).normalized().perPickupTime)
        assertEquals(LocalTime.of(5, 30), sameDay.copy(perPickupHour = 6, perPickupMinute = 0).normalized().perPickupTime)
    }

    @Test
    fun `a missed reminder is caught up once and dropped after the pickup`() {
        val pairs = schedules(monday, monday.plusDays(7))
        val lastSync = at(monday.minusDays(1), 12, 0)
        fun due(after: ZonedDateTime, now: ZonedDateTime) =
            ReminderCalculator.findDuePerPickupTriggers(after, now, pairs).map { it.pickupDate }

        assertEquals(emptyList<LocalDate>(), due(lastSync, at(monday.minusDays(1), 18, 29)))
        assertEquals(listOf(monday), due(lastSync, at(monday.minusDays(1), 18, 30)))
        // Phone was off at 18:30
        assertEquals(listOf(monday), due(lastSync, at(monday.minusDays(1), 22, 0)))
        // Already handled at 18:30, so it is not repeated
        assertEquals(emptyList<LocalDate>(), due(at(monday.minusDays(1), 18, 30), at(monday.minusDays(1), 22, 0)))
        // Too late to be useful
        assertEquals(emptyList<LocalDate>(), due(lastSync, at(monday, 9, 0)))
    }

    @Test
    fun `reminders for two pickup days due together are both kept`() {
        val due = ReminderCalculator.findDuePerPickupTriggers(
            after = at(monday.minusDays(3), 12, 0),
            now = at(monday.minusDays(1), 20, 0),
            schedules = schedules(monday, monday.plusDays(1), reminders = dayBefore.copy(daysBefore = 2))
        )
        assertEquals(listOf(monday, monday.plusDays(1)), due.map { it.pickupDate })
    }

    @Test
    fun `weekly summary is caught up once and covers the week after it`() {
        val weekly = ReminderConfig(
            enabled = true,
            weeklySummaryEnabled = true,
            weeklyDayOfWeekIso = DayOfWeek.MONDAY.value
        )
        val lastSync = at(monday.minusDays(1), 12, 0)
        assertNull(ReminderCalculator.findDueWeeklyTrigger(lastSync, at(monday, 17, 59), weekly))
        val due = ReminderCalculator.findDueWeeklyTrigger(lastSync, at(monday.plusDays(1), 9, 0), weekly)
        assertEquals(at(monday, 18, 0), due)
        assertNull(ReminderCalculator.findDueWeeklyTrigger(due!!, at(monday.plusDays(1), 9, 0), weekly))

        val pairs = schedules(monday, monday.plusDays(1), monday.plusDays(7))
        fun datesAt(now: ZonedDateTime) = ReminderCalculator
            .buildWeeklySummaryPayload(due.toLocalDate().plusDays(1), pairs, now).entries.map { it.date }

        // This morning's pickup is over; next Monday's is before the next summary
        assertEquals(listOf(monday.plusDays(1), monday.plusDays(7)), datesAt(at(monday, 18, 0)))
        // Delivered late: Tuesday's pickup is over too
        assertEquals(listOf(monday.plusDays(7)), datesAt(at(monday.plusDays(1), 9, 0)))
    }

    @Test
    fun `each address is reminded with its own settings`() {
        val evening = schedules(monday, id = "1")
        val twoDays = schedules(monday, reminders = dayBefore.copy(daysBefore = 2, perPickupHour = 9, perPickupMinute = 0), id = "2")
        val off = schedules(monday, reminders = dayBefore.disabled(), id = "3")
        val all = evening + twoDays + off
        fun addresses(trigger: ScheduledPerPickupTrigger?) = trigger!!.itemsByAddress.map { it.first.id }

        val first = ReminderCalculator.computeNextPerPickupTrigger(at(monday.minusDays(5), 12, 0), all)
        assertEquals(at(monday.minusDays(2), 9, 0), first!!.triggerAt)
        assertEquals(listOf("2"), addresses(first))
        val second = ReminderCalculator.computeNextPerPickupTrigger(first.triggerAt, all)
        assertEquals(at(monday.minusDays(1), 18, 30), second!!.triggerAt)
        assertEquals(listOf("1"), addresses(second))
        assertNull(ReminderCalculator.computeNextPerPickupTrigger(second.triggerAt, all))

        // The notification names the address even though only one is due
        val body = ReminderCalculator.formatPerPickupBody(second.itemsByAddress, "de", totalAddressCount = 3)
        assertEquals("Street 1: Restmüll", body)
    }

    @Test
    fun `addresses with the same settings share one reminder`() {
        val due = ReminderCalculator.findDuePerPickupTriggers(
            after = at(monday.minusDays(1), 12, 0),
            now = at(monday.minusDays(1), 18, 30),
            schedules = schedules(monday, id = "1") + schedules(monday, id = "2")
        )
        assertEquals(1, due.size)
        assertEquals(listOf("1", "2"), due.single().itemsByAddress.map { it.first.id })
    }

    @Test
    fun `weekly summaries follow the day of each address`() {
        val weekly = ReminderConfig(enabled = true, weeklySummaryEnabled = true)
        val sunday = monday.minusDays(1)
        val all = schedules(monday, reminders = weekly, id = "1") +
            schedules(monday, reminders = weekly.copy(weeklyDayOfWeekIso = DayOfWeek.SATURDAY.value), id = "2") +
            schedules(monday, id = "3")

        assertEquals(at(sunday.minusDays(1), 18, 0), ReminderCalculator.computeNextWeeklyTrigger(at(sunday.minusDays(1), 12, 0), all))
        assertEquals(at(sunday, 18, 0), ReminderCalculator.computeNextWeeklyTrigger(at(sunday.minusDays(1), 18, 0), all))

        val due = ReminderCalculator.findDueWeeklySummaries(at(sunday, 12, 0), at(sunday, 18, 0), all)
        assertEquals(listOf("1"), due.single().entries.map { it.address.id })
    }

    @Test
    fun `the closed weekly notification mentions every pickup`() {
        val weekly = ReminderConfig(enabled = true, weeklySummaryEnabled = true)
        val sunday = monday.minusDays(1)
        val pairs = schedules(monday, monday.plusDays(2), monday.plusDays(4), reminders = weekly)

        val summary = ReminderCalculator.findDueWeeklySummaries(at(sunday, 12, 0), at(sunday, 18, 0), pairs).single()

        assertEquals(3, summary.entries.size)
        assertEquals("Mon Restmüll · Wed Restmüll · Fri Restmüll", ReminderCalculator.formatWeeklyPreview(summary, "en"))
        assertEquals(3, ReminderCalculator.formatWeeklyBody(summary, "en", totalAddressCount = 1).lines().size)
    }
}
