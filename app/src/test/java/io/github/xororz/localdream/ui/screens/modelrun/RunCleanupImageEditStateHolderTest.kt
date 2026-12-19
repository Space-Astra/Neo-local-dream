package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private data class FakeEditRef(val uri: String)

class RunCleanupImageEditStateHolderTest {
    private fun holder() = RunCleanupImageEditStateHolder<
        String,
        String,
        String,
        FakeEditRef,
        String,
        >(referenceUri = { it.uri })

    private fun holderWithReadyBase() = holder().apply {
        beginCrop("source-uri")
        acceptCrop()
        onCropImageReady(bitmap = "cropped", rect = "crop-rect")
        markBaseImageEncoded()
    }

    private fun holderWithMaskAndDrawing() = holderWithReadyBase().apply {
        onDrawingSaved(sketchedBitmap = "sketched", drawingLayer = "drawing")
        acceptInpaint(
            mask = "mask",
            pathHistory = listOf("path-1", "path-2"),
            maskInverted = true,
        )
    }

    @Test
    fun initialState_isEmptyAndIdle() {
        val flow = holder()
        val state = flow.state

        assertNull(state.selectedImageUri)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.hasOriginalImageForStitch)
        assertNull(state.croppedBitmap)
        assertNull(state.drawingOverlayBitmap)
        assertNull(state.maskBitmap)
        assertFalse(state.isInpaintMode)
        assertNull(state.savedPathHistory)
        assertFalse(state.savedMaskInverted)
        assertNull(state.cropRect)
        assertFalse(state.showCropScreen)
        assertNull(state.imageUriForCrop)
        assertFalse(state.showInpaintScreen)
        assertFalse(state.showDrawScreen)
        assertTrue(state.references.isEmpty())
        assertFalse(state.referencesLoading)
        assertFalse(state.showReferenceEditMenu)

