package com.clevercorner.relic.ui.daily

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.DailyRecordDto
import com.clevercorner.relic.data.save.DailySaveDto
import com.clevercorner.relic.data.save.DailySaveRepository
import com.clevercorner.relic.data.save.DailySessionCodec
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.data.save.dailySessionKey
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.DailyBank
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailyHint
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.daily.DailyStroke
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.daily.nextHint
import com.clevercorner.relic.domain.model.todayEpochDay
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.ui.puzzle.LIFE_BUDGET
import com.clevercorner.relic.ui.puzzle.PaintMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class DailyPhase {
    LOADING,

    /** No readable bank. Calm, with Retry; never a crash or a blank board. */
    UNAVAILABLE,

    PLAYING,

    /** Solved; the record is being written. Nothing says "recorded" yet. */
    SAVING_COMPLETION,

    /** Durably recorded. The reveal plays only if it happened this visit. */
    COMPLETED,
}

/** An unfinished dig from another date, offered quietly; never overwritten. */
@Immutable
data class OtherDig(val key: String, val title: String, val epochDay: Long)

/** What a Corrupted Tablet flag just found out: [found] is whether [line] held the false clue. */
@Immutable
data class FlagNotice(val line: LineRef, val found: Boolean)

/** Developer-only: which of the bank's challenges is being previewed. */
@Immutable
data class DevPreview(val position: Int, val total: Int)

@Immutable
data class DailyDigUiState(
    val phase: DailyPhase = DailyPhase.LOADING,
    val challenge: DailyChallenge? = null,
    /** What is drawn: the committed session plus any stroke in flight. */
    val session: DailySession? = null,
    val scheduledEpochDay: Long = 0,
    val todayEpochDay: Long = 0,
    val paintMode: PaintMode = PaintMode.FILL,
    val focusedCell: CellCoord? = null,
    val hint: DailyHint? = null,
    val hintCells: List<CellCoord> = emptyList(),
    /** Corrupted Tablet: a clue the player tapped, awaiting their "flag it?" confirmation. */
    val pendingFlag: LineRef? = null,
    /** Corrupted Tablet: the outcome of the last confirmed flag, until dismissed. */
    val flagNotice: FlagNotice? = null,
    /** A covered cell was touched: explain its release, mark nothing. */
    val coverTouched: Boolean = false,
    val record: DailyRecordDto? = null,
    val revealThisVisit: Boolean = false,
    val otherDigs: List<OtherDig> = emptyList(),
    val saveFailed: Boolean = false,
    /** The saved snapshot for this dig could not be read; offer a reset of it alone. */
    val unreadableSave: Boolean = false,
    /**
     * Hearts left this visit. One goes when an action lays a mark the answer
     * disagrees with (the mark is corrected on the spot). Per visit, not
     * saved, exactly like the expedition board.
     */
    val livesRemaining: Int = LIFE_BUDGET,
    /** Cells the last action got wrong, for the board's brief red flash. */
    val blunderCells: Set<CellCoord> = emptySet(),
    /** The "out of hints" popup, shown when Hint is pressed with none left. */
    val hintsExhausted: Boolean = false,
    /** Non-null only in a debug build previewing a challenge. Previews are never saved. */
    val devPreview: DevPreview? = null,
    /** Bumped whenever a mark lands, for neutral touch and sound feedback. */
    val markTicks: Int = 0,
    val solidFillMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    val canPlay: Boolean
        get() = phase == DailyPhase.PLAYING && !saveFailed && !unreadableSave && livesRemaining > 0

    /** Every heart is spent: the board is frozen behind the refill dialog. */
    val isOutOfLives: Boolean get() = phase == DailyPhase.PLAYING && livesRemaining <= 0
    val isToday: Boolean get() = scheduledEpochDay == todayEpochDay
}

/**
 * Today's Daily Dig (or an earlier unfinished one), start to finish.
 *
 * One action pipeline (section 21): stroke or command -> access policy ->
 * marks -> correction -> releases -> completion -> persist -> publish.
 * The answer is consulted only inside [DailySession]; this class just
 * charges the heart for the mistakes it reports.
 */
