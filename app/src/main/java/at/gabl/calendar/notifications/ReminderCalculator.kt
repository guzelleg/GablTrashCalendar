package at.gabl.calendar.notifications

import at.gabl.calendar.data.model.ReminderConfig
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.domain.PickupOccurrence
import at.gabl.calendar.domain.ResolvedSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class AddressSchedulePair(
    val address: SavedAddressConfig,
    val schedule: ResolvedSchedule
)

data class ScheduledPerPickupTrigger(
    val triggerAt: ZonedDateTime,
    val pickupDate: LocalDate,
    val itemsByAddress: List<Pair<SavedAddressConfig, List<PickupOccurrence>>>
)

data class WeeklySummaryPayload(
    val windowStart: LocalDate,
    val windowEndInclusive: LocalDate,
    val entries: List<WeeklySummaryLine>
)

data class WeeklySummaryLine(
    val date: LocalDate,
    val address: SavedAddressConfig,
    val occurrences: List<PickupOccurrence>
)

object ReminderCalculator {

    val VIENNA_ZONE: ZoneId = ZoneId.of("Europe/Vienna")
    private const val LATE_REMINDER_GRACE_HOURS = 2L

    /**
     * Finds the soonest upcoming per-pickup notification trigger strictly after [now], using each
     * address's own settings. Addresses reminded at the same time about the same day are grouped.
     */
    fun computeNextPerPickupTrigger(
        now: ZonedDateTime,
        schedules: List<AddressSchedulePair>
    ): ScheduledPerPickupTrigger? {
        return perPickupTriggers(schedules) { it.isAfter(now) }.firstOrNull()
    }

    /** All per-pickup triggers whose time passes [timeFilter], soonest first. */
    private fun perPickupTriggers(
        schedules: List<AddressSchedulePair>,
        timeFilter: (ZonedDateTime) -> Boolean
    ): List<ScheduledPerPickupTrigger> {
        return schedules
            .filter { it.address.reminders.isPerPickupActive }
            .flatMap { pair ->
                pair.schedule.occurrencesByDate
                    .filterValues { it.isNotEmpty() }
                    .map { (date, items) ->
                        val triggerAt = perPickupTriggerTime(date, pair.address.reminders)
                        Triple(triggerAt, date, pair.address to items)
                    }
            }
            .filter { (triggerAt, _, _) -> timeFilter(triggerAt) }
            .groupBy({ (triggerAt, date, _) -> triggerAt to date }, { it.third })
            .map { (key, items) -> ScheduledPerPickupTrigger(key.first, key.second, items) }
            .sortedWith(compareBy({ it.triggerAt }, { it.pickupDate }))
    }

    private fun perPickupTriggerTime(pickupDate: LocalDate, config: ReminderConfig): ZonedDateTime {
        val offsetDays = config.daysBefore.coerceIn(0, 7).toLong()
        return pickupDate.minusDays(offsetDays)
            .atTime(config.normalized().perPickupTime)
            .atZone(VIENNA_ZONE)
    }

    /**
     * Finds per-pickup reminders that fell due after [after] and up to [now], including ones whose
     * alarm was late or never fired. Reminders for pickups that are already over are dropped.
     */
    fun findDuePerPickupTriggers(
        after: ZonedDateTime,
        now: ZonedDateTime,
        schedules: List<AddressSchedulePair>
    ): List<ScheduledPerPickupTrigger> {
        return perPickupTriggers(schedules) { it.isAfter(after) && !it.isAfter(now) }
            .filter { trigger ->
                trigger.itemsByAddress.any { (_, items) -> items.any { isStillRelevant(it, now) } }
            }
    }

    /**
     * Builds the weekly summaries that fell due after [after] and up to [now]. Addresses that share
     * the same summary time are combined. Each summary starts on the day after it was due, so the
     * next one takes over without a gap.
     */
    fun findDueWeeklySummaries(
        after: ZonedDateTime,
        now: ZonedDateTime,
        schedules: List<AddressSchedulePair>
    ): List<WeeklySummaryPayload> {
        return schedules
            .mapNotNull { pair ->
                findDueWeeklyTrigger(after, now, pair.address.reminders)?.let { it to pair }
            }
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .map { (dueAt, pairs) ->
                buildWeeklySummaryPayload(dueAt.toLocalDate().plusDays(1), pairs, now)
            }
            .filter { it.entries.isNotEmpty() }
    }

    /** The soonest weekly summary strictly after [now] across all addresses. */
    fun computeNextWeeklyTrigger(
        now: ZonedDateTime,
        schedules: List<AddressSchedulePair>
    ): ZonedDateTime? {
        return schedules
            .mapNotNull { computeNextWeeklyTriggerTime(now, it.address.reminders) }
            .minOrNull()
    }

    /**
     * Finds the latest weekly summary that fell due after [after] and up to [now], if any.
     */
    fun findDueWeeklyTrigger(
        after: ZonedDateTime,
        now: ZonedDateTime,
        config: ReminderConfig
    ): ZonedDateTime? {
        if (!config.isWeeklySummaryActive) return null

        val nowVienna = now.withZoneSameInstant(VIENNA_ZONE)
        val latestDate = nowVienna.toLocalDate()
            .with(TemporalAdjusters.previousOrSame(config.weeklyDayOfWeek))
        val candidate = latestDate.atTime(config.weeklyTime).atZone(VIENNA_ZONE)
        val latest = if (candidate.isAfter(nowVienna)) {
            latestDate.minusWeeks(1).atTime(config.weeklyTime).atZone(VIENNA_ZONE)
        } else {
            candidate
        }
        return latest.takeIf { it.isAfter(after) }
    }