        assertFalse(state.hasSelectedImage)
        assertFalse(state.canUploadBaseImage)
        assertFalse(state.hasActiveMask)
        assertFalse(state.hasEditReferences)
        assertFalse(state.isReferenceStripVisible)
        assertFalse(state.hasCroppedImage)
        assertFalse(state.canEditMask)
        assertTrue(state.canAddReferences)
    }

    @Test
    fun beginCrop_opensEditorWithPendingUriWithoutSelectingItYet() {
        val flow = holderWithReadyBase()

        flow.beginCrop("new-uri")

        val state = flow.state
        assertTrue(state.showCropScreen)
        assertEquals("new-uri", state.imageUriForCrop)
        assertEquals("source-uri", state.selectedImageUri)
        assertEquals("cropped", state.croppedBitmap)
        assertTrue(state.base64EncodeDone)
    }

    @Test
    fun acceptCrop_selectsPickedUriAndMarksRealOriginalForStitching() {
        val flow = holder()
        flow.beginCrop("picked-uri")

        val sourceUri = flow.acceptCrop()

        assertEquals("picked-uri", sourceUri)
        val state = flow.state
        assertFalse(state.showCropScreen)
        assertNull(state.imageUriForCrop)
        assertEquals("picked-uri", state.selectedImageUri)
        assertTrue(state.hasOriginalImageForStitch)
        assertTrue(state.hasSelectedImage)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.canUploadBaseImage)
    }

    @Test
    fun cancelCrop_discardsPendingPickAndSelectionButKeepsPreparedBaseState() {
        val flow = holderWithReadyBase()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        flow.beginCrop("second-uri")

        flow.cancelCrop()

        val state = flow.state
        assertFalse(state.showCropScreen)
        assertNull(state.imageUriForCrop)
        assertNull(state.selectedImageUri)
        assertFalse(state.hasOriginalImageForStitch)
        // Existing fields are intentionally untouched by cancel, matching the screen's old state writes.
        assertEquals("cropped", state.croppedBitmap)
        assertEquals("crop-rect", state.cropRect)
        assertTrue(state.base64EncodeDone)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun cropPreparation_clearsEncodingUntilPayloadIsMarkedReady() {
        val flow = holderWithReadyBase()

        flow.beginEncodingBaseImage()
        assertFalse(flow.state.base64EncodeDone)
        assertTrue(flow.state.hasSelectedImage)
        assertFalse(flow.state.canUploadBaseImage)

        flow.onCropImageReady(bitmap = "new-cropped", rect = "new-rect")
        assertEquals("new-cropped", flow.state.croppedBitmap)
        assertEquals("new-rect", flow.state.cropRect)
        assertNull(flow.state.drawingOverlayBitmap)
        assertFalse(flow.state.base64EncodeDone)

        flow.markBaseImageEncoded()
        assertTrue(flow.state.base64EncodeDone)
        assertTrue(flow.state.canUploadBaseImage)
        assertTrue(flow.state.isReferenceStripVisible)
        assertTrue(flow.state.hasCroppedImage)
    }

    @Test
    fun cropReady_clearsOnlyStaleDrawingOverlay() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))

        flow.onCropImageReady(bitmap = "replacement", rect = "replacement-rect")

        val state = flow.state
        assertEquals("replacement", state.croppedBitmap)
        assertEquals("replacement-rect", state.cropRect)
        assertNull(state.drawingOverlayBitmap)
        // Crop readiness does not touch the mask or references.
        assertEquals("mask", state.maskBitmap)
        assertTrue(state.isInpaintMode)
        assertEquals(listOf("path-1", "path-2"), state.savedPathHistory)
        assertTrue(state.savedMaskInverted)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun cropFailure_dropsOptimisticBaseButLeavesMaskAndReferencesUntouched() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        flow.beginEncodingBaseImage()

        flow.onCropFailed()

        val state = flow.state
        assertNull(state.selectedImageUri)
        assertNull(state.croppedBitmap)
        assertNull(state.drawingOverlayBitmap)
        assertNull(state.cropRect)
        assertFalse(state.hasOriginalImageForStitch)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.hasSelectedImage)
        assertFalse(state.canUploadBaseImage)
        assertEquals("mask", state.maskBitmap)
        assertTrue(state.isInpaintMode)
        assertEquals(listOf("path-1", "path-2"), state.savedPathHistory)
        assertTrue(state.savedMaskInverted)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun beginReplacingWithImg2img_clearsEncodingWhileKeepingOldSelection() {
        val flow = holderWithReadyBase()

        flow.beginReplacingWithImg2img()

        val state = flow.state
        assertEquals("source-uri", state.selectedImageUri)
        assertEquals("cropped", state.croppedBitmap)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.canUploadBaseImage)
        assertTrue(state.hasSelectedImage)
    }

    @Test
    fun onImg2imgImageReady_publishesSyntheticSourceAndConvertedBitmap() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        flow.beginReplacingWithImg2img()

        flow.onImg2imgImageReady(
            uri = "file:///cache/tmp.txt",
            bitmap = "converted",
            rect = "full-rect",
        )

        val state = flow.state
        assertEquals("file:///cache/tmp.txt", state.selectedImageUri)
        assertEquals("converted", state.croppedBitmap)
        assertEquals("full-rect", state.cropRect)
        assertNull(state.drawingOverlayBitmap)
        assertFalse(state.hasOriginalImageForStitch)
        assertTrue(state.base64EncodeDone)
        assertTrue(state.canUploadBaseImage)
        // The converted bitmap keeps unrelated mask/reference state untouched.
        assertEquals("mask", state.maskBitmap)
        assertTrue(state.isInpaintMode)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun onImg2imgFailed_clearsBaseCoordinatesAndEncoding() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        flow.beginReplacingWithImg2img()

        flow.onImg2imgFailed()

        val state = flow.state
        assertFalse(state.base64EncodeDone)
        assertNull(state.selectedImageUri)
        assertNull(state.croppedBitmap)
        assertNull(state.drawingOverlayBitmap)
        assertNull(state.cropRect)
        assertFalse(state.hasOriginalImageForStitch)
        assertFalse(state.hasSelectedImage)
        assertFalse(state.canUploadBaseImage)
        assertEquals("mask", state.maskBitmap)
        assertTrue(state.isInpaintMode)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun openInpaintEditor_withoutCroppedBase_isRejected() {
        val flow = holder()

        assertFalse(flow.openInpaintEditor())
        assertFalse(flow.openInpaintEditor(requireExistingMask = true))
        assertFalse(flow.state.showInpaintScreen)
    }

    @Test
    fun openInpaintEditor_withBase_opensForCreationButNeedsMaskForEditing() {
        val flow = holderWithReadyBase()

        assertFalse(flow.openInpaintEditor(requireExistingMask = true))
        assertFalse(flow.state.showInpaintScreen)
        assertTrue(flow.openInpaintEditor())
        assertTrue(flow.state.showInpaintScreen)

        flow.cancelInpaintEditor()
        assertFalse(flow.state.showInpaintScreen)

        flow.acceptInpaint(mask = "mask", pathHistory = listOf("p"), maskInverted = false)
        assertTrue(flow.openInpaintEditor(requireExistingMask = true))
        assertTrue(flow.state.showInpaintScreen)
    }

    @Test
    fun cancelInpaintEditor_closesDialogAndKeepsExistingMask() {
        val flow = holderWithMaskAndDrawing()
        assertTrue(flow.openInpaintEditor(requireExistingMask = true))

        flow.cancelInpaintEditor()

        val state = flow.state
        assertFalse(state.showInpaintScreen)
        assertEquals("mask", state.maskBitmap)
        assertTrue(state.isInpaintMode)
        assertEquals(listOf("path-1", "path-2"), state.savedPathHistory)
        assertTrue(state.savedMaskInverted)
    }

    @Test
    fun acceptInpaint_storesMaskHistoryAndInversion() {
        val flow = holderWithReadyBase()

        flow.acceptInpaint(
            mask = "new-mask",
            pathHistory = listOf("stroke-1", "stroke-2"),
            maskInverted = true,
        )

        val state = flow.state
        assertFalse(state.showInpaintScreen)
        assertTrue(state.isInpaintMode)
        assertEquals("new-mask", state.maskBitmap)
        assertEquals(listOf("stroke-1", "stroke-2"), state.savedPathHistory)
        assertTrue(state.savedMaskInverted)
        assertEquals("cropped", state.croppedBitmap)
        assertTrue(state.base64EncodeDone)
        assertTrue(state.hasActiveMask)
        assertTrue(state.canEditMask)
    }

    @Test
    fun onInpaintFailed_dropsMaskHistoryAndModeButKeepsBaseEncoding() {
        val flow = holderWithReadyBase()
        flow.acceptInpaint(
            mask = "new-mask",
            pathHistory = listOf("stroke-1"),
            maskInverted = true,
        )

        flow.onInpaintFailed()

        val state = flow.state
        assertFalse(state.isInpaintMode)
        assertNull(state.maskBitmap)
        assertNull(state.savedPathHistory)
        assertFalse(state.savedMaskInverted)
        assertFalse(state.hasActiveMask)
        assertFalse(state.canEditMask)
        assertEquals("cropped", state.croppedBitmap)
        assertEquals("source-uri", state.selectedImageUri)
        assertTrue(state.base64EncodeDone)
    }

    @Test
    fun clearMask_removesOnlyMaskData() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))

        flow.clearMask()

        val state = flow.state
        assertNull(state.maskBitmap)
        assertFalse(state.isInpaintMode)
        assertNull(state.savedPathHistory)
        assertFalse(state.savedMaskInverted)
        assertFalse(state.hasActiveMask)
        assertFalse(state.canEditMask)
        assertEquals("sketched", state.croppedBitmap)
        assertEquals("drawing", state.drawingOverlayBitmap)
        assertEquals("crop-rect", state.cropRect)
        assertEquals("source-uri", state.selectedImageUri)
        assertTrue(state.base64EncodeDone)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun openDrawEditor_withoutCroppedBase_isRejected() {
        val flow = holder()

        assertFalse(flow.openDrawEditor())
        assertFalse(flow.state.showDrawScreen)
    }

    @Test
    fun openAndCancelDrawEditor_onlyToggleVisibility() {
        val flow = holderWithMaskAndDrawing()
        assertFalse(flow.state.showDrawScreen)

        assertTrue(flow.openDrawEditor())
        assertTrue(flow.state.showDrawScreen)

        flow.cancelDrawEditor()
        assertFalse(flow.state.showDrawScreen)
        assertEquals("sketched", flow.state.croppedBitmap)
        assertEquals("drawing", flow.state.drawingOverlayBitmap)
        assertEquals("mask", flow.state.maskBitmap)
    }

    @Test
    fun onDrawingSaved_replacesCroppedBitmapAndDrawingOverlay() {
        val flow = holderWithMaskAndDrawing()
        flow.openDrawEditor()

        flow.onDrawingSaved(sketchedBitmap = "sketched-2", drawingLayer = "merged-layer")

        val state = flow.state
        assertFalse(state.showDrawScreen)
        assertEquals("sketched-2", state.croppedBitmap)
        assertEquals("merged-layer", state.drawingOverlayBitmap)
        assertEquals("crop-rect", state.cropRect)
        assertEquals("source-uri", state.selectedImageUri)
        assertTrue(state.base64EncodeDone)
        assertEquals("mask", state.maskBitmap)
        assertTrue(state.isInpaintMode)
    }

    @Test
    fun referenceMenu_opensAndDismissesIndependently() {
        val flow = holder()

        flow.openReferenceEditMenu()
        assertTrue(flow.state.showReferenceEditMenu)

        flow.dismissReferenceEditMenu()
        assertFalse(flow.state.showReferenceEditMenu)
    }

    @Test
    fun beginAddingReferences_claimsSlotAndDedupesAgainstExistingAndWithinBatch() {
        val flow = holder()
        flow.appendReferences(listOf(FakeEditRef("a")))

        val selected = flow.beginAddingReferences(listOf("b", "a", "c", "b"))

        assertEquals(listOf("b", "c"), selected)
        val loading = flow.state
        assertTrue(loading.referencesLoading)
        assertFalse(loading.canAddReferences)
        assertEquals(listOf(FakeEditRef("a")), loading.references)
        assertTrue(loading.isReferenceStripVisible)

        // A concurrent picker callback is ignored while the claimed batch decodes.
        assertNull(flow.beginAddingReferences(listOf("d")))

        flow.appendReferences(listOf(FakeEditRef("b"), FakeEditRef("c")))
        flow.finishAddingReferences()
        val done = flow.state
        assertFalse(done.referencesLoading)
        assertTrue(done.canAddReferences)
        assertEquals(
            listOf(FakeEditRef("a"), FakeEditRef("b"), FakeEditRef("c")),
            done.references,
        )
        assertTrue(done.hasEditReferences)
    }

    @Test
    fun beginAddingReferences_returnsNullWhenNothingToAdd() {
        val flow = holder()
        assertNull(flow.beginAddingReferences(emptyList()))
        assertFalse(flow.state.referencesLoading)

        flow.appendReferences(listOf(FakeEditRef("a")))
        assertNull(flow.beginAddingReferences(listOf("a", "a")))
        assertFalse(flow.state.referencesLoading)
        assertTrue(flow.state.hasEditReferences)
        assertTrue(flow.state.isReferenceStripVisible)
    }

    @Test
    fun appendReferences_ignoresEmptyResultAndKeepsEarlierRounds() {
        val flow = holder()
        flow.appendReferences(listOf(FakeEditRef("a")))

        flow.appendReferences(emptyList())
        flow.appendReferences(listOf(FakeEditRef("b")))

        assertEquals(listOf(FakeEditRef("a"), FakeEditRef("b")), flow.state.references)
    }

    @Test
    fun finishAddingReferences_releasesSlotAfterFailureWithoutAddingAnything() {
        val flow = holder()
        flow.appendReferences(listOf(FakeEditRef("a")))
        assertEquals(listOf("b"), flow.beginAddingReferences(listOf("b")))

        flow.finishAddingReferences()

        assertFalse(flow.state.referencesLoading)
        assertTrue(flow.state.canAddReferences)
        assertEquals(listOf(FakeEditRef("a")), flow.state.references)
    }

    @Test
    fun removeReferenceAt_dropsOnlyTheMatchingIndexAndIgnoresStaleIndices() {
        val flow = holder()
        flow.appendReferences(
            listOf(FakeEditRef("a"), FakeEditRef("b"), FakeEditRef("c")),
        )

        flow.removeReferenceAt(1)
        assertEquals(listOf(FakeEditRef("a"), FakeEditRef("c")), flow.state.references)

        flow.removeReferenceAt(-1)
        flow.removeReferenceAt(2)
        assertEquals(listOf(FakeEditRef("a"), FakeEditRef("c")), flow.state.references)
    }

    @Test
    fun referenceDedupe_projectsReferenceToItsUri() {
        val flow = RunCleanupImageEditStateHolder<
            String,
            String,
            String,
            FakeEditRef,
            String,
            >(referenceUri = { it.uri })
        flow.appendReferences(listOf(FakeEditRef("u1")))

        val selected = flow.beginAddingReferences(listOf("u1", "u2"))

        assertEquals(listOf("u2"), selected)
    }

    @Test
    fun referenceStripVisibility_tracksReadyBaseReferencesAndDecoding() {
        val flow = holder()
        assertFalse(flow.state.isReferenceStripVisible)

        flow.beginCrop("source")
        flow.acceptCrop()
        // Selected but not yet encoded: not ready for upload, so the strip stays hidden.
        assertTrue(flow.state.hasSelectedImage)
        assertFalse(flow.state.canUploadBaseImage)
        assertFalse(flow.state.isReferenceStripVisible)

        flow.markBaseImageEncoded()
        assertTrue(flow.state.isReferenceStripVisible)
        flow.clearBaseImage()
        assertFalse(flow.state.isReferenceStripVisible)

        // A decoding batch makes the strip visible even before the first reference lands.
        assertEquals(listOf("ref-a"), flow.beginAddingReferences(listOf("ref-a")))
        assertTrue(flow.state.referencesLoading)
        assertTrue(flow.state.isReferenceStripVisible)
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        flow.finishAddingReferences()
        assertTrue(flow.state.isReferenceStripVisible)
        assertTrue(flow.state.hasEditReferences)
    }

    @Test
    fun clearBaseImage_dropsBaseMaskAndDrawingButKeepsReferences() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        flow.openReferenceEditMenu()
        flow.finishAddingReferences()

        flow.clearBaseImage()

        val state = flow.state
        assertNull(state.selectedImageUri)
        assertNull(state.croppedBitmap)
        assertNull(state.drawingOverlayBitmap)
        assertNull(state.maskBitmap)
        assertFalse(state.isInpaintMode)
        assertNull(state.cropRect)
        assertNull(state.savedPathHistory)
        assertFalse(state.savedMaskInverted)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.hasOriginalImageForStitch)
        assertFalse(state.hasSelectedImage)
        assertFalse(state.canUploadBaseImage)
        assertFalse(state.hasActiveMask)
        assertFalse(state.canEditMask)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
        assertTrue(state.showReferenceEditMenu)
        assertTrue(state.hasEditReferences)
        assertTrue(state.isReferenceStripVisible)
    }

    @Test
    fun clearImg2imgState_clearsBaseAndReferences() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a"), FakeEditRef("ref-b")))

        flow.clearImg2imgState()

        val state = flow.state
        assertNull(state.selectedImageUri)
        assertNull(state.croppedBitmap)
        assertNull(state.drawingOverlayBitmap)
        assertNull(state.maskBitmap)
        assertFalse(state.isInpaintMode)
        assertNull(state.cropRect)
        assertNull(state.savedPathHistory)
        assertFalse(state.savedMaskInverted)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.hasOriginalImageForStitch)
        assertTrue(state.references.isEmpty())
        assertFalse(state.hasEditReferences)
        assertFalse(state.isReferenceStripVisible)
    }

    @Test
    fun clearBaseImageIfCanvasChanged_ignoresNonDitAndMissingDimensions() {
        val flow = holderWithReadyBase()
        val before = flow.state

        assertFalse(
            flow.clearBaseImageIfCanvasChanged(
                isDit = false,
                baseWidth = 512,
                baseHeight = 512,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertEquals(before, flow.state)

        assertFalse(
            flow.clearBaseImageIfCanvasChanged(
                isDit = true,
                baseWidth = null,
                baseHeight = 512,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertEquals(before, flow.state)

        val empty = holder()
        assertFalse(
            empty.clearBaseImageIfCanvasChanged(
                isDit = true,
                baseWidth = 512,
                baseHeight = 512,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
    }

    @Test
    fun clearBaseImageIfCanvasChanged_keepsMatchingDitCanvasIntact() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))
        val before = flow.state

        val cleared = flow.clearBaseImageIfCanvasChanged(
            isDit = true,
            baseWidth = 1024,
            baseHeight = 576,
            canvasWidth = 1024,
            canvasHeight = 576,
        )

        assertFalse(cleared)
        assertEquals(before, flow.state)
    }

    @Test
    fun clearBaseImageIfCanvasChanged_clearsBaseForDimensionChangeAndKeepsReferences() {
        val flow = holderWithMaskAndDrawing()
        flow.appendReferences(listOf(FakeEditRef("ref-a")))

        val cleared = flow.clearBaseImageIfCanvasChanged(
            isDit = true,
            baseWidth = 512,
            baseHeight = 512,
            canvasWidth = 1024,
            canvasHeight = 768,
        )

        assertTrue(cleared)
        val state = flow.state
        assertNull(state.selectedImageUri)
        assertNull(state.croppedBitmap)
        assertNull(state.drawingOverlayBitmap)
        assertNull(state.maskBitmap)
        assertFalse(state.isInpaintMode)
        assertNull(state.cropRect)
        assertNull(state.savedPathHistory)
        assertFalse(state.savedMaskInverted)
        assertFalse(state.base64EncodeDone)
        assertFalse(state.hasOriginalImageForStitch)
        assertEquals(listOf(FakeEditRef("ref-a")), state.references)
    }

    @Test
    fun clearBaseImageIfCanvasChanged_clearsBaseForHeightOnlyChange() {
        val flow = holderWithReadyBase()

        val cleared = flow.clearBaseImageIfCanvasChanged(
            isDit = true,
            baseWidth = 768,
            baseHeight = 768,
            canvasWidth = 768,
            canvasHeight = 1024,
        )

        assertTrue(cleared)
        assertNull(flow.state.croppedBitmap)
        assertNull(flow.state.selectedImageUri)
    }

    @Test
    fun derivedFlags_distinguishEncodedUploadMaskActivityAndEditability() {
        val flow = holder()
        flow.beginCrop("source")
        flow.acceptCrop()
        flow.onCropImageReady(bitmap = "cropped", rect = "rect")
        flow.markBaseImageEncoded()
        assertTrue(flow.state.hasSelectedImage)
        assertTrue(flow.state.canUploadBaseImage)
        assertTrue(flow.state.hasCroppedImage)
        assertFalse(flow.state.hasActiveMask)
        assertFalse(flow.state.canEditMask)

        flow.acceptInpaint(mask = "mask", pathHistory = emptyList(), maskInverted = false)
        assertTrue(flow.state.hasActiveMask)
        assertTrue(flow.state.canEditMask)

        flow.clearMask()
        flow.onDrawingSaved(sketchedBitmap = "sketched", drawingLayer = "layer")
        assertEquals("sketched", flow.state.croppedBitmap)
        assertEquals("layer", flow.state.drawingOverlayBitmap)
        assertFalse(flow.state.hasActiveMask)
        assertFalse(flow.state.canEditMask)
    }
}
