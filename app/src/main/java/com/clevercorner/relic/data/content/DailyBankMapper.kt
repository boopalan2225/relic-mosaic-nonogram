package com.clevercorner.relic.data.content

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.daily.ChallengeRules
import com.clevercorner.relic.domain.daily.CorruptionStyle
import com.clevercorner.relic.domain.daily.DailyBank
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailyComposition
import com.clevercorner.relic.domain.daily.DailySchedule
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.daily.MirrorAxis
import com.clevercorner.relic.domain.daily.Release
import com.clevercorner.relic.domain.daily.ScheduleEpoch
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineClue
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import java.time.LocalDate

/** The only daily bank schema this build understands. */
const val DAILY_SCHEMA_VERSION = 2

/**
 * Maps the wire bank onto validated domain types.
 *
 * Throws [IllegalArgumentException] with a message naming the offending
 * entry on anything malformed: an unsupported schema, an unknown kind, a
 * payload that does not match its kind, an art id the catalogue does not
 * ship. The repository turns that into a calm "unavailable" state; it is
 * never drawn as a subtly wrong board.
 */
internal fun DailyBankDto.toDomain(artById: Map<String, ArtAsset>): DailyBank {
    require(schemaVersion == DAILY_SCHEMA_VERSION) {
        "Daily bank schema $schemaVersion is not supported (expected $DAILY_SCHEMA_VERSION)"
    }
    val compositionsById = compositions.associate { dto ->
        require(dto.crop.size == 4) { "Composition '${dto.id}' crop needs four numbers" }
        val art = requireNotNull(artById[dto.artId]) {
            "Composition '${dto.id}' uses unknown art '${dto.artId}'"
        }
        dto.id to DailyComposition(
            id = dto.id,
            art = art,
            crop = UvRect(dto.crop[0], dto.crop[1], dto.crop[2], dto.crop[3]),
            subject = dto.subject,
            note = dto.note,
        )
    }
    require(compositionsById.size == compositions.size) { "Daily bank repeats a composition id" }

    val challenges = challenges.map { dto ->
        val solution = PuzzleSolution.fromRowStrings(dto.rows)
        require(solution.size == boardSize) { "Challenge '${dto.id}' is not ${boardSize}x$boardSize" }
        DailyChallenge(
            id = dto.id,
            version = dto.contentVersion,
            title = dto.title,
            narrative = dto.narrative,
            completionNote = dto.completionNote,
            solution = solution,
            composition = requireNotNull(compositionsById[dto.compositionId]) {
                "Challenge '${dto.id}' uses unknown composition '${dto.compositionId}'"
            },
            rules = dto.rules.toDomain(dto.id, solution.size),
        )
    }

    val schedule = DailySchedule(
        schedule.epochs.map { epoch ->
            ScheduleEpoch(LocalDate.parse(epoch.start).toEpochDay(), epoch.challengeIds)
        }
    )
    return DailyBank(challenges, schedule)
}

private fun DailyRulesDto.toDomain(id: String, size: Int): ChallengeRules = when (this) {
    is DailyRulesDto.Restoration -> ChallengeRules.Restoration(parseSketch(id, sketchRows, size))

    is DailyRulesDto.Sealed -> {
        require(regionRows.size == size && regionRows.all { it.length == size }) {
            "Challenge '$id' region map must be ${size}x$size"
        }
        ChallengeRules.SealedDiscovery(
            size = size,
            regions = regionRows.flatMap { row -> row.map(Char::toString) },
            initiallyOpen = initialOpen.toSet(),
            releases = releases.map { release ->
                require(release.index in 0 until size) { "Challenge '$id' release index out of range" }
                Release(LineRef(parseAxis(release.axis), release.index), release.region)
            },
        )
    }

    is DailyRulesDto.Lost -> ChallengeRules.LostRecords(hiddenRows.toSet(), hiddenColumns.toSet())

    is DailyRulesDto.Mirror -> ChallengeRules.Mirror(
        when (axis) {
            "vertical" -> MirrorAxis.VERTICAL
            else -> throw IllegalArgumentException("Challenge '$id' has unknown mirror axis '$axis'")
        },
    )

    is DailyRulesDto.Corrupted -> ChallengeRules.Corrupted(
        line = LineRef(parseAxis(axis), index),
        shown = LineClue(shown),
        style = when (style) {
            "twin_ink" -> CorruptionStyle.TWIN_INK
            "grand_total" -> CorruptionStyle.GRAND_TOTAL
            "smudged" -> CorruptionStyle.SMUDGED
            else -> throw IllegalArgumentException("Challenge '$id' has unknown corruption style '$style'")
        },
        falseFirst = falseFirst,
        smudged = smudged.mapTo(linkedSetOf()) { LineRef(parseAxis(it.axis), it.index) },
    )
}

private fun parseSketch(id: String, sketchRows: List<String>, size: Int): PuzzleMarks {
    require(sketchRows.size == size && sketchRows.all { it.length == size }) {
        "Challenge '$id' sketch must be ${size}x$size"
    }
    val changes = sketchRows.flatMapIndexed { y, row ->
        row.mapIndexedNotNull { x, char ->
            val mark = when (char) {
                '#' -> CellMark.FILLED
                'x' -> CellMark.CROSSED
                '.' -> return@mapIndexedNotNull null
                else -> throw IllegalArgumentException("Challenge '$id' sketch has '$char'")
            }
            MarkChange(CellCoord(x, y), CellMark.UNKNOWN, mark)
        }
    }
    return PuzzleMarks.empty(size).with(changes)
}

private fun parseAxis(axis: String): LineOrientation = when (axis) {
    "row" -> LineOrientation.ROW
    "column" -> LineOrientation.COLUMN
    else -> throw IllegalArgumentException("Unknown line axis '$axis'")
}
