package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.DailyStreak
import com.clevercorner.relic.ui.common.ChevronLeftGlyph
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.CircleIconButtonSize
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.currentLocale
import com.clevercorner.relic.ui.theme.RelicTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * The player's digs by date: a month at a time, from the day they joined to
 * today, with every finished day lit gold and the streak above it.
 */
@Composable
fun DailyCalendarScreen(
    viewModel: DailyCalendarViewModel,
    artwork: ArtImageCache,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().background(RelicTheme.colors.background)) {
        ScreenHeader(title = stringResource(R.string.daily_calendar), onBack = onBack)
        val calendar = state ?: return@Column
        CalendarBody(calendar, artwork)
    }
}

@Composable
private fun CalendarBody(calendar: CalendarState, artwork: ArtImageCache) {
    val colors = RelicTheme.colors
    // Saved as plain values so a rotation keeps the month and the day you were looking at.
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(calendar.today).toString()) }
    var selected by rememberSaveable {
        mutableStateOf(calendar.today.takeIf { it in calendar.completed }?.toEpochDay())
    }
    val month = YearMonth.parse(shown)
    val firstMonth = YearMonth.from(calendar.start)
    val lastMonth = YearMonth.from(calendar.today)
    val selectedEntry = selected?.let { calendar.completed[LocalDate.ofEpochDay(it)] }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        // Centred, and capped: on a tablet or in landscape the cards stay a calendar's width
        // instead of stretching edge to edge with the grid's squares ballooning.
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StreakCard(calendar.streak, total = calendar.completed.size)

        Column(
            modifier = Modifier.centeredCard().dailyCard().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MonthBar(
                month = month,
                onPrevious = if (month > firstMonth) ({ shown = month.minusMonths(1).toString() }) else null,
                onNext = if (month < lastMonth) ({ shown = month.plusMonths(1).toString() }) else null,
            )
            WeekdayLabels()
            MonthGrid(month, calendar, selected) { selected = it.toEpochDay() }
            Legend()
        }

        if (selectedEntry != null) {
            DigDetail(selectedEntry, artwork)
        } else {
            Text(
                text = stringResource(if (calendar.isEmpty) R.string.daily_calendar_empty else R.string.daily_calendar_pick),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.centeredCard().padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

/** Every card on this screen: the full width up to a calendar's, centred by the parent column. */
private fun Modifier.centeredCard(): Modifier = widthIn(max = ContentMaxWidth).fillMaxWidth()

@Composable
private fun StreakCard(streak: DailyStreak, total: Int) {
    Row(
        modifier = Modifier.centeredCard().dailyCard().padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Stat(streak.current, stringResource(R.string.daily_streak_current))
        Stat(streak.best, stringResource(R.string.daily_streak_best))
        Stat(total, stringResource(R.string.daily_streak_total))
    }
}

@Composable
private fun Stat(value: Int, label: String) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colors.gold,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.heroOnSurfaceMuted)
    }
}

/** Month title between two arrows. A missing arrow keeps its space, so the title never shifts. */
@Composable
private fun MonthBar(month: YearMonth, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?) {
    val colors = RelicTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        MonthArrow(onPrevious, stringResource(R.string.daily_calendar_previous)) { ChevronLeftGlyph(colors.gold) }
        Text(
            text = month.format(monthTitle(currentLocale())),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.heroOnSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        MonthArrow(onNext, stringResource(R.string.daily_calendar_next)) { ChevronRightGlyph(colors.gold) }
    }
}

@Composable
private fun MonthArrow(onClick: (() -> Unit)?, description: String, glyph: @Composable () -> Unit) {
    if (onClick == null) {
        Spacer(Modifier.size(CircleIconButtonSize))
    } else {
        CircleIconButton(onClick = onClick, contentDescription = description) { glyph() }
    }
}

