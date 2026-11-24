package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.puzzle.HintResult
import com.clevercorner.relic.domain.puzzle.PuzzleSession

/** Which mark a touch lays down. */
enum class PaintMode { FILL, CROSS }

/** Where the player is in the solve-then-reward sequence. */
enum class PuzzlePhase {
    LOADING,
    SOLVING,

    /**
     * Solved and **already saved**. The full-patch reveal is on screen.
     *
     * Saving happens on entry to this phase, never on exit, so skipping the
     * animation or killing the app during it cannot lose the completion.
     */
    RESTORED,

    FAILED_TO_LOAD,
}

@Immutable
data class PuzzleUiState(
    val phase: PuzzlePhase = PuzzlePhase.LOADING,
    val expedition: Expedition? = null,
    val plot: PlotCoord? = null,
    val session: PuzzleSession? = null,
    val artwork: ImageBitmap? = null,
    val paintMode: PaintMode = PaintMode.FILL,
    /**
     * The cell the player last touched, for the board's cursor ring.
     *
     * "Where you are", not "what you just painted" -- it follows the finger
     * across cells a stroke leaves unchanged, and it outlives the stroke so
     * the place stays marked while you look up at the clue.
     */
    val focusedCell: CellCoord? = null,
    /**
     * Hearts still beating. One stops each time a stroke lays down a
     * mark the answer disagrees with; at zero the dig stops until the
     * player restarts the plot or watches an ad to relight them.
     *
     * Session state, not saved state. Leaving the plot and coming back
     * relights the hearts, which is a loophole only in a game that was
     * trying to punish you -- this one is explicitly no-timer, no-fail
     * (section 1), and lives are here for tension, not for a wall.
     */
    val livesRemaining: Int = LIFE_BUDGET,
    /**
     * Hints bought with an ad view, on top of [HINT_BUDGET].
     *
     * Separate from the session's `hintsUsed` because that number is
     * persisted and feeds the daily bonus: an earned hint must not look
     * like an unspent one.
     */
    val hintsGranted: Int = 0,
    /**
     * Cells the last stroke got wrong, for as long as the flash lasts.
     *
     * The marks themselves are already corrected to crosses by the time
     * this is set -- see [PuzzleSession.withMistakesCorrected]. This is
     * the *event*, not the state: it is what lets the board say "here,
     * this is what cost you a heart" and then let it go.
     */
    val blunderCells: Set<CellCoord> = emptySet(),
    /** The last hint asked for, kept on screen until dismissed or superseded. */
    val hint: HintResult? = null,
    /**
     * Marks laid, ever, this session. Only ever compared with its own
     * previous value -- it is the "something happened" signal the touch
     * and sound feedback keys off, not a statistic.
     */
    val markTicks: Int = 0,
    /** Accessibility setting, mirrored from the save so drawing can read it. */
    val solidFillMode: Boolean = false,
    /**
     * Coins paid for the plot just restored, including the expedition
     * bonus if this was the last one.
     *
     * Only meaningful in [PuzzlePhase.RESTORED], and read back from the
     * write that granted it rather than recomputed here -- the save decides
     * what a plot is worth, so the celebration cannot claim a reward the
     * purse did not actually receive.
     */
    val coinsAwarded: Int = 0,
    /**
     * The extra coins from today's featured plot, on top of [coinsAwarded]
     * -- see [com.clevercorner.relic.domain.model.dailyFeaturedPlot]. Zero
     * on every plot except the one day's dig picks out, and zero on that
     * one too if its bonus was already claimed earlier today.
     */
    val dailyBonusAwarded: Int = 0,
    /** The streak after claiming [dailyBonusAwarded], for the celebration line. Null when no bonus was claimed. */
    val dailyStreakAfterClaim: Int? = null,
    /**
     * Whether the daily rewarded-ad allowance still has room, decided once
     * when the plot is finished. Only about whether the *offer* may be made;
     * whether an ad is actually loaded is the controller's business.
     */
    val bonusAdAvailable: Boolean = false,
    /** Coins already paid by the celebration's ad offer, so it cannot be taken twice. */
    val bonusAdEarned: Int = 0,
    /** Feedback settings, mirrored the same way so the board can answer a touch. */
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val error: String? = null,
) {
    val isComplete: Boolean get() = phase == PuzzlePhase.RESTORED

    /**
     * Whether the board accepts marks right now.
     *
     * Being out of hearts is deliberately **not** a [PuzzlePhase]. The
     * phases are the load-solve-restore sequence, each of which draws a
     * different screen; running out is a modal interruption to solving
     * that the player is expected to leave again, and giving it a phase
     * would mean every `when` on phase has to decide what a half-solved
     * board looks like.
     */
    val canPlay: Boolean get() = phase == PuzzlePhase.SOLVING && livesRemaining > 0

    /** The dig has stalled: the dialog is up, the board is frozen behind it. */
    val isOutOfLives: Boolean get() = phase == PuzzlePhase.SOLVING && livesRemaining <= 0

    /**
     * How much of the picture is out of the ground, `0f..1f`.
     *
     * Read straight off the session rather than tracked alongside it: a
     * second counter kept in step by hand is a second counter that will
     * eventually disagree with the board.
     */
    val progress: Float get() = session?.progress ?: 0f

    /** Cells the current hint is pointing at, for the board to highlight. */
    val hintCells: List<CellCoord>
        get() = when (val hint = hint) {
            is HintResult.Explained -> hint.deduction.cells
            is HintResult.Contradiction -> listOf(hint.cell)
            else -> emptyList()
        }

    /**
     * Hints left on this puzzle: the fixed stock, plus anything earned.
     *
     * [HINT_BUDGET] is a stock, not a designed economy -- section 9 leaves
     * hint allowance explicitly open as a product decision. Two rather
     * than three because running out is now a *feature*: an exhausted
     * hint button offers an ad for one more, which never happened when
     * the stock outlasted the average puzzle.
     */
    val hintsRemaining: Int
        get() = (HINT_BUDGET + hintsGranted - (session?.hintsUsed ?: 0)).coerceAtLeast(0)
}

/** See [PuzzleUiState.hintsRemaining]. */
private const val HINT_BUDGET = 2

/** See [PuzzleUiState.livesRemaining]. */
const val LIFE_BUDGET = 3
