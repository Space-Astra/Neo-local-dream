package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.ui.screens.GenerationParameters
import kotlin.math.roundToInt

/**
 * Immutable snapshot of the run screen's generation execution slice: service
 * progress and timing, backend readiness, batch position, returned seed and
 * the in-flight parameter template recorded for completed results.
 */
@Immutable
data class RunGenerationState(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val isCheckingBackend: Boolean = true,
    val backendReady: Boolean = false,
    val progressClockMillis: Long = 0L,
    val generationStartTime: Long? = null,
    val currentBatchIndex: Int = 0,
    val returnedSeed: Long? = null,
    val backendRestartTrigger: Int = 0,
    val hasInitialized: Boolean = false,
    val isInterruptDialogVisible: Boolean = false,
    val template: GenerationParameters = initialGenerationTemplate(
        usesFixedCanvas = false,
        runOnCpu = false,
        isDit = false,
    ),
)

/** Builds the template the screen starts with when a model loads. */
fun initialGenerationTemplate(
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean,
): GenerationParameters {
    val size = resolveDefaultGenerationSize(usesFixedCanvas, runOnCpu, isDit)
    return GenerationParameters(
        steps = 0,
        cfg = 0f,
        seed = 0,
        prompt = "",
        negativePrompt = "",
        generationTime = "",
        width = size,
        height = size,
        runOnCpu = runOnCpu,
    )
}

/** Template recorded for a prompt-page batch start (seed is filled in on completion). */
fun buildPromptGenerationTemplate(
    steps: Int,
    cfg: Float,
    prompt: String,
    negativePrompt: String,
    width: Int,
    height: Int,
    runOnCpu: Boolean,
    denoiseStrength: Float,
    useOpenCL: Boolean,
    scheduler: String,
): GenerationParameters = GenerationParameters(
    steps = steps,
    cfg = cfg,
    seed = 0,
    prompt = prompt,
    negativePrompt = negativePrompt,
    generationTime = "",
    width = width,
    height = height,
    runOnCpu = runOnCpu,
    denoiseStrength = denoiseStrength,
    useOpenCL = useOpenCL,
    scheduler = scheduler,
)

/** Template recorded for an UltraFix run (CPU/OpenCL flags are forced off). */
fun buildUltrafixGenerationTemplate(
    steps: Int,
    cfg: Float,
    prompt: String,
    negativePrompt: String,
    width: Int,
    height: Int,
    denoiseStrength: Float,
    scheduler: String,
): GenerationParameters = GenerationParameters(
    steps = steps,
    cfg = cfg,
    seed = 0,
    prompt = prompt,
    negativePrompt = negativePrompt,
    generationTime = "",
    width = width,
    height = height,
    runOnCpu = false,
    denoiseStrength = denoiseStrength,
    useOpenCL = false,
    scheduler = scheduler,
)

/** Extras delivered to BackgroundGenerationService for one UltraFix run. */
fun buildUltrafixServiceExtras(
    prompt: String,
    negativePrompt: String,
    steps: Int,
    cfg: Float,
    seedText: String,
    width: Int,
    height: Int,
    denoiseStrength: Float,
    scheduler: String,
    tileSize: Int,
    backendHost: String,
): Map<String, Any> = buildMap {
    put("prompt", prompt)
    put("negative_prompt", negativePrompt)
    put("steps", steps)
    put("cfg", cfg)
    seedText.toLongOrNull()?.let { put("seed", it) }
    put("width", width)
    put("height", height)
    put("effective_width", width)
    put("effective_height", height)
    put("denoise_strength", denoiseStrength)
    put("scheduler", scheduler)
    put("ultrafix", true)
    put("ultrafix_tile_size", tileSize)
    put("backend_host", backendHost)
}

/**
 * Visible result size for the current canvas: SDXL non-1:1 ratios crop out a
 * centered target inside the fixed canvas; all other cases use the canvas.
 */
fun effectiveGenerationSize(
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    width: Int,
    height: Int,
): Pair<Int, Int> {
    val aspectTarget = aspectTargetSize(usesFixedCanvas, aspectRatio)
    return aspectTarget?.let { it.first to it.second } ?: (width to height)
}

