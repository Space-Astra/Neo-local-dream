package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import java.util.Locale

/**
 * Parameter fields surfaced by the prompt page summary chip bar.
 *
 * [SIZE] opens the full advanced-settings dialog because its shape depends on
 * the model family (fixed canvas aspect ratio vs. DiT width/height vs. patch
 * resolutions). Every other field is edited in place by
 * [ParameterQuickEditSheet] with a slider plus direct numeric input.
 */
enum class QuickParameterField {
    SIZE,
    STEPS,
    CFG,
    SCHEDULER,
    DENOISE,
    BATCH,
    SEED,
}

const val PARAM_STEPS_MIN = 1
const val PARAM_STEPS_MAX = 50
const val PARAM_CFG_MIN = 1f
const val PARAM_CFG_MAX = 30f
const val PARAM_BATCH_MIN = 1
const val PARAM_BATCH_MAX = 10
const val PARAM_DENOISE_MIN = 0f
const val PARAM_DENOISE_MAX = 1f

/** Human-readable scheduler name for the chip bar and quick editor. */
fun formatSchedulerName(id: String): String {
    val karras = id.endsWith("_karras")
    val base = id.removeSuffix("_karras")
    val label = when (base) {
        "dpm" -> "DPM++ 2M"
        "dpm_sde" -> "DPM++ 2M SDE"
        "euler_a" -> "Euler A"
        "euler" -> "Euler"
        "lcm" -> "LCM"
        else -> base
    }
    return if (karras) "$label Karras" else label
}

fun formatCfgValue(cfg: Float): String = String.format(Locale.US, "%.1f", cfg)

fun formatDenoiseValue(value: Float): String = String.format(Locale.US, "%.2f", value)

/** Keeps only digits, capped to [maxLength] characters (still validated on parse). */
fun sanitizeIntegerInput(raw: String, maxLength: Int = 9): String = raw.filter { it.isDigit() }.take(maxLength)

/**
 * Filters free-form decimal typing down to digits and at most one decimal
 * separator with up to [maxDecimals] fraction digits. A leading separator is
 * normalized to `0.` so partial input such as `.5` still parses.
 */
fun sanitizeDecimalInput(raw: String, maxDecimals: Int): String {
    val out = StringBuilder()
    var seenDot = false
    var fractionDigits = 0
    for (ch in raw) {
        when {
            ch.isDigit() -> {
                if (seenDot) {
                    if (fractionDigits < maxDecimals) {
                        out.append(ch)
                        fractionDigits++
                    }
                } else {
                    out.append(ch)
                }
            }

            (ch == '.' || ch == ',') && !seenDot && maxDecimals > 0 -> {
                if (out.isEmpty()) out.append('0')
                out.append('.')
                seenDot = true
            }
        }
    }
    return out.toString()
}

/** Parses [text] as an integer and returns it only when inside [min]..[max]. */
fun parseIntInRange(text: String, min: Int, max: Int): Int? = text.toIntOrNull()?.takeIf { it in min..max }

/** Parses [text] as a finite float and returns it only when inside [min]..[max]. */
fun parseFloatInRange(text: String, min: Float, max: Float): Float? {
    if (text.isBlank()) return null
    val value = text.toFloatOrNull() ?: return null
    if (value.isNaN() || value.isInfinite()) return null
    return value.takeIf { it in min..max }
}

/**
 * Values a preset contributes when applied to the prompt page. Null means
 * "leave the current value untouched" so importing a preset that only carries
 * parameters never wipes an existing prompt.
 */
@Immutable
data class PresetApplication(
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val steps: Float? = null,
    val cfg: Float? = null,
    val seed: String? = null,
    val scheduler: String? = null,
    val denoiseStrength: Float? = null,
)

fun buildPresetApplication(preset: GenerationPresetEntity): PresetApplication = PresetApplication(
    prompt = preset.prompt.takeIf { it.isNotBlank() },
    negativePrompt = preset.negativePrompt.takeIf { it.isNotBlank() },
    steps = preset.steps?.toFloat()?.coerceIn(PARAM_STEPS_MIN.toFloat(), PARAM_STEPS_MAX.toFloat()),
    cfg = preset.cfg?.coerceIn(PARAM_CFG_MIN, PARAM_CFG_MAX),
    seed = preset.seed?.toString(),
    scheduler = preset.scheduler?.takeIf { it.isNotBlank() },
    denoiseStrength = preset.denoiseStrength?.coerceIn(PARAM_DENOISE_MIN, PARAM_DENOISE_MAX),
)

/**
 * Estimates remaining generation time from wall-clock [elapsedMillis] and the
 * reported [progress] fraction. Returns null while progress is still too small
 * to extrapolate reliably (or before the first progress event).
 */
fun estimateRemainingMillis(elapsedMillis: Long, progress: Float): Long? {
    if (elapsedMillis <= 0L) return null
    if (progress <= 0.01f) return null
    if (progress >= 0.999f) return 0L
    val remaining = elapsedMillis * ((1f - progress) / progress)
    return remaining.toLong().coerceAtLeast(0L)
}

/** Compact duration such as `8s`, `1m 05s`, `1h 02m` for progress cards. */
fun formatShortDuration(millis: Long): String {
    val totalSeconds = ((millis.coerceAtLeast(0L) + 999L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 -> String.format(Locale.US, "%dh %02dm", hours, minutes)
        minutes > 0 -> String.format(Locale.US, "%dm %02ds", minutes, seconds)
        else -> String.format(Locale.US, "%ds", seconds)
    }
}
