package at.gabl.calendar.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.gabl.calendar.R
import at.gabl.calendar.data.model.AppLanguage
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.domain.PickupOccurrence
import at.gabl.calendar.domain.ResolvedCategoryLegend
import at.gabl.calendar.domain.ResolvedSchedule
import at.gabl.calendar.ui.components.CategoryIconBadge
import at.gabl.calendar.ui.components.LanguageDropdownButton
import at.gabl.calendar.ui.components.WasteIcons
import at.gabl.calendar.ui.theme.LocalAppLanguageCode
import at.gabl.calendar.ui.theme.LocalAppLocale
import at.gabl.calendar.ui.theme.appString
import at.gabl.calendar.ui.theme.categoryAccentColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    savedAddresses: List<SavedAddressConfig>,
    activeAddress: SavedAddressConfig,
    schedule: ResolvedSchedule,
    today: LocalDate,
    onSelectAddress: (String) -> Unit,
    onAddAddressClick: () -> Unit,
    onChooseRoute: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val langCode = LocalAppLanguageCode.current
    val locale = LocalAppLocale.current

    var currentYear by rememberSaveable {
        val initialYm = YearMonth.from(today)
        val clamped = when {
            initialYm.isBefore(schedule.minYearMonth) -> schedule.minYearMonth
            initialYm.isAfter(schedule.maxYearMonth) -> schedule.maxYearMonth
            else -> initialYm
        }
        mutableStateOf(clamped.year)
    }
    var currentMonth by rememberSaveable {
        val initialYm = YearMonth.from(today)
        val clamped = when {
            initialYm.isBefore(schedule.minYearMonth) -> schedule.minYearMonth
            initialYm.isAfter(schedule.maxYearMonth) -> schedule.maxYearMonth
            else -> initialYm
        }
        mutableStateOf(clamped.monthValue)
    }

    LaunchedEffect(schedule.minYearMonth, schedule.maxYearMonth) {
        val ym = YearMonth.of(currentYear, currentMonth)
        when {
            ym.isBefore(schedule.minYearMonth) -> {
                currentYear = schedule.minYearMonth.year
                currentMonth = schedule.minYearMonth.monthValue
            }
            ym.isAfter(schedule.maxYearMonth) -> {
                currentYear = schedule.maxYearMonth.year
                currentMonth = schedule.maxYearMonth.monthValue
            }
        }
    }

    val displayedYearMonth = YearMonth.of(currentYear, currentMonth)
    val monthPickups = remember(schedule, displayedYearMonth) {
        schedule.pickupsForMonth(displayedYearMonth)
    }

    var selectedDateForSheet by remember { mutableStateOf<LocalDate?>(null) }
    var addressDropdownExpanded by remember { mutableStateOf(false) }

    val nextPickup = remember(schedule, today) {
        schedule.nextPickupFrom(today)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = appString(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
                // Long names wrap instead of pushing the language button off the screen
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )

            LanguageDropdownButton(onSetLanguage = onSetLanguage)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { addressDropdownExpanded = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = activeAddress.compactDisplayName(),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                val regionLabel = appString(R.string.region_bruck)
                DropdownMenu(
                    expanded = addressDropdownExpanded,
                    onDismissRequest = { addressDropdownExpanded = false }
                ) {
                    savedAddresses.forEach { addr ->
                        val isCurrent = addr.id == activeAddress.id
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = addr.addressLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = if (isCurrent) colors.primary else colors.onSurface,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    )
                                    Text(
                                        text = addr.displaySubtitle(regionLabel),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            },
                            trailingIcon = {
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = {
                                addressDropdownExpanded = false
                                onSelectAddress(addr.id)
                            }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                IconButton(
                    onClick = onAddAddressClick,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = appString(R.string.btn_add_address),
                        tint = colors.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (schedule.categoriesMissingRoute.isNotEmpty()) {
            MissingRouteCard(
                categories = schedule.categoriesMissingRoute,
                langCode = langCode,
                onClick = onChooseRoute
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        MonthCalendarCard(
            yearMonth = displayedYearMonth,
            minYearMonth = schedule.minYearMonth,
            maxYearMonth = schedule.maxYearMonth,
            today = today,
            selectedDate = selectedDateForSheet,
            pickupsByDate = monthPickups,
            onPreviousMonth = {
                val prev = displayedYearMonth.minusMonths(1)
                if (!prev.isBefore(schedule.minYearMonth)) {
                    currentYear = prev.year
                    currentMonth = prev.monthValue
                }
            },
            onNextMonth = {
                val next = displayedYearMonth.plusMonths(1)
                if (!next.isAfter(schedule.maxYearMonth)) {
                    currentYear = next.year
                    currentMonth = next.monthValue
                }
            },
            onJumpToToday = {
                val todayYm = YearMonth.from(today)
                currentYear = todayYm.year
                currentMonth = todayYm.monthValue
            },
            onDateClick = { clickedDate ->
                selectedDateForSheet = clickedDate
            }
        )

        if (schedule.activeCategories.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                schedule.activeCategories.forEach { cat ->
                    LegendItem(category = cat, langCode = langCode)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        NextPickupCard(
            today = today,
            nextPickup = nextPickup,
            langCode = langCode,
            locale = locale,
            onClick = {
                nextPickup?.first?.let { date ->
                    currentYear = date.year
                    currentMonth = date.monthValue
                    selectedDateForSheet = date
                }
            }
        )
    }

    selectedDateForSheet?.let { sheetDate ->
        DateDetailSheet(
            date = sheetDate,
            schedule = schedule,
            onDismiss = { selectedDateForSheet = null }
        )
    }
}

@Composable
private fun MissingRouteCard(
    categories: List<ResolvedCategoryLegend>,
    langCode: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = appString(
                R.string.route_missing_notice,
                categories.joinToString(", ") { it.name.resolve(langCode) }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onErrorContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun LegendItem(
    category: ResolvedCategoryLegend,
    langCode: String
) {
    val accent = categoryAccentColor(category.colorHex, category.id)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = WasteIcons.forCategory(category.id),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = category.name.resolve(langCode),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NextPickupCard(
    today: LocalDate,
    nextPickup: Pair<LocalDate, List<PickupOccurrence>>?,
    langCode: String,
    locale: java.util.Locale,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = nextPickup != null, onClick = onClick)
    ) {
        if (nextPickup == null) {
            Text(
                text = appString(R.string.no_upcoming_pickups),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            val (date, items) = nextPickup
            val firstItem = items.first()
            val wasteNames = items.joinToString(", ") { it.categoryName.resolve(langCode) }
            val shortPattern = when (langCode) {
                "de", "sk" -> "d. MMM"
                "hu" -> "MMM d."
                else -> "MMM d"
            }
            val fullShortPattern = when (langCode) {
                "de", "sk" -> "EEE, d. MMM"
                "hu" -> "MMM d., EEE"
                else -> "EEE, MMM d"
            }
            val shortDate = date.format(DateTimeFormatter.ofPattern(shortPattern, locale))

            val summaryLine = when (date) {
                today -> appString(R.string.next_pickup_today, shortDate, wasteNames)
                today.plusDays(1) -> appString(R.string.next_pickup_tomorrow, shortDate, wasteNames)
                else -> {
                    val fullShort = date.format(DateTimeFormatter.ofPattern(fullShortPattern, locale))
                    appString(R.string.next_pickup_date, fullShort, wasteNames)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconBadge(
                    categoryId = firstItem.categoryId,
                    colorHex = firstItem.colorHex,
                    boxSize = 40.dp,
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appString(R.string.next_pickup_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
