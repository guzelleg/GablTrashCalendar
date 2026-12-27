package at.gabl.calendar.domain

import at.gabl.calendar.data.model.AddressEntry
import at.gabl.calendar.data.model.Category
import at.gabl.calendar.data.model.CategorySelection
import at.gabl.calendar.data.model.GablCalendar
import at.gabl.calendar.data.model.I18nText
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.data.model.ServiceOption
import java.time.LocalDate
import java.time.YearMonth

data class PickupOccurrence(
    val date: LocalDate,
    val categoryId: String,
    val categoryName: I18nText,
    val colorHex: String,
    val categoryType: String, // "pickup" or "dropOffOpen"
    val groupId: String,
    val groupLabel: String,
    val readyByTime: String,
    val openingHoursText: I18nText?
)

data class ResolvedCategoryLegend(
    val id: String,
    val name: I18nText,
    val colorHex: String,
    val type: String
)

data class ResolvedSchedule(
    val occurrences: List<PickupOccurrence>,
    val occurrencesByDate: Map<LocalDate, List<PickupOccurrence>>,
    val activeCategories: List<ResolvedCategoryLegend>,
    val minYearMonth: YearMonth,
    val maxYearMonth: YearMonth,
    /** Enabled categories left out of the schedule because the user has not picked a route yet. */
    val categoriesMissingRoute: List<ResolvedCategoryLegend> = emptyList()
) {
    fun pickupsForMonth(yearMonth: YearMonth): Map<LocalDate, List<PickupOccurrence>> {
        return occurrencesByDate.filterKeys { YearMonth.from(it) == yearMonth }
    }

    fun pickupsOnDate(date: LocalDate): List<PickupOccurrence> {
        return occurrencesByDate[date].orEmpty()
    }

    fun nextPickupFrom(fromDate: LocalDate): Pair<LocalDate, List<PickupOccurrence>>? {
        val nextDate = occurrencesByDate.keys
            .filter { !it.isBefore(fromDate) }
            .minOrNull() ?: return null
        return nextDate to occurrencesByDate[nextDate].orEmpty()
    }

    fun nextScheduledDates(
        categoryId: String,
        afterDate: LocalDate,
        limit: Int = 2
    ): List<LocalDate> {
        return occurrences
            .asSequence()
            .filter { it.categoryId == categoryId && it.date.isAfter(afterDate) }
            .map { it.date }
            .distinct()
            .take(limit)
            .toList()
    }
}

object ScheduleResolver {

    private val CATEGORY_DISPLAY_ORDER = listOf("RM", "BIO", "P", "PLASTIC", "CH", "WSZ")

    private fun categorySortRank(categoryId: String): Int {
        val idx = CATEGORY_DISPLAY_ORDER.indexOf(categoryId)
        return if (idx >= 0) idx else Int.MAX_VALUE
    }

    fun defaultCategoryColor(categoryId: String): String {
        return when (categoryId) {
            "RM" -> "#4A5568"
            "BIO" -> "#965658"
            "P" -> "#EE3235"
            "PLASTIC" -> "#EAB308"
            "CH" -> "#39B65D"
            "WSZ" -> "#EC4899"
            else -> "#2E5A36"
        }
    }

    /**
     * Builds initial category selections when a user picks an address for the first time.
     * Pickup bins (RM, BIO, P, PLASTIC, CH) default to enabled with their default service option;
     * drop-off centre opening days (WSZ) default to disabled so the calendar stays uncluttered
     * unless opted in.
     */
    fun buildDefaultSelections(
        calendar: GablCalendar,
        address: AddressEntry
    ): Map<String, CategorySelection> {
        val map = LinkedHashMap<String, CategorySelection>()

        for (category in calendar.categories) {
            if (category.selection == "exactlyOne") {
                val defaultOption = category.serviceOptions.firstOrNull { it.isDefault }
                    ?: category.serviceOptions.firstOrNull { it.group != null }
                val candidateFallback = if (address.groups[category.id] == null) {
                    // Null when the route is ambiguous: the user has to choose it
                    unambiguousRoute(category, address)
                } else {
                    null
                }
                map[category.id] = CategorySelection(
                    enabled = defaultOption?.group != null,
                    selectedServiceOptionId = defaultOption?.id,
                    selectedCandidateGroupId = candidateFallback
                )
            } else {
                // selection == "all" (e.g. CH, WSZ)
                val enabledByDefault = category.type == "pickup"
                map[category.id] = CategorySelection(
                    enabled = enabledByDefault
                )
            }
        }

        return map
    }

