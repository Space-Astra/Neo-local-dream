package io.github.xororz.localdream.data.catalog

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.ModelConfig

enum class SocGate(val wireValue: String) {
    NONE("none"),
    DIT_8550("dit_8550"),
    SDXL_8650("sdxl_8650"),
    QUALCOMM_NPU("qualcomm_npu"),
    ;

    companion object {
        fun fromWire(raw: String?): SocGate? = entries.firstOrNull { it.wireValue == raw }
    }
}

@Immutable
data class CatalogComponent(
    val remote: String,
    val local: String,
    val sharedKey: String? = null,
    val sha256: String? = null,
) {
    fun toLegacyPackagePair(): String = "$remote|$local"
}

@Immutable
data class CatalogVariant(
    val key: String,
    val label: String,
    val approximateSize: String? = null,
    val files: List<CatalogComponent>,
)

@Immutable
data class CatalogModelEntry(
    val id: String,
    val name: String,
    val description: String,
    val descriptionResKey: String? = null,
    val backendType: String,
    val ditKind: String = "",
    val generationSize: Int = 512,
    val approximateSize: String = "1GB",
    val socGate: SocGate = SocGate.NONE,
    val fileUri: String = "",
    val fileSha256: String? = null,
    val markerFile: String = "",
    val legacyCleanupFiles: List<String> = emptyList(),
    val defaults: ModelConfig = ModelConfig(),
    val variants: Map<String, CatalogVariant> = emptyMap(),
    val isFromRemote: Boolean = false,
) {
    val isDit: Boolean get() = ditKind.isNotEmpty()
    val isSdxl: Boolean get() = backendType == "sdxl" || backendType == "sdxlmnn"
    val isAnima: Boolean get() = backendType == "anima"
    val runOnCpu: Boolean get() = backendType == "sd15cpu" || backendType == "sdxlmnn"

    fun resolveVariant(preferConvRot: Boolean, overrideKey: String? = null): CatalogVariant? {
        if (variants.isEmpty()) return null
        if (!overrideKey.isNullOrBlank()) {
            variants[overrideKey]?.let { return it }
        }
        if (preferConvRot) {
            variants[VARIANT_CONVROT]?.let { return it }
        }
        return variants[VARIANT_DEFAULT] ?: variants.values.firstOrNull()
    }

    companion object {
        const val VARIANT_DEFAULT = "default"
        const val VARIANT_CONVROT = "convrot"
    }
}

@Immutable
data class CatalogUpscalerEntry(
    val id: String,
    val name: String,
    val nameResKey: String? = null,
    val description: String,
    val descriptionResKey: String? = null,
    val backendType: String = "upscaler",
    val fileUri: String,
    val fileName: String = "upscaler.bin",
    val sha256: String? = null,
    val isFromRemote: Boolean = false,
)

@Immutable
data class CatalogRejection(val entryId: String, val reason: String)

@Immutable
data class CatalogDocument(
    val schemaVersion: Int,
    val catalogId: String,
    val updatedAt: String,
    val models: List<CatalogModelEntry>,
    val upscalers: List<CatalogUpscalerEntry>,
    val rejected: List<CatalogRejection> = emptyList(),
)

@Immutable
data class CatalogSyncStatus(
    val hasRemoteCache: Boolean = false,
    val remoteFeedUrl: String = "",
    val remoteUpdatedAt: String? = null,
    val remoteModelCount: Int = 0,
    val rejectedCount: Int = 0,
    val lastError: String? = null,
)
