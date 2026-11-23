package com.clevercorner.relic.nudge

import android.content.Context
import androidx.annotation.StringRes
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.nudge.NudgeKind

/** One reminder as resource ids. Resolved against a [Context] only at the last moment. */
internal class NudgeText(@param:StringRes val title: Int, @param:StringRes val body: Int)

/** The words a reminder is formatted with. See the header of `values/nudges.xml`. */
internal class NudgeArgs(val expeditionTitle: String = "", val streak: Int = 0)

/**
 * Which line to say. Three per kind, rotated by how many reminders have been
 * shown so far, so the same line never comes twice running.
 */
internal object NudgeCopy {

    private val bank: Map<NudgeKind, List<NudgeText>> = mapOf(
        NudgeKind.STREAK_SAVER to listOf(
            NudgeText(R.string.nudge_streak_1_title, R.string.nudge_streak_1_body),
            NudgeText(R.string.nudge_streak_2_title, R.string.nudge_streak_2_body),
            NudgeText(R.string.nudge_streak_3_title, R.string.nudge_streak_3_body),
        ),
        NudgeKind.ALMOST_THERE to listOf(
            NudgeText(R.string.nudge_almost_1_title, R.string.nudge_almost_1_body),
            NudgeText(R.string.nudge_almost_2_title, R.string.nudge_almost_2_body),
            NudgeText(R.string.nudge_almost_3_title, R.string.nudge_almost_3_body),
        ),
        NudgeKind.UNFINISHED_DIG to listOf(
            NudgeText(R.string.nudge_unfinished_1_title, R.string.nudge_unfinished_1_body),
            NudgeText(R.string.nudge_unfinished_2_title, R.string.nudge_unfinished_2_body),
            NudgeText(R.string.nudge_unfinished_3_title, R.string.nudge_unfinished_3_body),
        ),
        NudgeKind.FRESH_START to listOf(
            NudgeText(R.string.nudge_fresh_1_title, R.string.nudge_fresh_1_body),
            NudgeText(R.string.nudge_fresh_2_title, R.string.nudge_fresh_2_body),
            NudgeText(R.string.nudge_fresh_3_title, R.string.nudge_fresh_3_body),
        ),
        NudgeKind.DUSTY to listOf(
            NudgeText(R.string.nudge_dusty_1_title, R.string.nudge_dusty_1_body),
            NudgeText(R.string.nudge_dusty_2_title, R.string.nudge_dusty_2_body),
            NudgeText(R.string.nudge_dusty_3_title, R.string.nudge_dusty_3_body),
        ),
        NudgeKind.FAREWELL to listOf(
            NudgeText(R.string.nudge_farewell_1_title, R.string.nudge_farewell_1_body),
            NudgeText(R.string.nudge_farewell_2_title, R.string.nudge_farewell_2_body),
            NudgeText(R.string.nudge_farewell_3_title, R.string.nudge_farewell_3_body),
        ),
    )

    fun pick(kind: NudgeKind, nudgesSent: Int): NudgeText {
        val lines = bank.getValue(kind)
        return lines[nudgesSent.mod(lines.size)]
    }

    fun title(context: Context, text: NudgeText, args: NudgeArgs): String =
        context.getString(text.title, args.expeditionTitle, args.streak)

    fun body(context: Context, text: NudgeText, args: NudgeArgs): String =
        context.getString(text.body, args.expeditionTitle, args.streak)
}
