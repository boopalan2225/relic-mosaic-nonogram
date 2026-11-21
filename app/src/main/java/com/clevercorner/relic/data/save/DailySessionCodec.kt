package com.clevercorner.relic.data.save

import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.daily.DailyChallenge
import com.clevercorner.relic.domain.daily.DailySession
import com.clevercorner.relic.domain.daily.LineRef
import com.clevercorner.relic.domain.puzzle.LineOrientation
import com.clevercorner.relic.domain.puzzle.PuzzleMarks

/**
 * Converts a [DailySession] to and from its save form.
 *
 * [decode] returns `null` for anything malformed or for a different content
 * version. The caller keeps the raw data and offers a reset of that one dig;
 * a corrupt daily save never costs any other progress (section 23).
 */
object DailySessionCodec {

    fun encode(
        session: DailySession,
        scheduledEpochDay: Long,
        paintMode: String,
        startedAtMillis: Long,
    ): DailySessionDto = DailySessionDto(
        challengeId = session.challenge.id,
        contentVersion = session.challenge.version,
        scheduledEpochDay = scheduledEpochDay,
        marks = session.marks.encode(),
        sketch = buildString {
            for (y in 0 until session.size) for (x in 0 until session.size) {
                append(if (session.isSketch(CellCoord(x, y))) '1' else '0')
            }
        },
        openRegions = session.openRegions.sorted(),
        paintMode = paintMode,
        hintsUsed = session.hintsUsed,
        hintsGranted = session.hintsGranted,
        flaggedLine = session.flaggedLine?.let(::encodeLine),
        clearedLines = session.clearedLines.map(::encodeLine).sorted(),
        startedAtMillis = startedAtMillis,
    )

    fun decode(dto: DailySessionDto, challenge: DailyChallenge): DailySession? {
        if (dto.challengeId != challenge.id || dto.contentVersion != challenge.version) return null
        val size = challenge.size
        val marks = PuzzleMarks.decode(size, dto.marks) ?: return null
        if (dto.sketch.length != size * size || dto.sketch.any { it != '0' && it != '1' }) return null
        val sketch = dto.sketch.indices.filter { dto.sketch[it] == '1' }
            .mapTo(mutableSetOf()) { CellCoord(it % size, it / size) }
        val flagged = dto.flaggedLine?.let { encoded -> parseLine(encoded, size) ?: return null }
        val cleared = dto.clearedLines.mapTo(mutableSetOf()) { encoded -> parseLine(encoded, size) ?: return null }
        return DailySession(
            challenge = challenge,
            marks = marks,
            sketch = sketch,
            openRegions = dto.openRegions.toSet(),
            hintsUsed = dto.hintsUsed,
            hintsGranted = dto.hintsGranted,
            flaggedLine = flagged,
            clearedLines = cleared,
        )
    }

    private fun encodeLine(line: LineRef): String = "${line.orientation.name}:${line.index}"

    private fun parseLine(encoded: String, size: Int): LineRef? {
        val (name, index) = encoded.split(':').takeIf { it.size == 2 } ?: return null
        val orientation = LineOrientation.entries.firstOrNull { it.name == name } ?: return null
        return index.toIntOrNull()?.takeIf { it in 0 until size }?.let { LineRef(orientation, it) }
    }
}
