package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.Location

internal data class AccessPollResult(
    val seenAccess: Boolean?,
    val reportedAccess: Boolean?,
)

/**
 * Pure storage-location preference, case-sensitivity and access-poll rules.
 */
internal object StorageLocationRules {
    fun parseLocation(raw: String?): Location = Location.entries.firstOrNull { it.name == raw } ?: Location.INTERNAL

    fun parsePendingMove(raw: String?): Location? = Location.entries.firstOrNull { it.name == raw }

    fun other(location: Location): Location = when (location) {
        Location.INTERNAL -> Location.DOWNLOADS
        Location.DOWNLOADS -> Location.INTERNAL
    }

    fun ignoresCase(location: Location): Boolean = location == Location.DOWNLOADS

    fun isChoiceShown(publicAvailable: Boolean, location: () -> Location): Boolean = publicAvailable || location() == Location.DOWNLOADS

    fun isAccessLost(location: Location, hasAllFilesAccess: () -> Boolean): Boolean = location == Location.DOWNLOADS && !hasAllFilesAccess()

    /**
     * Reduces one access poll: clears the remembered state outside Download/,
     * otherwise remembers the current value and reports only a change (the
     * first poll reports only missing access).
     */
    fun reduceAccessPoll(
        location: Location,
        seenBefore: Boolean?,
        hasAccessNow: () -> Boolean,
    ): AccessPollResult {
        if (location != Location.DOWNLOADS) {
            return AccessPollResult(seenAccess = null, reportedAccess = null)
        }
        val now = hasAccessNow()
        val changed = if (seenBefore == null) !now else seenBefore != now
        return AccessPollResult(
            seenAccess = now,
            reportedAccess = now.takeIf { changed },
        )
    }
}