    /** A late reminder is still worth showing until shortly after the bins had to be out. */
    private fun isStillRelevant(occurrence: PickupOccurrence, now: ZonedDateTime): Boolean {
        val readyBy = runCatching { LocalTime.parse(occurrence.readyByTime) }
            .getOrDefault(ReminderConfig.BINS_OUT_BY)
        return occurrence.date.atTime(readyBy)
            .atZone(VIENNA_ZONE)
            .plusHours(LATE_REMINDER_GRACE_HOURS)
            .isAfter(now)
    }

    /**
     * Computes the next weekly summary trigger strictly after [now].
     */
    fun computeNextWeeklyTriggerTime(
        now: ZonedDateTime,
        config: ReminderConfig
    ): ZonedDateTime? {
        if (!config.isWeeklySummaryActive) {
            return null
        }
        return nextDayOfWeekAndTime(
            now = now.withZoneSameInstant(VIENNA_ZONE),
            dayOfWeek = config.weeklyDayOfWeek,
            time = config.weeklyTime
        )
    }

    internal fun nextDayOfWeekAndTime(
        now: ZonedDateTime,
        dayOfWeek: DayOfWeek,
        time: LocalTime
    ): ZonedDateTime {
        val candidateTodayOrNext = now.toLocalDate()
            .with(TemporalAdjusters.nextOrSame(dayOfWeek))
            .atTime(time)
            .atZone(VIENNA_ZONE)

        return if (candidateTodayOrNext.isAfter(now)) {
            candidateTodayOrNext
        } else {
            now.toLocalDate()
                .with(TemporalAdjusters.next(dayOfWeek))
                .atTime(time)
                .atZone(VIENNA_ZONE)
        }
    }

    /**
     * Collects all pickups scheduled in the 7-day window starting on [windowStart] (inclusive)
     * through [windowStart + 6 days]. If [now] is given, pickups that are already over are left out,
     * which matters when a summary is delivered late.
     */
    fun buildWeeklySummaryPayload(
        windowStart: LocalDate,
        schedules: List<AddressSchedulePair>,
        now: ZonedDateTime? = null
    ): WeeklySummaryPayload {
        val windowEnd = windowStart.plusDays(6)
        val lines = mutableListOf<WeeklySummaryLine>()

        var cursor = windowStart
        while (!cursor.isAfter(windowEnd)) {
            for (pair in schedules) {
                val items = pair.schedule.pickupsOnDate(cursor)
                    .filter { now == null || isStillRelevant(it, now) }
                if (items.isNotEmpty()) {
                    lines.add(
                        WeeklySummaryLine(
                            date = cursor,
                            address = pair.address,
                            occurrences = items
                        )
                    )
                }
            }
            cursor = cursor.plusDays(1)
        }

        return WeeklySummaryPayload(
            windowStart = windowStart,
            windowEndInclusive = windowEnd,
            entries = lines
        )
    }

    fun formatPerPickupBody(
        itemsByAddress: List<Pair<SavedAddressConfig, List<PickupOccurrence>>>,
        languageCode: String,
        totalAddressCount: Int
    ): String {
        // With several saved addresses, always say which one is meant
        val showAddress = totalAddressCount > 1
        return itemsByAddress.joinToString("\n") { (address, items) ->
            val categories = items.joinToString(", ") { it.categoryName.resolve(languageCode) }
            if (showAddress) {
                "${address.addressLabel}: $categories"
            } else {
                categories
            }
        }
    }

    /**
     * One-line version of the weekly summary for the closed notification, for example
     * "Mon Residual waste · Wed Paper". The window is seven days long, so weekdays are unambiguous.
     */
    fun formatWeeklyPreview(payload: WeeklySummaryPayload, languageCode: String): String {
        val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag(languageCode))
        return payload.entries
            .groupBy { it.date }
            .map { (date, lines) ->
                val categories = lines
                    .flatMap { it.occurrences }
                    .map { it.categoryName.resolve(languageCode) }
                    .distinct()
                date.format(dayFmt) + " " + categories.joinToString(", ")
            }
            .joinToString(" · ")
    }

    fun formatWeeklyBody(
        payload: WeeklySummaryPayload,
        languageCode: String,
        totalAddressCount: Int
    ): String {
        val locale = Locale.forLanguageTag(languageCode)
        val dayFmt = DateTimeFormatter.ofPattern("EEE, d. MMM", locale)
        val showAddress = totalAddressCount > 1

        return payload.entries.joinToString("\n") { line ->
            val dateStr = line.date.format(dayFmt)
            val cats = line.occurrences.joinToString(", ") { it.categoryName.resolve(languageCode) }
            if (showAddress) {
                "$dateStr (${line.address.addressLabel}): $cats"
            } else {
                "$dateStr: $cats"
            }
        }
    }
}