/** Builds one batch request from the live prompt-page controls and edit snapshot flags. */
fun buildBatchGenerationRequest(
    parameters: GenerationParameterState,
    hasReferenceImages: Boolean,
    hasImage: Boolean,
    hasMask: Boolean,
    effectiveWidth: Int,
    effectiveHeight: Int,
): GenerationBatchRequest = GenerationBatchRequest(
    prompt = parameters.prompt,
    negativePrompt = parameters.negativePrompt,
    steps = parameters.steps.roundToInt(),
    cfg = parameters.cfg,
    seed = parameters.seed.toLongOrNull(),
    width = parameters.width,
    height = parameters.height,
    effectiveWidth = effectiveWidth,
    effectiveHeight = effectiveHeight,
    denoiseStrength = parameters.denoiseStrength,
    useOpenCl = parameters.useOpenCl,
    scheduler = parameters.scheduler,
    aspectRatio = parameters.aspectRatio,
    hasReferenceImages = hasReferenceImages,
    hasImage = hasImage,
    hasMask = hasMask,
)

/** Pure events accepted by [reduceRunGenerationState]; side effects stay in the coordinator. */
sealed interface RunGenerationEvent {
    data class ServiceProgress(val progress: Float, val nowMillis: Long) : RunGenerationEvent
    data class ServiceCompleted(val seed: Long?) : RunGenerationEvent
    data class ServiceError(val message: String) : RunGenerationEvent
    data object ServiceIdle : RunGenerationEvent
    data class BackendCheckingChanged(val checking: Boolean) : RunGenerationEvent
    data object BackendHealthy : RunGenerationEvent
    data class BackendFailed(val message: String) : RunGenerationEvent
    data object TriggerBackendCheck : RunGenerationEvent
    data object RequestBackendRestart : RunGenerationEvent
    data class BatchStarted(val index: Int) : RunGenerationEvent
    data object BatchFinished : RunGenerationEvent
    data object GenerationStopped : RunGenerationEvent
    data object InterruptDialogRequested : RunGenerationEvent
    data object InterruptDialogDismissed : RunGenerationEvent
    data object Interrupted : RunGenerationEvent
    data object Cleanup : RunGenerationEvent
    data object Initialized : RunGenerationEvent
    data object ProgressClockReset : RunGenerationEvent
    data class ProgressClockSampled(val nowMillis: Long) : RunGenerationEvent
    data class TemplateUpdated(val template: GenerationParameters) : RunGenerationEvent
    data object ErrorDismissed : RunGenerationEvent
}

/** Pure reducer mirroring the screen's previous state writes one-for-one. */
fun reduceRunGenerationState(
    state: RunGenerationState,
    event: RunGenerationEvent,
): RunGenerationState = when (event) {
    is RunGenerationEvent.ServiceProgress -> state.copy(
        isRunning = true,
        progress = event.progress,
        generationStartTime = state.generationStartTime ?: event.nowMillis,
    )

    is RunGenerationEvent.ServiceCompleted -> state.copy(
        progress = 0f,
        generationStartTime = null,
        returnedSeed = event.seed ?: state.returnedSeed,
    )

    is RunGenerationEvent.ServiceError -> state.copy(
        errorMessage = event.message,
        isRunning = false,
        progress = 0f,
        generationStartTime = null,
    )

    RunGenerationEvent.ServiceIdle -> state.copy(
        isRunning = false,
        progress = 0f,
    )

    is RunGenerationEvent.BackendCheckingChanged -> state.copy(
        isCheckingBackend = event.checking,
    )

    RunGenerationEvent.BackendHealthy -> state.copy(
        isCheckingBackend = false,
        backendReady = true,
    )

    is RunGenerationEvent.BackendFailed -> state.copy(
        isCheckingBackend = false,
        errorMessage = event.message,
    )

    RunGenerationEvent.TriggerBackendCheck -> state.copy(
        backendRestartTrigger = state.backendRestartTrigger + 1,
    )

    RunGenerationEvent.RequestBackendRestart -> state.copy(
        isCheckingBackend = true,
        backendReady = false,
        backendRestartTrigger = state.backendRestartTrigger + 1,
    )

    is RunGenerationEvent.BatchStarted -> state.copy(currentBatchIndex = event.index)

    RunGenerationEvent.BatchFinished -> state.copy(
        currentBatchIndex = 0,
        isRunning = false,
    )

    RunGenerationEvent.GenerationStopped -> state.copy(isRunning = false)

    RunGenerationEvent.InterruptDialogRequested -> state.copy(isInterruptDialogVisible = true)

    RunGenerationEvent.InterruptDialogDismissed -> state.copy(isInterruptDialogVisible = false)

    RunGenerationEvent.Interrupted -> state.copy(
        isRunning = false,
        progress = 0f,
        currentBatchIndex = 0,
        generationStartTime = null,
    )

    RunGenerationEvent.Cleanup -> state.copy(
        isRunning = false,
        progress = 0f,
        errorMessage = null,
        currentBatchIndex = 0,
        generationStartTime = null,
    )

    RunGenerationEvent.Initialized -> state.copy(hasInitialized = true)

    RunGenerationEvent.ProgressClockReset -> state.copy(progressClockMillis = 0L)

    is RunGenerationEvent.ProgressClockSampled -> state.copy(progressClockMillis = event.nowMillis)

    is RunGenerationEvent.TemplateUpdated -> state.copy(template = event.template)

    RunGenerationEvent.ErrorDismissed -> state.copy(errorMessage = null)
}

