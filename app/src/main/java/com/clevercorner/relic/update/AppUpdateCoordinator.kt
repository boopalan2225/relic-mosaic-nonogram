package com.clevercorner.relic.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * The one place the app asks "is there an update, and what happens if the
 * player taps?".
 *
 * Merges the real store ([PlayUpdateEngine]) with the developer-tools mock
 * ([MockUpdateEngine]): while the mock is pretending, its state and its
 * actions win; otherwise the store's do. Everything above this class --
 * both banners, on both screens -- sees one [state] and one set of actions
 * and cannot tell which is behind them.
 *
 * "Later" is remembered **for this run of the app only**, per banner.
 * Nothing is persisted on purpose: an update the player postponed is still
 * an update, and tomorrow's first launch should offer it again rather than
 * have a stale "no" hide it forever. Within a session, though, a banner the
 * player waved away must stay away, or Home would nag on every visit.
 */
class AppUpdateCoordinator(
    private val play: PlayUpdateEngine,
    private val mock: MockUpdateEngine,
    scope: CoroutineScope,
) {
    private val postponed = MutableStateFlow<Set<UpdateBanner>>(emptySet())

    /** What the banners should show right now. [UpdateState.UpToDate] hides them. */
    val state: StateFlow<UpdateState> = combine(play.state, mock.override, postponed) { real, fake, hidden ->
        val current = fake ?: real
        if (current.banner in hidden) UpdateState.UpToDate else current
    }.stateIn(scope, SharingStarted.Eagerly, UpdateState.UpToDate)

    /** Whether what [state] shows is the developer-tools pretence rather than the store. */
    val isMock: StateFlow<Boolean> = mock.override
        .map { it != null }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val engine: UpdateEngine get() = if (mock.override.value != null) mock else play

    /** Look again. Called whenever the app comes to the front. */
    fun refresh() = play.refresh()

    fun start(host: UpdateHost) {
        // Tapping *Update* is the opposite of "later": forget any earlier no.
        postponed.update { it - UpdateBanner.AVAILABLE }
        engine.start(host)
    }

    fun install() = engine.install()

    /** Hide [banner] until the app is next launched. */
    fun later(banner: UpdateBanner) = postponed.update { it + banner }

    // ---- Developer tools ------------------------------------------------

    /** Pretend the store is in [state], or stop pretending with `null`. Also lifts any "later". */
    fun debugShow(state: UpdateState?) {
        postponed.value = emptySet()
        mock.show(state)
    }
}
