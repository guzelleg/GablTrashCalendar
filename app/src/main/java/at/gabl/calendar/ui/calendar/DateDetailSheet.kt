package at.gabl.calendar.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.gabl.calendar.R
import at.gabl.calendar.domain.ResolvedSchedule
import at.gabl.calendar.ui.components.CategoryIconBadge
import at.gabl.calendar.ui.theme.LocalAppLanguageCode
import at.gabl.calendar.ui.theme.LocalAppLocale
import at.gabl.calendar.ui.theme.appString
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDetailSheet(
    date: LocalDate,
    schedule: ResolvedSchedule,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = LocalAppLocale.current
    val langCode = LocalAppLanguageCode.current

    val occurrences = remember(date, schedule) {
        schedule.pickupsOnDate(date)
    }

    val headerText = remember(date, locale, langCode) {
        val pattern = when (langCode) {
            "de", "sk" -> "EEEE, d. MMMM yyyy"
            "hu" -> "yyyy. MMMM d., EEEE"
            else -> "EEEE, MMMM d, yyyy"
        }
        date.format(DateTimeFormatter.ofPattern(pattern, locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    val nextDateFmt = remember(locale, langCode) {
        val pattern = when (langCode) {
            "de", "sk" -> "EEEE, d. MMM yyyy"
            "hu" -> "yyyy. MMM d., EEEE"
            else -> "EEEE, MMM d, yyyy"
        }
        DateTimeFormatter.ofPattern(pattern, locale)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = headerText,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (occurrences.isEmpty()) {
                Text(
                    text = appString(R.string.no_pickups_on_date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
            } else {
                occurrences.forEachIndexed { index, occurrence ->
                    val primaryName = occurrence.categoryName.resolve(langCode)
                    val displayName = if (
                        langCode != "de" &&
                        !occurrence.categoryName.de.equals(primaryName, ignoreCase = true)
                    ) {
                        "$primaryName (${occurrence.categoryName.de})"
                    } else {
                        primaryName
                    }

                    val subtitle = if (occurrence.categoryType == "dropOffOpen") {
                        occurrence.openingHoursText?.resolve(langCode)
                            ?: appString(R.string.drop_off_open)
                    } else {
                        appString(R.string.Scheduled_for_this_day, occurrence.readyByTime)
                    }

                    val nextTwoDates = remember(date, occurrence.categoryId, schedule) {
                        schedule.nextScheduledDates(
                            categoryId = occurrence.categoryId,
                            afterDate = date,
                            limit = 2
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceVariant,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CategoryIconBadge(
                                    categoryId = occurrence.categoryId,
                                    colorHex = occurrence.colorHex,
                                    boxSize = 36.dp,
                                    iconSize = 19.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = colors.outline)
                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = appString(R.string.next_2_scheduled_dates),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            if (nextTwoDates.isEmpty()) {
                                Text(
                                    text = appString(R.string.no_more_dates_in_calendar),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                nextTwoDates.forEach { futureDate ->
                                    val formatted = futureDate.format(nextDateFmt)
                                        .replaceFirstChar {
                                            if (it.isLowerCase()) it.titlecase(locale) else it.toString()
                                        }
                                    Text(
                                        text = "$formatted · $primaryName",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (index < occurrences.lastIndex) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Text(
                    text = appString(R.string.btn_close),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