/**
 * Owns the run screen's generation execution state and exposes synchronous
 * transitions. Android service/backend orchestration and coroutine launches
 * live in [RunGenerationCoordinator]; the clock is injectable for JVM tests.
 */
@Stable
class RunGenerationStateHolder(
    initialTemplate: GenerationParameters = initialGenerationTemplate(
        usesFixedCanvas = false,
        runOnCpu = false,
        isDit = false,
    ),
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    var state by mutableStateOf(RunGenerationState(template = initialTemplate))
        private set

    private fun dispatch(event: RunGenerationEvent) {
        state = reduceRunGenerationState(state, event)
    }

    /** First progress frame starts the elapsed clock; later frames only advance progress. */
    fun onServiceProgress(progress: Float) {
        dispatch(RunGenerationEvent.ServiceProgress(progress, clock()))
    }

    /**
     * Records a completed service result and returns the formatted elapsed
     * duration (null when no progress frame had started the clock). The seed is
     * only replaced when the service returned one, matching the old conditional.
     */
    fun onServiceCompleted(seed: Long?): String? {
        val duration = state.generationStartTime?.let { startedAt ->
            formatGenerationDuration(clock() - startedAt)
        }
        dispatch(RunGenerationEvent.ServiceCompleted(seed))
        return duration
    }

    fun onServiceError(message: String) = dispatch(RunGenerationEvent.ServiceError(message))

    fun onServiceIdle() = dispatch(RunGenerationEvent.ServiceIdle)

    fun onBackendCheckingChanged(checking: Boolean) = dispatch(RunGenerationEvent.BackendCheckingChanged(checking))

    fun onBackendHealthy() = dispatch(RunGenerationEvent.BackendHealthy)

    fun onBackendUnhealthy(message: String) = dispatch(RunGenerationEvent.BackendFailed(message))

    fun onRemoteSelectFailed(message: String) = dispatch(RunGenerationEvent.BackendFailed(message))

    fun triggerBackendCheck() = dispatch(RunGenerationEvent.TriggerBackendCheck)

    fun requestBackendRestart() = dispatch(RunGenerationEvent.RequestBackendRestart)

    fun onBatchStarted(index: Int) = dispatch(RunGenerationEvent.BatchStarted(index))

    fun onBatchFinished() = dispatch(RunGenerationEvent.BatchFinished)

    fun onGenerationStopped() = dispatch(RunGenerationEvent.GenerationStopped)

    fun requestInterruptDialog() = dispatch(RunGenerationEvent.InterruptDialogRequested)

    fun dismissInterruptDialog() = dispatch(RunGenerationEvent.InterruptDialogDismissed)

    fun onInterrupted() = dispatch(RunGenerationEvent.Interrupted)

    fun onCleanup() = dispatch(RunGenerationEvent.Cleanup)

    fun markInitialized() = dispatch(RunGenerationEvent.Initialized)

    fun resetProgressClock() = dispatch(RunGenerationEvent.ProgressClockReset)

    fun sampleProgressClock() = dispatch(RunGenerationEvent.ProgressClockSampled(clock()))

    fun updateTemplate(template: GenerationParameters) = dispatch(RunGenerationEvent.TemplateUpdated(template))

    fun dismissError() = dispatch(RunGenerationEvent.ErrorDismissed)
}

/** Maps the execution snapshot to the existing progress-card model. */
fun RunGenerationState.toProgressUiState(batchCount: Int): GenerationProgressUiState = GenerationProgressUiState(
    visible = isRunning,
    progress = progress,
    currentBatchIndex = currentBatchIndex,
    batchCount = batchCount,
    startedAtMillis = generationStartTime,
    clockMillis = progressClockMillis,
)
