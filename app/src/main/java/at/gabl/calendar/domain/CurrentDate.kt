package at.gabl.calendar.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

/**
 * Emits the current date, then again whenever it changes. Polls instead of sleeping until midnight,
 * so a manual clock change is picked up as well.
 */
fun currentDateFlow(
    pollIntervalMillis: Long = 60_000L,
    currentDate: () -> LocalDate
): Flow<LocalDate> = flow {
    while (true) {
        emit(currentDate())
        delay(pollIntervalMillis)
    }
}.distinctUntilChanged()
