package at.gabl.calendar.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.gabl.calendar.R
import at.gabl.calendar.data.model.AddressEntry
import at.gabl.calendar.data.model.Category
import at.gabl.calendar.data.model.CategorySelection
import at.gabl.calendar.data.model.GablCalendar
import at.gabl.calendar.data.model.Group
import at.gabl.calendar.data.model.ServiceOption
import at.gabl.calendar.domain.ScheduleResolver
import at.gabl.calendar.ui.components.AppSwitch
import at.gabl.calendar.ui.components.CategoryIconBadge
import at.gabl.calendar.ui.theme.LocalAppLanguageCode
import at.gabl.calendar.ui.theme.LocalAppLocale
import at.gabl.calendar.ui.theme.appString
import java.time.format.TextStyle

@Composable
fun WasteSetupScreen(
    calendar: GablCalendar,
    address: AddressEntry,
    initialSelections: Map<String, CategorySelection>?,
    isEditingExisting: Boolean,
    onBack: () -> Unit,
    onSave: (Map<String, CategorySelection>) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val langCode = LocalAppLanguageCode.current

    var selections by remember(calendar.id, address.id, initialSelections) {
        mutableStateOf(
            initialSelections ?: ScheduleResolver.buildDefaultSelections(calendar, address)
        )
    }

    val hasAtLeastOneEnabled = selections.values.any { it.enabled }
    val needsRouteAnswer = calendar.categories.any { category ->
        val selection = selections[category.id]
        selection?.enabled == true && ScheduleResolver.needsRouteAnswer(category, address, selection)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = colors.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = appString(R.string.waste_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = appString(R.string.waste_subtitle, address.label),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(
                    items = calendar.categories,
                    key = { it.id }
                ) { category ->
                    val currentSelection = selections[category.id] ?: CategorySelection(
                        enabled = category.type == "pickup"
                    )
                    WasteCategoryCard(
                        category = category,
                        address = address,
                        selection = currentSelection,
                        langCode = langCode,
                        onSelectionChanged = { updated ->
                            selections = selections.toMutableMap().apply {
                                put(category.id, updated)
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onSave(selections) },
                enabled = hasAtLeastOneEnabled && !needsRouteAnswer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(
                    text = appString(
                        if (isEditingExisting) R.string.btn_save_changes else R.string.btn_finish_setup
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WasteCategoryCard(
    category: Category,
    address: AddressEntry,
    selection: CategorySelection,
    langCode: String,
    onSelectionChanged: (CategorySelection) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val activeOptions = remember(category.serviceOptions) {
        category.serviceOptions.filter { it.group != null }
    }
    val noneOption = remember(category.serviceOptions) {
        category.serviceOptions.firstOrNull { it.group == null }
    }

    val currentOption = remember(activeOptions, selection.selectedServiceOptionId) {
        activeOptions.firstOrNull { it.id == selection.selectedServiceOptionId }
            ?: activeOptions.firstOrNull { it.isDefault }
            ?: activeOptions.firstOrNull()
    }

    val title = category.name.resolve(langCode)
    val subtitle = remember(category, address, currentOption, langCode) {
        buildCategorySubtitle(category, address, currentOption, langCode)
    }

    val needsCandidateChoice = selection.enabled &&
        category.selection == "exactlyOne" &&
        currentOption?.group == "@address" &&
        address.groups[category.id] == null

    val locale = LocalAppLocale.current
    val candidateIds = remember(category, address) {
        ScheduleResolver.routeCandidates(category, address)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                CategoryIconBadge(
                    categoryId = category.id,
                    colorHex = category.color
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                AppSwitch(
                    checked = selection.enabled,
                    onCheckedChange = { enabled ->
                        val nextOptionId = if (enabled) {
                            currentOption?.id
                        } else {
                            noneOption?.id ?: selection.selectedServiceOptionId
                        }
                        onSelectionChanged(
                            selection.copy(
                                enabled = enabled,
                                selectedServiceOptionId = nextOptionId
                            )
                        )
                    }
                )
            }

            if (selection.enabled && activeOptions.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeOptions.forEach { option ->
                        val isChosen = option.id == currentOption?.id
                        OptionChip(
                            label = formatCompactOptionLabel(category, address, option, langCode),
                            selected = isChosen,
                            onClick = {
                                onSelectionChanged(
                                    selection.copy(
                                        enabled = true,
                                        selectedServiceOptionId = option.id
                                    )
                                )
                            }
                        )
                    }
                }
            }

            if (needsCandidateChoice && candidateIds.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = appString(R.string.waste_ambiguous_route),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (ScheduleResolver.needsRouteAnswer(category, address, selection)) {
                        colors.error
                    } else {
                        colors.onSurfaceVariant
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    candidateIds.forEach { candId ->
                        val group = category.groups.firstOrNull { it.id == candId }
                        val dayName = group?.collectionDay
                            ?.getDisplayName(TextStyle.FULL, locale)
                            ?.replaceFirstChar { it.titlecase(locale) }
                        OptionChip(
                            label = listOfNotNull(group?.label ?: candId, dayName).joinToString(" · "),
                            selected = candId == selection.selectedCandidateGroupId,
                            onClick = {
                                onSelectionChanged(
                                    selection.copy(
                                        selectedCandidateGroupId = candId,
                                        isRouteUnknown = false
                                    )
                                )
                            }
                        )
                    }
                    OptionChip(
                        label = appString(R.string.waste_route_unknown),
                        selected = selection.isRouteUnknown,
                        onClick = {
                            onSelectionChanged(
                                selection.copy(
                                    selectedCandidateGroupId = null,
                                    isRouteUnknown = true
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) colors.primary else colors.outline
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

private fun buildCategorySubtitle(
    category: Category,
    address: AddressEntry,
    currentOption: ServiceOption?,
    langCode: String
): String? {
    val resolvedName = category.name.resolve(langCode)
    val bilingualPart = if (langCode != "de" && !category.name.de.equals(resolvedName, ignoreCase = true)) {
        "(${category.name.de})"
    } else {
        null
    }

    val groupForInterval = when (val grp = currentOption?.group) {
        "@address" -> address.groups[category.id]?.let { gid ->
            category.groups.firstOrNull { it.id == gid }
        } ?: category.groups.firstOrNull()
        null -> category.groups.firstOrNull()
        else -> category.groups.firstOrNull { it.id == grp }
    }

    val notePart = groupForInterval?.intervalNote?.resolve(langCode)
        ?: category.openingHoursText?.resolve(langCode)

    return listOfNotNull(bilingualPart, notePart).joinToString(" · ").ifBlank { null }
}

private fun formatCompactOptionLabel(
    category: Category,
    address: AddressEntry,
    option: ServiceOption,
    langCode: String
): String {
    val targetGroup = if (option.group == "@address") {
        val gid = address.groups[category.id]
        category.groups.firstOrNull { it.id == gid }
    } else {
        category.groups.firstOrNull { it.id == option.group }
    }

    if (category.id == "PLASTIC") {
        val weeks = inferIntervalWeeks(option, targetGroup)
        val base = option.label.resolve(langCode)
        return if (weeks != null) {
            val suffix = formatShortWeeksSuffix(weeks, langCode)
            "$base ($suffix)"
        } else {
            base
        }
    }

    val weeks = inferIntervalWeeks(option, targetGroup)
    if (weeks != null) {
        return formatWeeksInterval(weeks, langCode)
    }

    return option.label.resolve(langCode)
}

private fun inferIntervalWeeks(option: ServiceOption, targetGroup: Group?): Int? {
    targetGroup?.intervalWeeks?.let { return it }
    val groupId = targetGroup?.id.orEmpty()
    val deLabel = option.label.de
    return when {
        groupId.startsWith("P8") || deLabel.contains("8-wöchentlich") -> 8
        groupId.startsWith("P4") || deLabel.contains("4-wöchentlich") -> 4
        groupId.startsWith("P2") || deLabel.contains("2-wöchentlich") || deLabel.contains("14-tägig") -> 2
        else -> null
    }
}

private fun formatShortWeeksSuffix(weeks: Int, langCode: String): String {
    return when (langCode) {
        "de" -> "$weeks Wo."
        "sk" -> "$weeks týž."
        "hu" -> "$weeks hét"
        else -> "${weeks}w"
    }
}

private fun formatWeeksInterval(weeks: Int, langCode: String): String {
    return when (langCode) {
        "de" -> "$weeks Wochen"
        "sk" -> when (weeks) {
            1 -> "1 týždeň"
            in 2..4 -> "$weeks týždne"
            else -> "$weeks týždňov"
        }
        "hu" -> "$weeks hetente"
        else -> "$weeks weeks"
    }
}