@Composable
private fun WeekdayLabels() {
    val locale = currentLocale()
    val first = weekStart(locale)
    Row(Modifier.fillMaxWidth()) {
        repeat(DaysInWeek) { offset ->
            Text(
                text = first.plus(offset.toLong()).getDisplayName(TextStyle.NARROW, locale),
                style = MaterialTheme.typography.labelSmall,
                color = RelicTheme.colors.heroOnSurfaceMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    calendar: CalendarState,
    selected: Long?,
    onSelect: (LocalDate) -> Unit,
) {
    // How many blank cells precede the 1st, given the locale's first day of the week.
    val lead = (month.atDay(1).dayOfWeek.value - weekStart(currentLocale()).value + DaysInWeek) % DaysInWeek
    val rows = (lead + month.lengthOfMonth() + DaysInWeek - 1) / DaysInWeek

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(DaysInWeek) { column ->
                    val dayOfMonth = row * DaysInWeek + column - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (dayOfMonth in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayOfMonth)
                            DayCell(
                                date = date,
                                state = dayState(date, calendar),
                                isToday = date == calendar.today,
                                isSelected = date.toEpochDay() == selected,
                                onClick = { onSelect(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class DayState { DONE, STARTED, OPEN, OUT_OF_RANGE }

/**
 * Done beats everything, then started (an unfinished dig is saved for the day);
 * then open (joined, not after today); the rest is outside the calendar.
 */
private fun dayState(date: LocalDate, calendar: CalendarState): DayState = when {
    date in calendar.completed -> DayState.DONE
    date in calendar.started -> DayState.STARTED
    date.isBefore(calendar.start) || date.isAfter(calendar.today) -> DayState.OUT_OF_RANGE
    else -> DayState.OPEN
}

@Composable
private fun DayCell(date: LocalDate, state: DayState, isToday: Boolean, isSelected: Boolean, onClick: () -> Unit) {
    val colors = RelicTheme.colors
    val ring = when {
        isSelected -> colors.heroOnSurface
        isToday -> colors.gold
        else -> null
    }
    val description = when (state) {
        DayState.DONE -> stringResource(R.string.daily_calendar_day_done, date.format(FullDate))
        DayState.STARTED -> stringResource(R.string.daily_calendar_day_started, date.format(FullDate))
        else -> date.format(FullDate)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .then(if (state == DayState.DONE) Modifier.background(colors.gold) else Modifier)
            .then(if (ring != null) Modifier.border(2.dp, ring, CircleShape) else Modifier)
            .then(
                if (state == DayState.DONE) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (state == DayState.DONE) FontWeight.Bold else FontWeight.Normal,
            color = when (state) {
                DayState.DONE -> colors.heroSurfaceDeep
                DayState.OPEN, DayState.STARTED -> colors.heroOnSurface
                DayState.OUT_OF_RANGE -> colors.heroOnSurfaceMuted.copy(alpha = 0.4f)
            },
        )
        // Played but not finished: a gold dot under the number. Shape, not colour alone, tells it from open.
        if (state == DayState.STARTED) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(DotSize).clip(CircleShape).background(colors.gold))
        }
    }
}

/** What the marks mean, so a gold circle, a dot and a ring are not a puzzle of their own. */
@Composable
private fun Legend() {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(stringResource(R.string.daily_calendar_legend_done)) {
            Box(Modifier.size(LegendMark).clip(CircleShape).background(colors.gold))
        }
        LegendItem(stringResource(R.string.daily_calendar_legend_started)) {
            Box(Modifier.size(LegendMark), contentAlignment = Alignment.Center) {
                Box(Modifier.size(DotSize).clip(CircleShape).background(colors.gold))
            }
        }
        LegendItem(stringResource(R.string.daily_calendar_legend_today)) {
            Box(Modifier.size(LegendMark).border(2.dp, colors.gold, CircleShape))
        }
    }
}

@Composable
private fun LegendItem(label: String, mark: @Composable () -> Unit) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        mark()
        Text(label, style = MaterialTheme.typography.labelSmall, color = RelicTheme.colors.heroOnSurfaceMuted)
    }
}

/** The dig finished on the selected day. */
@Composable
private fun DigDetail(entry: DigEntry, artwork: ArtImageCache) {
    val colors = RelicTheme.colors
    val record = entry.record
    Row(
        modifier = Modifier.centeredCard().dailyCard().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val crop = record.crop.takeIf { it.size == 4 }?.let { UvRect(it[0], it[1], it[2], it[3]) }
        if (entry.art != null && crop != null) {
            CompositionThumbnail(artwork, entry.art, crop, record.subject, DetailThumb)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val kind = runCatching { ChallengeKind.valueOf(record.kind) }.getOrNull()
            Text(
                text = listOfNotNull(
                    kind?.label(),
                    LocalDate.ofEpochDay(record.scheduledEpochDay).format(FullDate),
                ).joinToString(" \u00B7 "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.gold,
            )
            Text(record.title, style = MaterialTheme.typography.titleSmall, color = colors.heroOnSurface)
            Text(record.completionNote, style = MaterialTheme.typography.bodySmall, color = colors.heroOnSurfaceMuted)
        }
    }
}

private fun weekStart(locale: Locale): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

private const val DaysInWeek = 7
private val ContentMaxWidth = 420.dp
private val DotSize = 5.dp
private val LegendMark = 14.dp
private val DetailThumb = 72.dp
private fun monthTitle(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
private val FullDate: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
