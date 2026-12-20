package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.Resolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RunCoreSessionStateHolderTest {
    @Test
    fun initialState_hasNotConsumedGalleryHandoff() {
        val holder = RunCoreSessionStateHolder()

        assertEquals(RunCoreSessionState(), holder.state)
        assertFalse(holder.state.galleryHandoffConsumed)
    }

    @Test
    fun claimGalleryHandoff_beforeInitialization_waitsWithoutConsuming() {
        val holder = RunCoreSessionStateHolder()
        val initial = holder.state

        assertFalse(
            holder.claimGalleryHandoff(
                action = GalleryRunAction.REPRODUCE,
                historyId = 42L,
                initialized = false,
            ),
        )
        assertSame(initial, holder.state)

        assertTrue(
            holder.claimGalleryHandoff(
                action = GalleryRunAction.REPRODUCE,
                historyId = 42L,
                initialized = true,
            ),
        )
        assertTrue(holder.state.galleryHandoffConsumed)
    }

    @Test
    fun claimGalleryHandoff_noneOrMissingHistoryId_isIgnoredWithoutConsuming() {
        val holder = RunCoreSessionStateHolder()
        val initial = holder.state

        assertFalse(holder.claimGalleryHandoff(GalleryRunAction.NONE, 7L, initialized = true))
        assertFalse(holder.claimGalleryHandoff(GalleryRunAction.REPRODUCE, -1L, initialized = true))
        assertFalse(holder.claimGalleryHandoff(GalleryRunAction.EDIT, -1L, initialized = true))
        assertSame(initial, holder.state)

        // Zero is still a valid persisted history id and proves the rejected
        // requests above did not consume the one-shot claim.
        assertTrue(holder.claimGalleryHandoff(GalleryRunAction.EDIT, 0L, initialized = true))
        assertTrue(holder.state.galleryHandoffConsumed)
    }

    @Test
    fun claimGalleryHandoff_historyActions_areConsumedAtMostOnce() {
        for (action in listOf(GalleryRunAction.REPRODUCE, GalleryRunAction.EDIT)) {
            val holder = RunCoreSessionStateHolder()

            assertTrue(holder.claimGalleryHandoff(action, 99L, initialized = true))
            val claimed = holder.state
            assertFalse(holder.claimGalleryHandoff(action, 99L, initialized = true))
            assertFalse(holder.claimGalleryHandoff(action, 100L, initialized = true))
            assertTrue(claimed.galleryHandoffConsumed)
            assertSame(claimed, holder.state)
        }
    }

    @Test
    fun claimGalleryHandoff_ultrafix_usesStagedFileInsteadOfHistoryId() {
        val holder = RunCoreSessionStateHolder()

        assertFalse(holder.claimGalleryHandoff(GalleryRunAction.ULTRAFIX, -1L, initialized = false))
        assertTrue(holder.claimGalleryHandoff(GalleryRunAction.ULTRAFIX, -1L, initialized = true))
        assertFalse(holder.claimGalleryHandoff(GalleryRunAction.ULTRAFIX, -1L, initialized = true))
        assertFalse(holder.claimGalleryHandoff(GalleryRunAction.REPRODUCE, 5L, initialized = true))
        assertTrue(holder.state.galleryHandoffConsumed)
    }

    @Test
    fun shouldScanRunCoreResolutionCatalog_onlyAcceptsClassicLocalPatchModels() {
        assertTrue(
            shouldScanRunCoreResolutionCatalog(
                runOnCpu = false,
                usesFixedCanvas = false,
                isDit = false,
            ),
        )
        assertFalse(
            shouldScanRunCoreResolutionCatalog(
                runOnCpu = true,
                usesFixedCanvas = false,
                isDit = false,
            ),
        )
        assertFalse(
            shouldScanRunCoreResolutionCatalog(
                runOnCpu = null,
                usesFixedCanvas = false,
                isDit = false,
            ),
        )
        assertFalse(
            shouldScanRunCoreResolutionCatalog(
                runOnCpu = false,
                usesFixedCanvas = true,
                isDit = false,
            ),
        )
        assertFalse(
            shouldScanRunCoreResolutionCatalog(
                runOnCpu = false,
                usesFixedCanvas = false,
                isDit = true,
            ),
        )
    }

    @Test
    fun buildRunCoreResolutionCatalog_prependsBaseThenKeepsFirstPerDimensionPair() {
        val catalog = buildRunCoreResolutionCatalog(
            listOf(
                Resolution(512, 512),
                Resolution(768, 512),
                Resolution(512, 768),
                Resolution(768, 512),
                Resolution(1024, 1024),
            ),
        )

        assertEquals(
            listOf(
                Resolution(512, 512),
                Resolution(768, 512),
                Resolution(512, 768),
                Resolution(1024, 1024),
            ),
            catalog,
        )
    }

    @Test
    fun buildRunCoreResolutionCatalog_withoutPatchesUsesBaseAndSupportsOverride() {
        assertEquals(
            listOf(Resolution(512, 512)),
            buildRunCoreResolutionCatalog(emptyList()),
        )
        assertEquals(
            listOf(Resolution(640, 640), Resolution(768, 512)),
            buildRunCoreResolutionCatalog(
                patchResolutions = listOf(Resolution(768, 512)),
                baseResolution = Resolution(640, 640),
            ),
        )
    }

    @Test
    fun resolveAllowedRunCoreRemoteSizes_onlyQueriesHostForClassicRemoteModels() {
        val base = Resolution(512, 512)
        val hostPatch = Resolution(768, 512)

        for (isRemote in listOf(false, true)) {
            for (usesFixedCanvas in listOf(false, true)) {
                for (runOnCpu in listOf(false, true)) {
                    for (isDit in listOf(false, true)) {
                        var hostQueries = 0
                        val result = resolveAllowedRunCoreRemoteSizes(
                            isRemote = isRemote,
                            usesFixedCanvas = usesFixedCanvas,
                            runOnCpu = runOnCpu,
                            isDit = isDit,
                            hostResolutions = {
                                hostQueries++
                                listOf(hostPatch)
                            },
                        )
                        val expectedAllowed =
                            isRemote && !usesFixedCanvas && !runOnCpu && !isDit
                        assertEquals(
                            "remote=$isRemote fixed=$usesFixedCanvas cpu=$runOnCpu dit=$isDit",
                            if (expectedAllowed) listOf(base, hostPatch) else null,
                            result,
                        )
                        assertEquals(
                            "host query count for remote=$isRemote fixed=$usesFixedCanvas cpu=$runOnCpu dit=$isDit",
                            if (expectedAllowed) 1 else 0,
                            hostQueries,
                        )
                    }
                }
            }
        }
        assertNull(
            resolveAllowedRunCoreRemoteSizes(
                isRemote = false,
                usesFixedCanvas = false,
                runOnCpu = false,
                isDit = false,
                hostResolutions = { error("host catalog must stay lazy") },
            ),
        )
    }
}
