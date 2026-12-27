package at.gabl.calendar

import at.gabl.calendar.data.model.CategorySelection
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.domain.ScheduleResolver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ScheduleResolverTest {

    private val repository = TestAssetLoader.createRepository()

    @Test
    fun `switching Paper frequency from 8 weeks to 2 weeks increases scheduled pickups`() = runTest {
        val (cal, addr) = repository.getReferenceCalendarAndAddress(
            municipalityId = "bruck-an-der-leitha",
            addressId = "alte-wiener-strasse",
            preferredYear = 2026
        )!!

        val defaultSelections = ScheduleResolver.buildDefaultSelections(cal, addr)
        val configStandard = SavedAddressConfig(
            id = "1",
            municipalityId = cal.municipalityId,
            municipalityName = cal.municipality,
            addressId = addr.id,
            addressLabel = addr.label,
            locality = addr.locality,
            categorySelections = defaultSelections
        )

        val configP2 = configStandard.copy(
            categorySelections = defaultSelections + (
                "P" to CategorySelection(enabled = true, selectedServiceOptionId = "P2")
            )
        )

        val scheduleStandard = repository.resolveSchedule(configStandard)
        val scheduleP2 = repository.resolveSchedule(configP2)

        val p8Dates2026 = scheduleStandard.occurrences.filter { it.categoryId == "P" && it.date.year == 2026 }
        val p2Dates2026 = scheduleP2.occurrences.filter { it.categoryId == "P" && it.date.year == 2026 }

        assertTrue("Expected P2 (every 2w) to have many more pickups than P8 (every 8w)", p2Dates2026.size > p8Dates2026.size * 2)
    }

    @Test
    fun `nextScheduledDates seamlessly rolls over from December 2026 into January 2027`() = runTest {
        val (cal, addr) = repository.getReferenceCalendarAndAddress(
            municipalityId = "bruck-an-der-leitha",
            addressId = "alte-wiener-strasse",
            preferredYear = 2026
        )!!

        val config = SavedAddressConfig(
            id = "1",
            municipalityId = cal.municipalityId,
            municipalityName = cal.municipality,
            addressId = addr.id,
            addressLabel = addr.label,
            locality = addr.locality,
            categorySelections = ScheduleResolver.buildDefaultSelections(cal, addr)
        )

        val schedule = repository.resolveSchedule(config)
        val lastRm2026 = schedule.occurrences
            .last { it.categoryId == "RM" && it.date.year == 2026 }
            .date

        val nextTwo = schedule.nextScheduledDates("RM", afterDate = lastRm2026, limit = 2)
        assertEquals(2, nextTwo.size)
        assertEquals(2027, nextTwo[0].year)
        assertEquals(2027, nextTwo[1].year)
        assertTrue(nextTwo[1].isAfter(nextTwo[0]))
    }

    @Test
    fun `resolves Hainburg ambiguous street candidates cleanly`() = runTest {
        val dataset = repository.getDataset()
        val hainburg2026 = dataset.calendars.first { it.id == "hainburg-an-der-donau-2026" }
        val ambiguousAddr = hainburg2026.addresses.first { it.candidates.isNotEmpty() }
        val catWithCandidates = ambiguousAddr.candidates.keys.first()
        val candidateOptions = ambiguousAddr.candidates.getValue(catWithCandidates)
        assertTrue(candidateOptions.size >= 2)

        val baseSelections = ScheduleResolver.buildDefaultSelections(hainburg2026, ambiguousAddr)

        val configCandA = SavedAddressConfig(
            id = "ha-1",
            municipalityId = hainburg2026.municipalityId,
            municipalityName = hainburg2026.municipality,
            addressId = ambiguousAddr.id,
            addressLabel = ambiguousAddr.label,
            locality = ambiguousAddr.locality,
            categorySelections = baseSelections + (
                catWithCandidates to CategorySelection(
                    enabled = true,
                    selectedServiceOptionId = baseSelections[catWithCandidates]?.selectedServiceOptionId,
                    selectedCandidateGroupId = candidateOptions[0]
                )
            )
        )

        val configCandB = configCandA.copy(
            categorySelections = baseSelections + (
                catWithCandidates to CategorySelection(
                    enabled = true,
                    selectedServiceOptionId = baseSelections[catWithCandidates]?.selectedServiceOptionId,
                    selectedCandidateGroupId = candidateOptions[1]
                )
            )
        )

        val datesA = repository.resolveSchedule(configCandA)
            .occurrences.filter { it.categoryId == catWithCandidates }.map { it.date }
        val datesB = repository.resolveSchedule(configCandB)
            .occurrences.filter { it.categoryId == catWithCandidates }.map { it.date }

        assertTrue(datesA.isNotEmpty())
        assertTrue(datesB.isNotEmpty())
        assertNotEquals(datesA, datesB)
    }

    @Test
    fun `toggling WSZ off and on excludes or includes recycling centre dates`() = runTest {
        val (cal, addr) = repository.getReferenceCalendarAndAddress(
            municipalityId = "au-am-leithaberge",
            addressId = "au-am-leithaberge",
            preferredYear = 2026
        )!!

        val defaultSelections = ScheduleResolver.buildDefaultSelections(cal, addr)
        assertFalse("WSZ should default to disabled", defaultSelections["WSZ"]?.enabled == true)

        val configDefault = SavedAddressConfig(
            id = "au",
            municipalityId = cal.municipalityId,
            municipalityName = cal.municipality,
            addressId = addr.id,
            addressLabel = addr.label,
            locality = addr.locality,
            categorySelections = defaultSelections
        )
        val scheduleWithoutWsz = repository.resolveSchedule(configDefault)
        assertTrue(scheduleWithoutWsz.occurrences.none { it.categoryId == "WSZ" })

        val configWithWsz = configDefault.copy(
            categorySelections = defaultSelections + ("WSZ" to CategorySelection(enabled = true))
        )
        val scheduleWithWsz = repository.resolveSchedule(configWithWsz)
        assertTrue(scheduleWithWsz.occurrences.any { it.categoryId == "WSZ" && it.date >= LocalDate.of(2026, 1, 1) })
    }

    @Test
    fun `Hainburg streets without an assigned route need a choice instead of a guess`() = runTest {
        val hainburg = repository.getDataset().calendars.first { it.id == "hainburg-an-der-donau-2026" }
        val rm = hainburg.categories.first { it.id == "RM" }
        val unassigned = hainburg.addresses.filter { it.groups["RM"] == null }
        assertEquals(8, unassigned.size)

        for (addr in unassigned) {
            val selections = ScheduleResolver.buildDefaultSelections(hainburg, addr)
            assertNull("Route must not be preselected for ${addr.label}", selections.getValue("RM").selectedCandidateGroupId)
            assertTrue(ScheduleResolver.isRouteMissing(rm, addr, selections["RM"]))

            val config = SavedAddressConfig(
                id = addr.id,
                municipalityId = hainburg.municipalityId,
                municipalityName = hainburg.municipality,
                addressId = addr.id,
                addressLabel = addr.label,
                locality = addr.locality,
                categorySelections = selections
            )
            val unresolved = repository.resolveSchedule(config)
            assertTrue(unresolved.occurrences.none { it.categoryId == "RM" })
            assertEquals(listOf("RM"), unresolved.categoriesMissingRoute.map { it.id })

            val route = ScheduleResolver.routeCandidates(rm, addr).last()
            val chosen = selections.getValue("RM").copy(selectedCandidateGroupId = route)
            val resolved = repository.resolveSchedule(config.copy(categorySelections = selections + ("RM" to chosen)))
            assertTrue(resolved.categoriesMissingRoute.isEmpty())
            assertEquals(setOf(route), resolved.occurrences.filter { it.categoryId == "RM" }.map { it.groupId }.toSet())
        }
    }

    @Test
    fun `every other address resolves without asking for a route`() = runTest {
        for (cal in repository.getDataset().calendars) {
            for (addr in cal.addresses) {
                val selections = ScheduleResolver.buildDefaultSelections(cal, addr)
                val missing = cal.categories.filter {
                    selections.getValue(it.id).enabled && ScheduleResolver.isRouteMissing(it, addr, selections[it.id])
                }
                val expected = cal.municipalityId == "hainburg-an-der-donau" && addr.groups["RM"] == null
                assertEquals("${cal.id}/${addr.id}", if (expected) listOf("RM") else emptyList<String>(), missing.map { it.id })
            }
        }
    }

    @Test
    fun `answering that the route is unknown allows saving but keeps the notice`() = runTest {
        val hainburg = repository.getDataset().calendars.first { it.id == "hainburg-an-der-donau-2027" }
        val rm = hainburg.categories.first { it.id == "RM" }
        val addr = hainburg.addresses.first { it.label == "Am Stein" }
        val unanswered = ScheduleResolver.buildDefaultSelections(hainburg, addr).getValue("RM")
        assertTrue(ScheduleResolver.needsRouteAnswer(rm, addr, unanswered))

        val unknown = unanswered.copy(isRouteUnknown = true)
        assertFalse(ScheduleResolver.needsRouteAnswer(rm, addr, unknown))
        assertTrue(ScheduleResolver.isRouteMissing(rm, addr, unknown))

        val chosen = unanswered.copy(selectedCandidateGroupId = "RM_C")
        assertFalse(ScheduleResolver.needsRouteAnswer(rm, addr, chosen))
        assertFalse(ScheduleResolver.isRouteMissing(rm, addr, chosen))
    }

    @Test
    fun `every weekday code in the dataset maps to a collection day`() = runTest {
        val groups = repository.getDataset().calendars.flatMap { it.categories }.flatMap { it.groups }
        for (group in groups) {
            assertEquals(group.id, group.nominalWeekday == null, group.collectionDay == null)
        }
        val hainburgRoutes = repository.getDataset().calendars
            .first { it.id == "hainburg-an-der-donau-2027" }
            .categories.first { it.id == "RM" }.groups.associate { it.id to it.collectionDay }
        assertEquals(DayOfWeek.MONDAY, hainburgRoutes["RM_A"])
        assertEquals(DayOfWeek.WEDNESDAY, hainburgRoutes["RM_B"])
        assertEquals(DayOfWeek.THURSDAY, hainburgRoutes["RM_C"])
        assertEquals(DayOfWeek.FRIDAY, hainburgRoutes["RM_D"])
    }
}
