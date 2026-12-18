package io.github.xororz.localdream.ui.screens.models

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListFilterTest {
    private fun model(
        id: String,
        name: String = id,
        description: String = "",
        installed: Boolean = false,
    ) = Model(
        id = id,
        name = name,
        description = description,
        baseUrl = "",
        isDownloaded = installed,
    )

    private val models = listOf(
        model("z_image_turbo", "Z-Image Turbo", "fast anime synthesis", installed = true),
        model("flux2_klein_base_4b", "FLUX.2 Klein Base 4B", "distilled base model"),
        model("illustrious_v17_dmd2", "Illustrious v17 DMD2", "SDXL anime checkpoint", installed = true),
    )

    @Test
    fun filterModels_emptyStateReturnsEverythingInOrder() {
        assertEquals(models, filterModels(models, ModelListFilterState()))
    }

    @Test
    fun filterModels_matchesNameIdAndDescriptionCaseInsensitively() {
        val byName = filterModels(models, ModelListFilterState(query = "  TURBO "))
        assertEquals(listOf("z_image_turbo"), byName.map { it.id })

        val byId = filterModels(models, ModelListFilterState(query = "KLEIN_BASE"))
        assertEquals(listOf("flux2_klein_base_4b"), byId.map { it.id })

        val byDescription = filterModels(models, ModelListFilterState(query = "checkpoint"))
        assertEquals(listOf("illustrious_v17_dmd2"), byDescription.map { it.id })

        assertTrue(filterModels(models, ModelListFilterState(query = "no-such-model")).isEmpty())
    }

    @Test
    fun filterModels_appliesInstallStatusChipsCombinedWithQuery() {
        val installed = filterModels(
            models,
            ModelListFilterState(installFilter = ModelInstallFilter.INSTALLED),
        )
        assertEquals(listOf("z_image_turbo", "illustrious_v17_dmd2"), installed.map { it.id })

        val downloadable = filterModels(
            models,
            ModelListFilterState(installFilter = ModelInstallFilter.DOWNLOADABLE),
        )
        assertEquals(listOf("flux2_klein_base_4b"), downloadable.map { it.id })

        val combined = filterModels(
            models,
            ModelListFilterState(query = "anime", installFilter = ModelInstallFilter.DOWNLOADABLE),
        )
        assertTrue(combined.isEmpty())
    }

    @Test
    fun architectureOptions_onlyOfferBucketsPresentOnThePage() {
        assertEquals(listOf(ModelArchFilter.ALL), architectureFilterOptions(emptyList()))
        val mixedPage = listOf(
            model("anima_a").copy(isAnima = true),
            model("sdxl_a").copy(isSdxl = true),
            model("sd15_a"),
            model("dit_a").copy(ditKind = "zimage"),
        )
        assertEquals(
            listOf(
                ModelArchFilter.ALL,
                ModelArchFilter.SD15,
                ModelArchFilter.SDXL,
                ModelArchFilter.ANIMA,
            ),
            architectureFilterOptions(mixedPage),
        )
        // DiT models are not SD1.5 even though they are not SDXL/Anima.
        assertEquals(listOf(ModelArchFilter.ALL), architectureFilterOptions(listOf(model("dit_a").copy(ditKind = "zimage"))))
    }

    @Test
    fun archFilter_matchesBucketsAndCombinesWithOtherFilters() {
        val mixedPage = listOf(
            model("anima_a", installed = true).copy(isAnima = true),
            model("sdxl_a").copy(isSdxl = true),
            model("sd15_a", installed = true),
            model("dit_a").copy(ditKind = "zimage"),
        )
        assertEquals(
            listOf("sdxl_a"),
            filterModels(mixedPage, ModelListFilterState(archFilter = ModelArchFilter.SDXL)).map { it.id },
        )
        assertEquals(
            listOf("anima_a"),
            filterModels(mixedPage, ModelListFilterState(archFilter = ModelArchFilter.ANIMA)).map { it.id },
        )
        assertEquals(
            listOf("sd15_a"),
            filterModels(mixedPage, ModelListFilterState(archFilter = ModelArchFilter.SD15)).map { it.id },
        )
        assertEquals(
            listOf("sd15_a"),
            filterModels(
                mixedPage,
                ModelListFilterState(
                    installFilter = ModelInstallFilter.INSTALLED,
                    archFilter = ModelArchFilter.SD15,
                ),
            ).map { it.id },
        )
    }

    @Test
    fun holder_pageAwareFilterFallsBackWhenArchChipIsMissingOnPage() {
        val holder = ModelListFilterStateHolder(ModelListFilterState(archFilter = ModelArchFilter.SDXL))
        val plainSd15Page = listOf(model("sd15_a"), model("sd15_b"))
        // SDXL is not offered on this page -> behaves as ALL, stored selection remains.
        assertEquals(2, holder.filteredForPage(plainSd15Page).size)
        assertEquals(ModelArchFilter.SDXL, holder.state.archFilter)

        val mixed = listOf(model("sdxl_a").copy(isSdxl = true), model("sd15_a"))
        assertEquals(listOf("sdxl_a"), holder.filteredForPage(mixed).map { it.id })
        holder.setArchFilter(ModelArchFilter.ALL)
        assertEquals(2, holder.filteredForPage(mixed).size)
    }

    @Test
    fun holder_updatesStateAndClears() {
        val holder = ModelListFilterStateHolder()
        assertFalse(holder.state.isActive)
        assertEquals(3, holder.filtered(models).size)

        holder.setQuery("flux")
        holder.setInstallFilter(ModelInstallFilter.DOWNLOADABLE)
        assertTrue(holder.state.isActive)
        assertEquals(listOf("flux2_klein_base_4b"), holder.filtered(models).map { it.id })

        holder.setInstallFilter(ModelInstallFilter.INSTALLED)
        assertTrue(holder.filtered(models).isEmpty())

        holder.clear()
        assertFalse(holder.state.isActive)
        assertEquals(3, holder.filtered(models).size)
    }
}
