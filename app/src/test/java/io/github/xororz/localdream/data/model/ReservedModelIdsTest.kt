package io.github.xororz.localdream.data.model

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReservedModelIdsTest {
    @Before
    fun resetCatalogIds() {
        ReservedModelIds.updateCatalogIds(emptySet())
    }

    @After
    fun clearCatalogIds() {
        ReservedModelIds.updateCatalogIds(emptySet())
    }

    @Test
    fun builtInIdsAreReservedCaseSensitivelyUnlessIgnoringCase() {
        val builtIns = listOf(
            "anima_base_v1_turbo",
            "z_image_turbo",
            "flux3_image_klein",
            "chilloutmixcpu",
        )
        builtIns.forEach { id ->
            assertTrue(id, ReservedModelIds.isReserved(id))
            assertTrue(id, ReservedModelIds.isReserved(id.uppercase(), ignoreCase = true))
            assertFalse(id, ReservedModelIds.isReserved(id.uppercase()))
        }
        assertFalse(ReservedModelIds.isReserved("my_custom_model"))
        assertFalse(ReservedModelIds.isReserved("my_custom_model", ignoreCase = true))
    }

    @Test
    fun catalogIdsAugmentReservedSetUntilReplaced() {
        ReservedModelIds.updateCatalogIds(setOf("remote_model"))
        assertTrue(ReservedModelIds.isReserved("remote_model"))
        assertTrue(ReservedModelIds.isReserved("REMOTE_MODEL", ignoreCase = true))
        assertFalse(ReservedModelIds.isReserved("REMOTE_MODEL"))

        ReservedModelIds.updateCatalogIds(emptySet())
        assertFalse(ReservedModelIds.isReserved("remote_model"))
        assertTrue(ReservedModelIds.isReserved("z_image_turbo"))
    }
}