    /**
     * Resolves the full multi-year pickup timeline across all calendars (e.g., 2026 & 2027)
     * available for the address's municipality.
     */
    fun resolveSchedule(
        calendarsForMunicipality: List<GablCalendar>,
        config: SavedAddressConfig
    ): ResolvedSchedule {
        if (calendarsForMunicipality.isEmpty()) {
            val nowYm = YearMonth.now()
            return ResolvedSchedule(
                occurrences = emptyList(),
                occurrencesByDate = emptyMap(),
                activeCategories = emptyList(),
                minYearMonth = nowYm,
                maxYearMonth = nowYm
            )
        }

        val sortedCalendars = calendarsForMunicipality.sortedBy { it.year }
        val allOccurrences = mutableListOf<PickupOccurrence>()
        val activeLegendMap = LinkedHashMap<String, ResolvedCategoryLegend>()
        val missingRouteMap = LinkedHashMap<String, ResolvedCategoryLegend>()

        for (calendar in sortedCalendars) {
            val address = calendar.addresses.firstOrNull { it.id == config.addressId }
                ?: calendar.addresses.firstOrNull { it.label.equals(config.addressLabel, ignoreCase = true) }
                ?: calendar.addresses.singleOrNull()

            // Map active groupId -> (Category, Group)
            val activeGroupLookup = LinkedHashMap<String, Pair<Category, String>>()

            for (category in calendar.categories.sortedBy { categorySortRank(it.id) }) {
                val selection = config.categorySelections[category.id]
                val isEnabled = selection?.enabled ?: (category.type == "pickup")
                if (!isEnabled) continue

                val legend = ResolvedCategoryLegend(
                    id = category.id,
                    name = category.name,
                    colorHex = category.color ?: defaultCategoryColor(category.id),
                    type = category.type
                )
                if (isRouteMissing(category, address, selection)) {
                    missingRouteMap.putIfAbsent(category.id, legend)
                }

                val resolvedGroupIds = resolveCategoryGroups(category, address, selection)
                if (resolvedGroupIds.isNotEmpty()) {
                    activeLegendMap.putIfAbsent(category.id, legend)
                    for (gid in resolvedGroupIds) {
                        val groupLabel = category.groups.firstOrNull { it.id == gid }?.label ?: gid
                        activeGroupLookup[gid] = category to groupLabel
                    }
                }
            }

            if (activeGroupLookup.isEmpty()) continue

            for (event in calendar.events) {
                val parsedDate = runCatching { LocalDate.parse(event.date) }.getOrNull() ?: continue
                // Preserve category order and avoid duplicate category entries on the same day
                val seenCategoriesOnDay = HashSet<String>()
                for (groupId in event.groups) {
                    val match = activeGroupLookup[groupId] ?: continue
                    val (category, groupLabel) = match
                    if (seenCategoriesOnDay.add(category.id)) {
                        allOccurrences.add(
                            PickupOccurrence(
                                date = parsedDate,
                                categoryId = category.id,
                                categoryName = category.name,
                                colorHex = category.color ?: defaultCategoryColor(category.id),
                                categoryType = category.type,
                                groupId = groupId,
                                groupLabel = groupLabel,
                                readyByTime = calendar.general.readyByTime,
                                openingHoursText = category.openingHoursText
                            )
                        )
                    }
                }
            }
        }

        val sortedOccurrences = allOccurrences.sortedWith(
            compareBy<PickupOccurrence> { it.date }
                .thenBy { categorySortRank(it.categoryId) }
        )

        val byDate = sortedOccurrences.groupBy { it.date }
        val minYear = sortedCalendars.minOf { it.year }
        val maxYear = sortedCalendars.maxOf { it.year }

        return ResolvedSchedule(
            occurrences = sortedOccurrences,
            occurrencesByDate = byDate,
            activeCategories = activeLegendMap.values.sortedBy { categorySortRank(it.id) },
            minYearMonth = YearMonth.of(minYear, 1),
            maxYearMonth = YearMonth.of(maxYear, 12),
            categoriesMissingRoute = missingRouteMap.values.toList()
        )
    }

    /** Routes the user can pick from when the dataset does not assign one to the address. */
    fun routeCandidates(category: Category, address: AddressEntry?): List<String> {
        return address?.candidates?.get(category.id)?.takeIf { it.isNotEmpty() }
            ?: category.groups.filter { it.assignment != "container" }.map { it.id }
    }

    /** True when this category follows the address's route, but that route is still unknown. */
    fun isRouteMissing(
        category: Category,
        address: AddressEntry?,
        selection: CategorySelection?
    ): Boolean {
        return category.selection == "exactlyOne" &&
            chosenServiceOption(category, selection)?.group == "@address" &&
            resolveCategoryGroups(category, address, selection).isEmpty()
    }

    /** True while the user still has to pick a route, or say that they do not know it. */
    fun needsRouteAnswer(
        category: Category,
        address: AddressEntry?,
        selection: CategorySelection?
    ): Boolean {
        return selection?.isRouteUnknown != true && isRouteMissing(category, address, selection)
    }

    private fun unambiguousRoute(category: Category, address: AddressEntry?): String? {
        routeCandidates(category, address).singleOrNull()?.let { return it }
        val hasCandidates = !address?.candidates?.get(category.id).isNullOrEmpty()
        return if (hasCandidates) null else category.groups.firstOrNull { it.isDefault == true }?.id
    }

    private fun chosenServiceOption(
        category: Category,
        selection: CategorySelection?
    ): ServiceOption? {
        return selection?.selectedServiceOptionId?.let { optId ->
            category.serviceOptions.firstOrNull { it.id == optId }
        } ?: category.serviceOptions.firstOrNull { it.isDefault }
            ?: category.serviceOptions.firstOrNull { it.group != null }
    }

    internal fun resolveCategoryGroups(
        category: Category,
        address: AddressEntry?,
        selection: CategorySelection?
    ): List<String> {
        if (category.selection == "all") {
            return category.groups.map { it.id }
        }

        // selection == "exactlyOne"
        val optionGroup = chosenServiceOption(category, selection)?.group ?: return emptyList()

        if (optionGroup != "@address") {
            // Verify group exists in this year's calendar
            return if (category.groups.any { it.id == optionGroup }) {
                listOf(optionGroup)
            } else {
                emptyList()
            }
        }

        // "@address": look up from address.groups, or use the route the user selected.
        // Never guess between several routes: a wrong route means a missed pickup.
        val addressAssigned = address?.groups?.get(category.id)
        if (!addressAssigned.isNullOrBlank()) {
            return listOf(addressAssigned)
        }

        val candidate = selection?.selectedCandidateGroupId
            ?.takeIf { cand -> category.groups.any { it.id == cand } }
            ?: unambiguousRoute(category, address)

        return listOfNotNull(candidate)
    }
}
