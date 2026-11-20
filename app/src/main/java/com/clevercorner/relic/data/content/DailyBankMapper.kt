package com.clevercorner.relic.data.content

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.daily.ChallengeRules
import com.clevercorner.relic.domain.daily.DailyBank
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailyComposition
import com.clevercorner.relic.domain.daily.DailySchedule
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.daily.Release
import com.clevercorner.relic.domain.daily.ScheduleEpoch
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSolution
import java.time.LocalDate

/** The only daily bank schema this build understands. */
const val DAILY_SCHEMA_VERSION = 1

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
            rules = dto.rules(solution.size),
        )
    }

    val schedule = DailySchedule(
        schedule.epochs.map { epoch ->
            ScheduleEpoch(LocalDate.parse(epoch.start).toEpochDay(), epoch.challengeIds)
        }
    )
    return DailyBank(challenges, schedule)
}

private fun DailyChallengeDto.rules(size: Int): ChallengeRules {
    val payloads = listOfNotNull(restoration, sealed, lost)
    require(payloads.size == 1) { "Challenge '$id' must carry exactly one rules payload" }
    return when (kind) {
        "restoration" -> ChallengeRules.Restoration(
            sketch = parseSketch(requireNotNull(restoration) { "Challenge '$id' lacks its sketch" }, size),
        )

        "sealed_discovery" -> {
            val dto = requireNotNull(sealed) { "Challenge '$id' lacks its regions" }
            require(dto.regionRows.size == size && dto.regionRows.all { it.length == size }) {
                "Challenge '$id' region map must be ${size}x$size"
            }
            ChallengeRules.SealedDiscovery(
                size = size,
                regions = dto.regionRows.flatMap { row -> row.map(Char::toString) },
                initiallyOpen = dto.initialOpen.toSet(),
                releases = dto.releases.map { release ->
                    require(release.index in 0 until size) { "Challenge '$id' release index out of range" }
                    Release(LineRef(parseAxis(release.axis), release.index), release.region)
                },
            )
        }

        "lost_records" -> {
            val dto = requireNotNull(lost) { "Challenge '$id' lacks its lost lines" }
            ChallengeRules.LostRecords(dto.hiddenRows.toSet(), dto.hiddenColumns.toSet())
        }

        else -> throw IllegalArgumentException("Challenge '$id' has unknown kind '$kind'")
    }
}

private fun DailyChallengeDto.parseSketch(dto: RestorationDto, size: Int): PuzzleMarks {
    require(dto.sketchRows.size == size && dto.sketchRows.all { it.length == size }) {
        "Challenge '$id' sketch must be ${size}x$size"
    }
    val changes = dto.sketchRows.flatMapIndexed { y, row ->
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
    else -> throw IllegalArgumentException("Unknown release axis '$axis'")
}
