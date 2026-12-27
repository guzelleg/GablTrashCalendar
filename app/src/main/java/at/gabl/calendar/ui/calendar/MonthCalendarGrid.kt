package at.gabl.calendar.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.gabl.calendar.R
import at.gabl.calendar.domain.PickupOccurrence
import at.gabl.calendar.ui.components.WasteIcons
import at.gabl.calendar.ui.theme.LocalAppLocale
import at.gabl.calendar.ui.theme.appString
import at.gabl.calendar.ui.theme.categoryAccentColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun MonthCalendarCard(
    yearMonth: YearMonth,
    minYearMonth: YearMonth,
    maxYearMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate?,
    pickupsByDate: Map<LocalDate, List<PickupOccurrence>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onDateClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalAppLocale.current
    val canGoPrev = yearMonth.isAfter(minYearMonth)
    val canGoNext = yearMonth.isBefore(maxYearMonth)

    val monthTitle = remember(yearMonth, locale) {
        val raw = yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    val weekdayHeaders = remember(locale) {
        listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY
        ).map { dow ->
            dow.getDisplayName(TextStyle.NARROW, locale)
        }
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(yearMonth, canGoPrev, canGoNext) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onDragEnd = {
                        if (dragAccumulator > 90f && canGoPrev) {
                            onPreviousMonth()
                        } else if (dragAccumulator < -90f && canGoNext) {
                            onNextMonth()
                        }
                        dragAccumulator = 0f
                    }
                ) { _, dragAmount ->
                    dragAccumulator += dragAmount
                }
            },
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            val todayYm = YearMonth.from(today)
            // Title on the left, controls on the right: nothing moves when "Today" comes and goes
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )

                if (yearMonth != todayYm && !todayYm.isBefore(minYearMonth) && !todayYm.isAfter(maxYearMonth)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.primaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .clickable(onClick = onJumpToToday)
                    ) {
                        Text(
                            text = appString(R.string.btn_today),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onPreviousMonth,
                    enabled = canGoPrev,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = if (canGoPrev) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNext,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (canGoNext) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val firstOfMonth = yearMonth.atDay(1)
            val leadingEmptyCells = firstOfMonth.dayOfWeek.value - 1
            val daysInMonth = yearMonth.lengthOfMonth()
            val totalCells = leadingEmptyCells + daysInMonth
            val rows = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber = cellIndex - leadingEmptyCells + 1
                            if (dayNumber in 1..daysInMonth) {
                                val date = yearMonth.atDay(dayNumber)
                                val occurrences = pickupsByDate[date].orEmpty()
                                DayCell(
                                    date = date,
                                    isToday = date == today,
                                    isSelected = date == selectedDate,
                                    occurrences = occurrences,
                                    onClick = { onDateClick(date) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.88f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    occurrences: List<PickupOccurrence>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .aspectRatio(0.84f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .then(
                    when {
                        isSelected -> Modifier
                            .clip(CircleShape)
                            .border(1.8.dp, colors.primary, CircleShape)
                            .background(colors.primaryContainer.copy(alpha = 0.65f))
                        isToday -> Modifier
                            .clip(CircleShape)
                            .background(colors.primary)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = when {
                        isToday || isSelected || occurrences.isNotEmpty() -> FontWeight.SemiBold
                        else -> FontWeight.Normal
                    },
                    fontSize = 14.sp
                ),
                color = when {
                    isToday && !isSelected -> colors.onPrimary
                    isSelected -> colors.onPrimaryContainer
                    occurrences.isNotEmpty() -> colors.onSurface
                    else -> colors.onSurfaceVariant
                }
            )
        }

        if (occurrences.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val visible = occurrences.take(3)
                visible.forEach { item ->
                    val tint = categoryAccentColor(item.colorHex, item.categoryId)
                    Icon(
                        imageVector = WasteIcons.forCategory(item.categoryId),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(11.dp)
                    )
                }
                if (occurrences.size > 3) {
                    Text(
                        text = "+",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
