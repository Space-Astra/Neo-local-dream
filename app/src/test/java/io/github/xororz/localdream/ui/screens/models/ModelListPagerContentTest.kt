package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListPagerContentTest {
    private fun model(
        id: String,
        installed: Boolean = false,
        sdxl: Boolean = false,
        anima: Boolean = false,
    ) = Model(
        id = id,
        name = id,
        description = "",
        baseUrl = "",
        isDownloaded = installed,
        isSdxl = sdxl,
        isAnima = anima,
    )

    @Test
    fun deriveModelListPageSpec_filtersModelsAndFallsBackArchWhenChipIsAbsent() {
        val sd15Page = listOf(
            model("sd15_a", installed = true),
            model("sd15_b"),
        )
        val sdxlSelected = ModelListFilterState(archFilter = ModelArchFilter.SDXL)

        val spec = deriveModelListPageSpec(
            page = 0,
            allModels = sd15Page,
            filterState = sdxlSelected,
            remoteActive = false,
            ditSupported = false,
        )

        assertEquals(listOf(ModelArchFilter.ALL, ModelArchFilter.SD15), spec.archOptions)
        assertEquals(ModelArchFilter.ALL, spec.effectiveArch)
        assertEquals(listOf("sd15_a", "sd15_b"), spec.models.map { it.id })
        // The stored selection is not rewritten by page derivation.
        assertEquals(ModelArchFilter.SDXL, sdxlSelected.archFilter)

        val mixedPage = listOf(
            model("sdxl_a", sdxl = true),
            model("sd15_a"),
            model("anima_a", anima = true, installed = true),
        )
        val filtered = deriveModelListPageSpec(
            page = 0,
            allModels = mixedPage,
            filterState = ModelListFilterState(
                query = "a",
                installFilter = ModelInstallFilter.INSTALLED,
                archFilter = ModelArchFilter.ANIMA,
            ),
            remoteActive = false,
            ditSupported = false,
        )
        assertEquals(
            listOf(ModelArchFilter.ALL, ModelArchFilter.SD15, ModelArchFilter.SDXL, ModelArchFilter.ANIMA),
            filtered.archOptions,
        )
        assertEquals(ModelArchFilter.ANIMA, filtered.effectiveArch)
        assertEquals(listOf("anima_a"), filtered.models.map { it.id })
    }

    @Test
    fun deriveModelListPageSpec_showsOneAddCardPerLocalPageAndGatesDitOnSupport() {
        val models = listOf(model("sd15_a"))

        val page0 = deriveModelListPageSpec(0, models, ModelListFilterState(), remoteActive = false, ditSupported = false)
        assertTrue(page0.showCustomModelCard)
        assertFalse(page0.showCustomNpuCard)
        assertFalse(page0.showCustomDitCard)

        val page1 = deriveModelListPageSpec(1, models, ModelListFilterState(), remoteActive = false, ditSupported = false)
        assertFalse(page1.showCustomModelCard)
        assertTrue(page1.showCustomNpuCard)
        assertFalse(page1.showCustomDitCard)

        val page2Unsupported = deriveModelListPageSpec(
            2,
            models,
            ModelListFilterState(),
            remoteActive = false,
            ditSupported = false,
        )
        assertFalse(page2Unsupported.showCustomModelCard)
        assertFalse(page2Unsupported.showCustomNpuCard)
        assertFalse(page2Unsupported.showCustomDitCard)

        val page2Supported = deriveModelListPageSpec(
            2,
            models,
            ModelListFilterState(),
            remoteActive = false,
            ditSupported = true,
        )
        assertFalse(page2Supported.showCustomModelCard)
        assertFalse(page2Supported.showCustomNpuCard)
        assertTrue(page2Supported.showCustomDitCard)
    }

    @Test
    fun deriveModelListPageSpec_hidesAllAddCardsInRemoteMode() {
        val remoteFilter = ModelListFilterState(query = "nomatch")

        for (page in 0..2) {
            val spec = deriveModelListPageSpec(
                page = page,
                allModels = listOf(model("sd15_a")),
                filterState = remoteFilter,
                remoteActive = true,
                ditSupported = true,
            )
            assertFalse(spec.showCustomModelCard)
            assertFalse(spec.showCustomNpuCard)
            assertFalse(spec.showCustomDitCard)
            assertTrue(spec.models.isEmpty())
        }
    }
}
