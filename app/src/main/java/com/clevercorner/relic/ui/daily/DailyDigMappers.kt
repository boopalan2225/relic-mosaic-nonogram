package com.clevercorner.relic.ui.daily

import com.clevercorner.relic.data.save.DailyRecordDto
import com.clevercorner.relic.data.save.DailySaveDto
import com.clevercorner.relic.domain.daily.DailyBank
import com.clevercorner.relic.domain.daily.DailySession

/**
 * The saved dig's calendar entry: what the calendar and celebration show
 * after the dig is done, copied out so it survives the content changing.
 */
internal fun DailySession.toRecord(
    scheduledEpochDay: Long,
    completedAtMillis: Long = System.currentTimeMillis(),
): DailyRecordDto {
    val crop = challenge.composition.crop
    return DailyRecordDto(
        challengeId = challenge.id,
        contentVersion = challenge.version,
        scheduledEpochDay = scheduledEpochDay,
        completedAtMillis = completedAtMillis,
        kind = challenge.kind.name,
        title = challenge.title,
        completionNote = challenge.completionNote,
        subject = challenge.composition.subject,
        artId = challenge.composition.art.id,
        crop = listOf(crop.left, crop.top, crop.right, crop.bottom),
        hintsUsed = hintsUsed,
    )
}

/**
 * The unfinished digs saved besides [exceptKey], newest first, for the
 * "other digs" offer. A save whose challenge is gone (or changed version)
 * is skipped: it could not be opened anyway. Empty until the [bank] loads.
 */
internal fun DailySaveDto.otherDigs(bank: DailyBank?, today: Long, exceptKey: String): List<OtherDig> {
    val loaded = bank ?: return emptyList()
    return sessions.filterKeys { it != exceptKey }.mapNotNull { (key, dto) ->
        val title = loaded.challenge(dto.challengeId)?.takeIf { it.version == dto.contentVersion }?.title
            ?: return@mapNotNull null
        OtherDig(key, title, dto.scheduledEpochDay)
    }.filter { it.epochDay <= today }.sortedByDescending { it.epochDay }
}
