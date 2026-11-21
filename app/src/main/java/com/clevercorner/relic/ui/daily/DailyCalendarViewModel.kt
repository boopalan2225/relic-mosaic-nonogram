package com.clevercorner.relic.ui.daily

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.DailyRecordDto
import com.clevercorner.relic.data.save.DailySaveRepository
import com.clevercorner.relic.domain.daily.DailyStreak
import com.clevercorner.relic.domain.daily.dailyStreak
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.model.todayEpochDay
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** One completed day: the stored record plus its painting, if this build still ships it. */
@Immutable
data class DigEntry(val record: DailyRecordDto, val art: ArtAsset?)

/**
 * Everything the calendar draws.
 *
 * [start] is the first day the calendar shows: the day the player joined,
 * pulled earlier if a completed dig somehow predates it (a clock change),
 * so a finished day is never stranded outside the grid.
 *
 * [started] holds the days with an unfinished dig in the save: played, not
 * done. A day in both sets counts as done (the record wins).
 */
@Immutable
data class CalendarState(
    val start: LocalDate,
    val today: LocalDate,
    val completed: Map<LocalDate, DigEntry>,
    val started: Set<LocalDate>,
    val streak: DailyStreak,
) {
    val isEmpty: Boolean get() = completed.isEmpty()
}

/**
 * Completed digs laid out by date. Read-only: a record is never edited or
 * replayed from here.
 */
class DailyCalendarViewModel(content: ContentRepository, dailySaves: DailySaveRepository) : ViewModel() {

    val state: StateFlow<CalendarState?> = combine(
        dailySaves.daily,
        flow { emit(content.catalog().expeditions.associate { it.art.id to it.art }) },
    ) { daily, artById ->
        val today = todayEpochDay()
        val completed = daily.records.associateBy { it.scheduledEpochDay }
        val startedDays = daily.sessions.values.map { it.scheduledEpochDay }.filter { it !in completed }.toSet()
        val earliest = (completed.keys + startedDays).minOrNull()
        val joined = daily.joinedEpochDay.takeIf { it >= 0 } ?: today
        CalendarState(
            start = LocalDate.ofEpochDay(listOfNotNull(joined, earliest, today).min()),
            today = LocalDate.ofEpochDay(today),
            completed = completed.entries.associate { (day, record) ->
                LocalDate.ofEpochDay(day) to DigEntry(record, artById[record.artId])
            },
            started = startedDays.mapTo(HashSet()) { LocalDate.ofEpochDay(it) },
            streak = dailyStreak(completed.keys, today),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { DailyCalendarViewModel(container.content, container.dailySaves) }
        }
    }
}
