package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageLocationRulesTest {
    @Test
    fun parseLocationAcceptsOnlyExactEnumNamesAndDefaultsToInternal() {
        assertEquals(Location.INTERNAL, StorageLocationRules.parseLocation("INTERNAL"))
        assertEquals(Location.DOWNLOADS, StorageLocationRules.parseLocation("DOWNLOADS"))
        assertEquals(Location.INTERNAL, StorageLocationRules.parseLocation(null))
        assertEquals(Location.INTERNAL, StorageLocationRules.parseLocation(""))
        assertEquals(Location.INTERNAL, StorageLocationRules.parseLocation("downloads"))
        assertEquals(Location.INTERNAL, StorageLocationRules.parseLocation("UNKNOWN"))
    }

    @Test
    fun parsePendingMoveReturnsNullForMissingOrUnknownAndAcceptsExactNames() {
        assertNull(StorageLocationRules.parsePendingMove(null))
        assertNull(StorageLocationRules.parsePendingMove(""))
        assertNull(StorageLocationRules.parsePendingMove("downloads"))
        assertEquals(Location.INTERNAL, StorageLocationRules.parsePendingMove("INTERNAL"))
        assertEquals(Location.DOWNLOADS, StorageLocationRules.parsePendingMove("DOWNLOADS"))
    }

    @Test
    fun otherSwapsLocations() {
        assertEquals(Location.DOWNLOADS, StorageLocationRules.other(Location.INTERNAL))
        assertEquals(Location.INTERNAL, StorageLocationRules.other(Location.DOWNLOADS))
    }

    @Test
    fun ignoresCaseOnlyForDownloads() {
        assertFalse(StorageLocationRules.ignoresCase(Location.INTERNAL))
        assertTrue(StorageLocationRules.ignoresCase(Location.DOWNLOADS))
    }

    @Test
    fun choiceIsShownWhenPublicAvailableWithoutReadingLocation() {
        var locationReads = 0
        val shown = StorageLocationRules.isChoiceShown(publicAvailable = true) {
            locationReads++
            Location.INTERNAL
        }
        assertTrue(shown)
        assertEquals(0, locationReads)
        assertTrue(StorageLocationRules.isChoiceShown(publicAvailable = false) { Location.DOWNLOADS })
        assertFalse(StorageLocationRules.isChoiceShown(publicAvailable = false) { Location.INTERNAL })
    }

    @Test
    fun accessLostOnlyChecksAccessForDownloads() {
        var accessChecks = 0
        assertFalse(
            StorageLocationRules.isAccessLost(Location.INTERNAL) {
                accessChecks++
                false
            },
        )
        assertEquals(0, accessChecks)
        assertFalse(StorageLocationRules.isAccessLost(Location.DOWNLOADS) { true })
        assertTrue(StorageLocationRules.isAccessLost(Location.DOWNLOADS) { false })
    }

    @Test
    fun accessPollOutsideDownloadsForgetsHistoryWithoutCheckingAccess() {
        var accessChecks = 0
        val result = StorageLocationRules.reduceAccessPoll(Location.INTERNAL, seenBefore = true) {
            accessChecks++
            true
        }
        assertEquals(AccessPollResult(seenAccess = null, reportedAccess = null), result)
        assertEquals(0, accessChecks)
    }

    @Test
    fun firstAccessPollOnlyReportsMissingAccess() {
        val available = StorageLocationRules.reduceAccessPoll(Location.DOWNLOADS, seenBefore = null) { true }
        assertEquals(AccessPollResult(seenAccess = true, reportedAccess = null), available)
        val missing = StorageLocationRules.reduceAccessPoll(Location.DOWNLOADS, seenBefore = null) { false }
        assertEquals(AccessPollResult(seenAccess = false, reportedAccess = false), missing)
    }

    @Test
    fun laterAccessPollsReportOnlyChanges() {
        assertEquals(
            AccessPollResult(seenAccess = true, reportedAccess = null),
            StorageLocationRules.reduceAccessPoll(Location.DOWNLOADS, seenBefore = true) { true },
        )
        assertEquals(
            AccessPollResult(seenAccess = false, reportedAccess = false),
            StorageLocationRules.reduceAccessPoll(Location.DOWNLOADS, seenBefore = true) { false },
        )
        assertEquals(
            AccessPollResult(seenAccess = false, reportedAccess = null),
            StorageLocationRules.reduceAccessPoll(Location.DOWNLOADS, seenBefore = false) { false },
        )
        assertEquals(
            AccessPollResult(seenAccess = true, reportedAccess = true),
            StorageLocationRules.reduceAccessPoll(Location.DOWNLOADS, seenBefore = false) { true },
        )
    }
}