class DailyDigViewModel(
    private val content: ContentRepository,
    private val dailySaves: DailySaveRepository,
    private val saves: SaveRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DailyDigUiState())
    val state: StateFlow<DailyDigUiState> = _state.asStateFlow()

    private var bank: DailyBank? = null
    private var committed: DailySession? = null
    private var stroke: DailyStroke? = null
    private var sessionKey: String = ""
    private var startedAtMillis: Long = 0
    private var blunderFade: Job? = null

    /** Serialises writes; each write takes the latest state, so an older one never wins. */
    private val saveLock = Mutex()

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { mirrorSettings() }
    }

    fun retryLoad() {
        _state.update { it.copy(phase = DailyPhase.LOADING) }
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val loaded = content.dailyBank().getOrNull()
        if (loaded == null) {
            _state.update { it.copy(phase = DailyPhase.UNAVAILABLE) }
            return
        }
        bank = loaded
        val today = todayEpochDay()
        open(today, loaded.challengeFor(today), today)
    }

    /**
     * Re-checks the date on resume. Never ejects the dig on screen: a new
     * day simply appears as an offer, alongside any other unfinished digs.
     */
    fun refreshDay() {
        val today = todayEpochDay()
        if (bank == null || today == _state.value.todayEpochDay) return
        viewModelScope.launch {
            _state.update { it.copy(todayEpochDay = today, otherDigs = otherDigs(dailySaves.daily.first(), today)) }
        }
    }

    fun openToday() {
        val loaded = bank ?: return
        val today = todayEpochDay()
        viewModelScope.launch { open(today, loaded.challengeFor(today), today) }
    }

    fun openOther(key: String) {
        val loaded = bank ?: return
        viewModelScope.launch {
            val dto = dailySaves.daily.first().sessions[key] ?: return@launch
            val challenge = loaded.challenge(dto.challengeId)?.takeIf { it.version == dto.contentVersion }
                ?: return@launch
            open(dto.scheduledEpochDay, challenge, todayEpochDay())
        }
    }

    private suspend fun open(day: Long, challenge: DailyChallenge, today: Long) {
        stroke = null
        val saved = dailySaves.daily.first()
        sessionKey = dailySessionKey(day, challenge.id, challenge.version)
        val record = saved.records.firstOrNull {
            it.challengeId == challenge.id && it.contentVersion == challenge.version && it.scheduledEpochDay == day
        }
        val dto = saved.sessions[sessionKey]
        val restored = dto?.let { DailySessionCodec.decode(it, challenge) }
        val session = restored ?: DailySession.start(challenge)
        committed = session
        startedAtMillis = dto?.startedAtMillis ?: System.currentTimeMillis()
        _state.update {
            it.copy(
                phase = if (record != null) DailyPhase.COMPLETED else DailyPhase.PLAYING,
                challenge = challenge,
                session = session,
                scheduledEpochDay = day,
                todayEpochDay = today,
                paintMode = if (dto?.paintMode == PaintMode.CROSS.name) PaintMode.CROSS else PaintMode.FILL,
                focusedCell = null,
                hint = null,
                hintCells = emptyList(),
                record = record,
                revealThisVisit = false,
                otherDigs = otherDigs(saved, today, exceptKey = sessionKey),
                saveFailed = false,
                unreadableSave = dto != null && restored == null,
                devPreview = null,
                livesRemaining = LIFE_BUDGET,
                blunderCells = emptySet(),
                hintsExhausted = false,
            )
        }
    }

    /**
     * **Debug builds only.** Steps through every challenge in the bank, in
     * bank order (which alternates the three types), so each one can be
     * played without waiting for its date.
     *
     * A preview deliberately bypasses persistence: no session is written,
     * no record is added to the calendar, and the real dig for today is left
     * exactly as it was. [openToday] leaves preview.
     */
    fun devShuffle() {
        val all = bank?.challenges.orEmpty()
        if (all.isEmpty()) return
        val current = all.indexOfFirst { it.id == _state.value.challenge?.id }
        enterPreview(all, (current + 1) % all.size)
    }

    /**
     * **Debug builds only.** Starts the dig on screen over from a clean
     * board -- hearts, hints and marks all fresh -- as often as wanted, even
     * when it is already finished.
     *
     * It is a preview like [devShuffle], so nothing is written: the saved
     * record, the calendar and the streak all stay exactly as they were,
     * which is the point. Replaying and finishing today's dig again is how
     * to see that a second completion does not count twice.
     */
    fun devReset() {
        val all = bank?.challenges.orEmpty()
        val current = all.indexOfFirst { it.id == _state.value.challenge?.id }
        if (current < 0) return
        enterPreview(all, current)
    }

    private fun enterPreview(all: List<DailyChallenge>, index: Int) {
        if (!BuildConfig.DEBUG) return
        cancelStroke()
        val challenge = all[index]
        val session = DailySession.start(challenge)
        committed = session
        _state.update {
            it.copy(
                phase = DailyPhase.PLAYING,
                challenge = challenge,
                session = session,
                scheduledEpochDay = todayEpochDay(),
                focusedCell = null,
                hint = null,
                hintCells = emptyList(),
                coverTouched = false,
                record = null,
                revealThisVisit = false,
                otherDigs = emptyList(),
                saveFailed = false,
                unreadableSave = false,
                devPreview = DevPreview(index + 1, all.size),
                livesRemaining = LIFE_BUDGET,
                blunderCells = emptySet(),
                hintsExhausted = false,
            )
        }
    }

    private fun previewing(): Boolean = _state.value.devPreview != null

    private fun otherDigs(saved: DailySaveDto, today: Long, exceptKey: String = sessionKey): List<OtherDig> {
        val loaded = bank ?: return emptyList()
        return saved.sessions.filterKeys { it != exceptKey }.mapNotNull { (key, dto) ->
            val title = loaded.challenge(dto.challengeId)?.takeIf { it.version == dto.contentVersion }?.title
                ?: return@mapNotNull null
            OtherDig(key, title, dto.scheduledEpochDay)
        }.filter { it.epochDay <= today }.sortedByDescending { it.epochDay }
    }

    /** Mirrors the board settings for as long as the screen lives, not a one-off read. */
    private suspend fun mirrorSettings() {
        combine(saves.solidFillMode, saves.soundEnabled, saves.hapticsEnabled) { solid, sound, haptic ->
            Triple(solid, sound, haptic)
        }.collect { (solid, sound, haptic) ->
            _state.update { it.copy(solidFillMode = solid, soundEnabled = sound, hapticsEnabled = haptic) }
        }
    }

    fun setPaintMode(mode: PaintMode) {
        cancelStroke()
        if (_state.value.paintMode == mode) return
        _state.update { it.copy(paintMode = mode) }
        if (_state.value.canPlay) persist()
    }

    // ---- Strokes ----------------------------------------------------------

    fun startStroke(cell: CellCoord) {
        val base = committed ?: return
        if (!_state.value.canPlay) return
        if (!base.isAccessible(cell)) {
            _state.update { it.copy(coverTouched = true, focusedCell = cell) }
            return
        }
        val wanted = _state.value.paintMode.mark
        // Touching a cell that already holds the wanted mark clears it, so
        // one gesture both paints and erases.
        val target = if (base.marks[cell] == wanted) CellMark.UNKNOWN else wanted
        stroke = DailyStroke.begin(base, cell, target)
        publishPreview()
    }

    fun extendStroke(cell: CellCoord) {
        val base = committed ?: return
        val current = stroke ?: return
        stroke = current.extendedTo(base, cell)
        publishPreview()
    }

    fun endStroke() {
        val base = committed ?: return
        val finished = stroke ?: return
        stroke = null
        val placed = base.placing(finished.changes)
        commit(placed.session, mistakes = placed.mistakes)
    }

    /** A second finger, a pointer cancel, navigation: the stroke never happened. */
    fun cancelStroke() {
        if (stroke == null) return
        stroke = null
        _state.update { it.copy(session = committed) }
    }

    fun tap(cell: CellCoord) {
        startStroke(cell)
        endStroke()
    }

    private fun publishPreview() {
        val base = committed ?: return
        val current = stroke ?: return
        _state.update {
            it.copy(
                session = base.previewing(current.changes),
                focusedCell = current.lastPainted,
                coverTouched = false,
            )
        }
    }

    // ---- Explicit commands --------------------------------------------------

    /** Focused-cell and accessibility action: set exactly this mark, no toggling. */
    fun setMark(cell: CellCoord, mark: CellMark) {
        val base = committed ?: return
        if (!_state.value.canPlay) return
        cancelStroke()
        _state.update { it.copy(focusedCell = cell) }
        val placed = base.placing(listOf(MarkChange(cell, base.marks[cell], mark)))
        commit(placed.session, mistakes = placed.mistakes)
    }

    fun focus(cell: CellCoord) {
        _state.update { it.copy(focusedCell = cell) }
    }

    /**
     * Starts the dig over and relights the hearts. It is the out-of-lives
     * dialog's way on, so it must work while [DailyDigUiState.canPlay] is
     * false.
     */
    fun restart() {
        val base = committed ?: return
        val now = _state.value
        if (now.phase != DailyPhase.PLAYING || now.saveFailed || now.unreadableSave) return
        cancelStroke()
        _state.update {
            it.copy(livesRemaining = LIFE_BUDGET, blunderCells = emptySet(), pendingFlag = null, flagNotice = null)
        }
        commit(base.restarted())
    }

    /**
     * Refills every heart and leaves the board as it is. Wired only to a
     * rewarded ad's verified completion; see [RewardedRefillDialog].
     */
    fun refillLives() {
        _state.update { it.copy(livesRemaining = LIFE_BUDGET, blunderCells = emptySet(), hint = null, hintCells = emptyList()) }
    }

    /** One more hint, earned the same way. Saved with the session so it is not lost on leaving. */
    fun grantHint() {
        val base = committed ?: return
        val next = base.withExtraHint()
        committed = next
        _state.update { it.copy(session = next, hintsExhausted = false) }
        persist()
    }

    fun dismissHintsDialog() {
        _state.update { it.copy(hintsExhausted = false) }
    }

    fun useHint() {
        val base = committed ?: return
        if (!_state.value.canPlay) return
        cancelStroke()
        // Out of hints: offer the ad instead of silently doing nothing.
        if (base.hintsRemaining <= 0) {
            _state.update { it.copy(hintsExhausted = true) }
            return
        }
        val hint = base.nextHint()
        val cells = when (hint) {
            is DailyHint.Explained -> hint.deduction.cells
            is DailyHint.TotalsDisagree, DailyHint.Nothing -> emptyList()
        }
        _state.update { it.copy(hint = hint, hintCells = cells) }
        if (hint is DailyHint.TotalsDisagree) commit(base.withTotalsRevealed(), keepHint = true)
        if (hint is DailyHint.Explained) {
            val changes = hint.deduction.cells.map { MarkChange(it, base.marks[it], hint.deduction.mark) }
            commit(base.applying(changes, asHint = true), keepHint = true)
        }
    }

    fun dismissHint() {
        _state.update { it.copy(hint = null, hintCells = emptyList(), flagNotice = null, coverTouched = false) }
    }

    // ---- Corrupted Tablet: flagging a clue ---------------------------------

    /** A clue was tapped: ask first, because a wrong flag costs a heart. Ignored when there is nothing to flag. */
    fun requestFlag(line: LineRef) {
        val base = committed ?: return
        if (!_state.value.canPlay || !base.hasCorruption || base.flaggedLine != null) return
        cancelStroke()
        _state.update { it.copy(pendingFlag = line) }
    }

    fun cancelFlag() {
        _state.update { it.copy(pendingFlag = null) }
    }

    /** Right: the true clue is restored. Wrong: one heart, and the board is untouched. */
    fun confirmFlag() {
        val line = _state.value.pendingFlag ?: return
        _state.update { it.copy(pendingFlag = null) }
        val base = committed ?: return
        if (!_state.value.canPlay) return
        val flagging = base.flagging(line) ?: return
        if (flagging.correct) {
            commit(flagging.session)
            _state.update { it.copy(flagNotice = FlagNotice(line, found = true)) }
        } else {
            _state.update { it.copy(livesRemaining = it.livesRemaining - 1, flagNotice = FlagNotice(line, found = false)) }
        }
    }

    // ---- Commit and persistence --------------------------------------------

    /**
     * @param mistakes the cells the player's action got wrong. They are
     *   already corrected in [next]; here they cost one heart (once per
     *   action: a drag across four bad cells is one misread clue) and flash.
     *   Empty for hints and restarts, which are never a mistake.
     */
    private fun commit(next: DailySession, keepHint: Boolean = false, mistakes: Set<CellCoord> = emptySet()) {
        val base = committed ?: return
        if (next === base) {
            _state.update { it.copy(session = base) }
            return
        }
        committed = next
        _state.update {
            it.copy(
                session = next,
                markTicks = it.markTicks + 1,
                hint = if (keepHint) it.hint else null,
                hintCells = if (keepHint) it.hintCells else emptyList(),
                flagNotice = if (keepHint) it.flagNotice else null,
                livesRemaining = it.livesRemaining - if (mistakes.isEmpty()) 0 else 1,
                blunderCells = mistakes,
                coverTouched = false,
            )
        }
        if (mistakes.isNotEmpty()) fadeBlunders()
        if (next.isSolved) complete() else persist()
    }

    fun retrySave() {
        if (committed?.isSolved == true) complete() else persist()
    }

    /** Takes the red off the board a moment after it lands; the correction stays. */
    private fun fadeBlunders() {
        blunderFade?.cancel()
        blunderFade = viewModelScope.launch {
            delay(BlunderFlashMs)
            _state.update { it.copy(blunderCells = emptySet()) }
        }
    }

    private fun persist() {
        if (previewing()) return
        viewModelScope.launch {
            saveLock.withLock {
                val session = committed ?: return@withLock
                val dto = DailySessionCodec.encode(
                    session,
                    _state.value.scheduledEpochDay,
                    _state.value.paintMode.name,
                    startedAtMillis,
                )
                writing { dailySaves.saveSession(sessionKey, dto) }
            }
        }
    }

    /** Record first, reveal second: the record is durable before anything celebrates. */
    private fun complete() {
        val session = committed ?: return
        val record = recordFor(session)
        if (previewing()) {
            // Nothing to write: reveal straight away, leave the calendar alone.
            _state.update {
                it.copy(phase = DailyPhase.COMPLETED, record = record, revealThisVisit = true, focusedCell = null)
            }
            return
        }
        _state.update { it.copy(phase = DailyPhase.SAVING_COMPLETION) }
        viewModelScope.launch {
            saveLock.withLock {
                val saved = writing { dailySaves.complete(sessionKey, record) }
                if (saved) {
                    _state.update {
                        it.copy(phase = DailyPhase.COMPLETED, record = record, revealThisVisit = true, focusedCell = null)
                    }
                }
            }
        }
    }

    private fun recordFor(session: DailySession): DailyRecordDto {
        val crop = session.challenge.composition.crop
        return DailyRecordDto(
            challengeId = session.challenge.id,
            contentVersion = session.challenge.version,
            scheduledEpochDay = _state.value.scheduledEpochDay,
            completedAtMillis = System.currentTimeMillis(),
            kind = session.challenge.kind.name,
            title = session.challenge.title,
            completionNote = session.challenge.completionNote,
            subject = session.challenge.composition.subject,
            artId = session.challenge.composition.art.id,
            crop = listOf(crop.left, crop.top, crop.right, crop.bottom),
            hintsUsed = session.hintsUsed,
        )
    }

    /** Runs a write; on failure keeps the board, blocks further marks and offers Retry. */
    private suspend fun writing(block: suspend () -> Unit): Boolean = try {
        block()
        _state.update { it.copy(saveFailed = false) }
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        _state.update { it.copy(saveFailed = true) }
        false
    }

    /** Discards only this dig's unreadable snapshot and starts it afresh. */
    fun resetUnreadable() {
        val challenge = _state.value.challenge ?: return
        viewModelScope.launch {
            saveLock.withLock { dailySaves.discardSession(sessionKey) }
            open(_state.value.scheduledEpochDay, challenge, todayEpochDay())
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { DailyDigViewModel(container.content, container.dailySaves, container.saves) }
        }
    }
}

private val PaintMode.mark: CellMark
    get() = when (this) {
        PaintMode.FILL -> CellMark.FILLED
        PaintMode.CROSS -> CellMark.CROSSED
    }

/** How long a wrong square stays red. Same as the expedition board's blunder flash. */
private const val BlunderFlashMs = 850L
