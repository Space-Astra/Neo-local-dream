package io.github.xororz.localdream.service.background

internal enum class GenerationFailureAction {
    IGNORE_POST_COMPLETION,
    RESET_TO_IDLE,
    REPORT_ERROR,
}

internal object GenerationRunRules {
    fun classifyFailure(completed: Boolean, cancelRequested: Boolean): GenerationFailureAction = when {
        completed -> GenerationFailureAction.IGNORE_POST_COMPLETION
        cancelRequested -> GenerationFailureAction.RESET_TO_IDLE
        else -> GenerationFailureAction.REPORT_ERROR
    }

    fun errorMessage(causeMessage: String?, fallback: String): String = causeMessage ?: fallback

    fun notificationPercent(progress: Float): Int = (progress * 100).toInt()
}

internal class ProgressNotificationThrottle(
    private val minIntervalMs: Long = 500L,
    private val clock: () -> Long,
) {
    private var lastNotifyAt = 0L

    fun allow(): Boolean {
        val now = clock()
        if (now - lastNotifyAt < minIntervalMs) return false
        lastNotifyAt = now
        return true
    }
}
