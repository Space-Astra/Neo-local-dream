package io.github.xororz.localdream.data.model

object ReservedModelIds {
    // Static baseline IDs reserved by built-in models (safe to query even
    // before Android Context loads model_catalog.json, e.g. in unit tests).
    // Augmented dynamically by catalog entries once ModelCatalogRepository loads.
    private val builtInModelIds = setOf(
        // Anima (NPU)
        "anima_base_v1_turbo", "anima_novaanime_v3_turbo", "anima_cyberrealistic_v3_turbo",
        // SDXL (NPU)
        "illustrious_v16", "illustrious_v16_dmd2", "illustrious_v17_dmd2", "animagine_v4",
        "cyber_realistic_v10", "cyber_realistic_v10_dmd2",
        // SD 1.5 NPU
        "anythingv5", "qteamix", "cuteyukimix", "absolutereality", "chilloutmix",
        // SD 1.5 CPU
        "anythingv5cpu", "qteamixcpu", "cuteyukimixcpu",
        "absoluterealitycpu", "chilloutmixcpu",
        // DiT
        "z_image_turbo", "flux2_klein_4b", "flux2_klein_9b", "qwen_image_2_1",
        "flux3_image_klein", "qwen_image_2_1_turbo", "krea_2_turbo",
        "flux2_klein_base_4b", "flux2_klein_base_9b",
    )

    @Volatile
    private var dynamicCatalogModelIds: Set<String> = emptySet()

    fun updateCatalogIds(ids: Set<String>) {
        dynamicCatalogModelIds = ids
    }

    // Case-sensitive like app storage (ext4). Pass ignoreCase where the
    // models live on storage that ignores case (ModelStorage.ignoresCase):
    // there "AnythingV5" is the built-in "anythingv5" folder.
    fun isReserved(id: String, ignoreCase: Boolean = false): Boolean {
        val all = builtInModelIds + dynamicCatalogModelIds
        return if (ignoreCase) {
            all.any { it.equals(id, ignoreCase = true) }
        } else {
            id in all
        }
    }
}
