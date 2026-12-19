package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.content.Intent
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService

/** Applies generation extras with the exact type dispatch the services expect. */
internal fun Intent.putRunGenExtras(extras: Map<String, Any>): Intent {
    extras.forEach { (key, value) ->
        when (value) {
            is Int -> putExtra(key, value)
            is Long -> putExtra(key, value)
            is Float -> putExtra(key, value)
            is Boolean -> putExtra(key, value)
            is String -> putExtra(key, value)
            else -> Unit
        }
    }
    return this
}

/** Declares the target model and resolution for BackendService to reconcile idempotently. */
internal fun buildBackendStartIntent(
    context: Context,
    model: Model?,
    width: Int,
    height: Int,
    useOpenCl: Boolean,
): Intent = Intent(context, BackendService::class.java).apply {
    putExtra("modelId", model?.id)
    putExtra("backendType", model?.backendType)
    putExtra("width", width)
    putExtra("height", height)
    putExtra("use_opencl", useOpenCl)
}

/** Forces a BackendService restart for the selected resolution. */
internal fun buildBackendRestartIntent(
    context: Context,
    modelId: String,
    model: Model,
    resolution: Resolution,
): Intent = Intent(context, BackendService::class.java).apply {
    action = BackendService.ACTION_RESTART
    putExtra("modelId", modelId)
    putExtra("backendType", model.backendType)
    putExtra("width", resolution.width)
    putExtra("height", resolution.height)
}

/** Explicit STOP command: safe even before BackendService reaches onCreate. */
internal fun buildBackendStopIntent(context: Context): Intent = Intent(context, BackendService::class.java).setAction(BackendService.ACTION_STOP)

/** Foreground-service Intent carrying one generation request's extras. */
internal fun buildBackgroundGenerationIntent(context: Context, extras: Map<String, Any>): Intent = Intent(context, BackgroundGenerationService::class.java).putRunGenExtras(extras)
