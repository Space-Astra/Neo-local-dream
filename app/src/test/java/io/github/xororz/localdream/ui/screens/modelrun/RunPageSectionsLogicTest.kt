package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunPageSectionsLogicTest {
    @Test
    fun resultBackendLabel_npuWhenNotRunningOnCpu() {
        assertEquals("NPU", resultBackendLabel(runOnCpu = false, useOpenCL = false))
        assertEquals("NPU", resultBackendLabel(runOnCpu = false, useOpenCL = true))
    }

    @Test
    fun resultBackendLabel_gpuWhenCpuBackendUsesOpenCl() {
        assertEquals("GPU", resultBackendLabel(runOnCpu = true, useOpenCL = true))
    }

    @Test
    fun resultBackendLabel_cpuWhenCpuBackendWithoutOpenCl() {
        assertEquals("CPU", resultBackendLabel(runOnCpu = true, useOpenCL = false))
    }

    @Test
    fun shouldSnapThumbStripToNewest_trueWhenParkedAtHead() {
        assertTrue(
            shouldSnapThumbStripToNewest(
                newestId = 42L,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
            ),
        )
        assertTrue(
            shouldSnapThumbStripToNewest(
                newestId = 42L,
                firstVisibleItemIndex = 1,
                firstVisibleItemScrollOffset = 0,
            ),
        )
    }

    @Test
    fun shouldSnapThumbStripToNewest_falseWithoutNewestItem() {
        assertFalse(
            shouldSnapThumbStripToNewest(
                newestId = null,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
            ),
        )
    }

    @Test
    fun shouldSnapThumbStripToNewest_falseWhenScrolledAwayFromHead() {
        assertFalse(
            shouldSnapThumbStripToNewest(
                newestId = 42L,
                firstVisibleItemIndex = 2,
                firstVisibleItemScrollOffset = 0,
            ),
        )
        assertFalse(
            shouldSnapThumbStripToNewest(
                newestId = 42L,
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 8,
            ),
        )
    }

    @Test
    fun shouldShowHistoryEmptyState_trueOnlyWhenEmptyAndRefreshSettled() {
        assertTrue(shouldShowHistoryEmptyState(itemCount = 0, refreshSettled = true))
    }

    @Test
    fun shouldShowHistoryEmptyState_falseWhileRefreshingOrWithItems() {
        assertFalse(shouldShowHistoryEmptyState(itemCount = 0, refreshSettled = false))
        assertFalse(shouldShowHistoryEmptyState(itemCount = 3, refreshSettled = true))
        assertFalse(shouldShowHistoryEmptyState(itemCount = 3, refreshSettled = false))
    }

    @Test
    fun isAllHistorySelected_falseWhenThereIsNothingToSelect() {
        assertFalse(isAllHistorySelected(totalCount = 0, selectedCount = 0))
    }

    @Test
    fun isAllHistorySelected_trueOnceEveryRowIsSelected() {
        assertTrue(isAllHistorySelected(totalCount = 3, selectedCount = 3))
        assertTrue(isAllHistorySelected(totalCount = 3, selectedCount = 4))
    }

    @Test
    fun isAllHistorySelected_falseForPartialSelection() {
        assertFalse(isAllHistorySelected(totalCount = 3, selectedCount = 2))
        assertFalse(isAllHistorySelected(totalCount = 3, selectedCount = 0))
    }
}
