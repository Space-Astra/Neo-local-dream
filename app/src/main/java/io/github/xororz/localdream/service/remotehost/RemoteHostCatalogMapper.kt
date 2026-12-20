package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.remote.RemoteModelDefaults
import io.github.xororz.localdream.remote.RemoteModelInfo

internal object RemoteHostCatalogMapper {
    private val BASE_RESOLUTION = 512 to 512

    fun needsPatchScan(model: Model): Boolean = !model.runOnCpu && !model.usesFixedCanvas && !model.isDit

    fun toRemoteInfo(model: Model, scanPatches: () -> List<Pair<Int, Int>>): RemoteModelInfo {
        val defaults = model.defaults
        val resolutions = if (needsPatchScan(model)) {
            (listOf(BASE_RESOLUTION) + scanPatches()).distinct()
        } else {
            emptyList()
        }
        return RemoteModelInfo(
            id = model.id,
            name = model.name,
            description = model.description,
            runOnCpu = model.runOnCpu,
            isSdxl = model.isSdxl,
            isAnima = model.isAnima,
            ditKind = model.ditKind,
            isCustom = model.isCustom,
            generationSize = model.generationSize,
            defaults = RemoteModelDefaults(
                prompt = defaults.prompt,
                negativePrompt = defaults.negativePrompt,
                steps = defaults.steps,
                cfg = defaults.cfg,
                scheduler = defaults.scheduler,
            ),
            resolutions = resolutions,
        )
    }
}
