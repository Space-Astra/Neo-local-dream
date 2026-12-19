package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.pager.PagerState
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.screens.PromptFieldController
import io.github.xororz.localdream.ui.screens.bitmapToBase64Jpeg
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Injectable UltraFix launch flow: resolves a pure [UltrafixLaunchPlan],
 * records its template, writes the base image to ultrafix.txt (leaving any
 * pending img2img selection in tmp.txt untouched) and starts the foreground
 * service. Returns the launch job, or null when no result image is displayed.
 */
internal class RunGenStartUltrafixLauncher(
    private val context: Context,
    private val scope: CoroutineScope,
    private val generation: RunGenerationStateHolder,
    private val resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    private val parameters: GenerationParameterStateHolder,
    private val promptField: PromptFieldController,
    private val negativePromptField: PromptFieldController,
    private val pagerState: PagerState,
) {
    fun start(backendHost: String, failureMessage: String): Job? {
        val baseBitmap = resultFlow.state.currentImage ?: return null
        val plan = planUltrafixLaunch(
            parameters = parameters.state,
            ultrafix = parameters.ultrafixState,
            promptText = promptField.text,
            negativePromptText = negativePromptField.text,
            baseWidth = baseBitmap.width,
            baseHeight = baseBitmap.height,
            backendHost = backendHost,
        )
        resultFlow.beginUltrafixPreparation()
        generation.updateTemplate(plan.template)
        return scope.launch {
            // The progress card lives on the prompt page; bring it into view.
            try {
                pagerState.animateScrollToPage(0)
            } catch (_: CancellationException) {
                // Scroll interrupted by another gesture; the run still starts.
            }
            val started = try {
                withContext(Dispatchers.IO) {
                    File(context.filesDir, "ultrafix.txt").writeText(bitmapToBase64Jpeg(baseBitmap))
                }
                resultFlow.markUltrafixPending()
                val intent = buildBackgroundGenerationIntent(context, plan.extras)
                context.startForegroundService(intent)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                resultFlow.clearPendingUltrafix()
                Toast.makeText(
                    context,
                    failureMessage.format(e.message ?: "Unknown error"),
                    Toast.LENGTH_SHORT,
                ).show()
                false
            } finally {
                resultFlow.finishUltrafixPreparation()
            }
            if (!started) return@launch

            // Same teardown as the batch loop: wait for the terminal state and
            // the service stop, then clear the running flag so the prompt-page
            // progress card doesn't linger at 0%.
            BackgroundGenerationService.generationState.first { state ->
                state is GenerationState.Complete || state is GenerationState.Error
            }
            withTimeoutOrNull(5000L) {
                BackgroundGenerationService.isServiceRunning.first { !it }
            }
            BackgroundGenerationService.resetState()
            generation.onGenerationStopped()
        }
    }
}
