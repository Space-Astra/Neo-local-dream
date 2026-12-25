package io.github.xororz.localdream.data.catalog

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogParserTest {
    private fun loadBuiltInCatalogJson(): String {
        val candidates = listOf(
            File("src/main/assets/model_catalog.json"),
            File("app/src/main/assets/model_catalog.json"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Could not find model_catalog.json from ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun builtInCatalogParsesAll40ModelsAnd2UpscalersWithoutRejections() {
        val doc = ModelCatalogParser.parse(loadBuiltInCatalogJson()).getOrThrow()

        assertEquals(ModelCatalogParser.SUPPORTED_SCHEMA_VERSION, doc.schemaVersion)
        assertTrue("Expected zero rejected entries, got: ${doc.rejected}", doc.rejected.isEmpty())
        assertEquals(40, doc.models.size)
        assertEquals(2, doc.upscalers.size)

        val expectedIds = listOf(
            "z_image_turbo",
            "flux2_klein_4b",
            "flux2_klein_9b",
            "flux3_image_klein",
            "qwen_image_2_1",
            "qwen_image_2_1_turbo",
            "krea_2_turbo",
            "flux2_klein_base_4b",
            "flux2_klein_base_9b",
            "anima_base_v1_turbo",
            "anima_novaanime_v3_turbo",
            "anima_cyberrealistic_v3_turbo",
            "illustrious_v17_dmd2",
            "animagine_v4",
            "illustrious_v16",
            "illustrious_v16_dmd2",
            "cyber_realistic_v10",
            "cyber_realistic_v10_dmd2",
            "anythingv5",
            "anythingv5cpu",
            "qteamix",
            "qteamixcpu",
            "absolutereality",
            "absoluterealitycpu",
            "cuteyukimix",
            "cuteyukimixcpu",
            "chilloutmixcpu",
            "chilloutmix",
            "dreamshaper_v8",
            "majicmix_realistic_v7",
            "meinamix_v12",
            "realistic_vision_hyper",
            "nai_anime_v2",
            "dark_sushi_v4",
            "realvis_xl_v5_dmd2",
            "juggernaut_dmd2",
            "novaanime_v19_dmd2",
            "wai_anima_v1_turbo",
            "animayume_v1_turbo",
            "sam_anima_realistic_v2_3_turbo",
        )
        assertEquals(expectedIds, doc.models.map { it.id })
        assertEquals(listOf("upscaler_anime", "upscaler_realistic"), doc.upscalers.map { it.id })

        val animaBase = doc.models.first { it.id == "anima_base_v1_turbo" }
        assertTrue(animaBase.isAnima)
        assertEquals(64, animaBase.fileSha256?.length)

        val qwen = doc.models.first { it.id == "qwen_image_2_1" }
        assertEquals(listOf("dit.gguf"), qwen.legacyCleanupFiles)
        assertNotNull(qwen.resolveVariant(preferConvRot = false))
        assertNotNull(qwen.resolveVariant(preferConvRot = true))
        assertEquals("dit-convrot.safetensors", qwen.resolveVariant(preferConvRot = true)?.files?.first()?.local)
    }

    @Test
    fun newLibraryEntriesAreDownloadableAndSafetyGated() {
        val doc = ModelCatalogParser.parse(loadBuiltInCatalogJson()).getOrThrow()
        val models = doc.models.associateBy { it.id }

        val newSd15 = listOf(
            "dreamshaper_v8",
            "majicmix_realistic_v7",
            "meinamix_v12",
            "realistic_vision_hyper",
            "nai_anime_v2",
            "dark_sushi_v4",
        )
        newSd15.forEach { id ->
            val model = models.getValue(id)
            assertEquals("sd15npu", model.backendType)
            assertEquals(SocGate.NONE, model.socGate)
            assertEquals(512, model.generationSize)
            assertTrue("$id must expand chipset placeholder", model.fileUri.contains("{chipset}"))
            assertNotNull("$id descriptionResKey", model.descriptionResKey)
            assertFalse("$id prompt", model.defaults.prompt.isNullOrBlank())
            assertFalse("$id negativePrompt", model.defaults.negativePrompt.isNullOrBlank())
        }

        listOf("realvis_xl_v5_dmd2", "juggernaut_dmd2", "novaanime_v19_dmd2").forEach { id ->
            val model = models.getValue(id)
            assertEquals("sdxl", model.backendType)
            assertEquals(SocGate.SDXL_8650, model.socGate)
            assertEquals(1024, model.generationSize)
            assertEquals(64, model.fileSha256?.length)
            assertTrue(model.fileUri.endsWith("_qnn2.28_8gen3.zip"))
            assertNotNull("$id descriptionResKey", model.descriptionResKey)
        }

        listOf("wai_anima_v1_turbo", "animayume_v1_turbo", "sam_anima_realistic_v2_3_turbo").forEach { id ->
            val model = models.getValue(id)
            assertEquals("anima", model.backendType)
            assertEquals(SocGate.SDXL_8650, model.socGate)
            assertEquals(1024, model.generationSize)
            assertEquals(64, model.fileSha256?.length)
            assertTrue(model.fileUri.endsWith("_qnn2.28_8gen3.zip"))
            assertNotNull("$id descriptionResKey", model.descriptionResKey)
        }
        assertEquals(40, models.size)
    }

    @Test
    fun rejectsUnsupportedSchemaVersion() {
        val raw = """{"schemaVersion": 99, "models": [], "upscalers": []}"""
        val result = ModelCatalogParser.parse(raw)
        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsUnknownBackendTypeAndPathTraversalWithoutDroppingValidEntries() {
        val raw = """
            {
              "schemaVersion": 1,
              "updatedAt": "2026-12-13",
              "models": [
                {
                  "id": "bad_backend",
                  "name": "Fake Engine",
                  "backendType": "flux999",
                  "fileUri": "org/repo/resolve/main/model.zip"
                },
                {
                  "id": "bad_remote_traversal",
                  "name": "Traversal Remote",
                  "backendType": "sd15cpu",
                  "fileUri": "org/../../etc/passwd"
                },
                {
                  "id": "bad_remote_scheme",
                  "name": "Scheme Hijack",
                  "backendType": "sd15cpu",
                  "fileUri": "https://evil.example/model.zip"
                },
                {
                  "id": "bad_local_path",
                  "name": "Traversal Local",
                  "backendType": "zimage",
                  "ditKind": "zimage",
                  "markerFile": "ZIMAGE",
                  "variants": {
                    "default": {
                      "files": [
                        { "remote": "org/repo/resolve/main/a.safetensors", "local": "../evil.safetensors" }
                      ]
                    }
                  }
                },
                {
                  "id": "bad_sha",
                  "name": "Invalid SHA",
                  "backendType": "sd15cpu",
                  "fileUri": "org/repo/resolve/main/ok.zip",
                  "sha256": "not-a-valid-sha"
                },
                {
                  "id": "valid_remote_sd15",
                  "name": "Valid Remote SD1.5",
                  "backendType": "sd15cpu",
                  "fileUri": "org/repo/resolve/main/valid.zip",
                  "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                }
              ],
              "upscalers": []
            }
        """.trimIndent()

        val doc = ModelCatalogParser.parse(raw, isFromRemote = true).getOrThrow()
        assertEquals(1, doc.models.size)
        assertEquals("valid_remote_sd15", doc.models.single().id)
        assertTrue(doc.models.single().isFromRemote)
        assertEquals(5, doc.rejected.size)
    }

    @Test
    fun mergeOverridesExistingIdAndAppendsNewRemoteModels() {
        val baseline = ModelCatalogParser.parse(loadBuiltInCatalogJson()).getOrThrow()
        val remoteJson = """
            {
              "schemaVersion": 1,
              "catalogId": "community",
              "updatedAt": "2026-12-20",
              "models": [
                {
                  "id": "anythingv5cpu",
                  "name": "Anything V5.0 (Updated)",
                  "backendType": "sd15cpu",
                  "fileUri": "xororz/sd-mnn/resolve/main/AnythingV5.zip"
                },
                {
                  "id": "custom_remote_sdxl",
                  "name": "Community SDXL",
                  "backendType": "sdxl",
                  "generationSize": 1024,
                  "socGate": "sdxl_8650",
                  "fileUri": "community/sdxl/resolve/main/model.zip"
                }
              ],
              "upscalers": []
            }
        """.trimIndent()

        val remote = ModelCatalogParser.parse(remoteJson, isFromRemote = true).getOrThrow()
        val merged = ModelCatalogParser.merge(baseline, remote)

        assertEquals(baseline.models.size + 1, merged.models.size)
        assertEquals("Anything V5.0 (Updated)", merged.models.first { it.id == "anythingv5cpu" }.name)
        assertEquals("custom_remote_sdxl", merged.models.last().id)
        assertEquals("2026-12-20", merged.updatedAt)
    }

    @Test
    fun remoteFeedUrlAllowsOnlySafeHttpsUrls() {
        assertTrue(ModelCatalogParser.isSafeRemoteFeedUrl("https://raw.githubusercontent.com/org/repo/main/catalog.json"))
        assertFalse(ModelCatalogParser.isSafeRemoteFeedUrl("http://insecure.example/catalog.json"))
        assertFalse(ModelCatalogParser.isSafeRemoteFeedUrl("file:///etc/passwd"))
        assertFalse(ModelCatalogParser.isSafeRemoteFeedUrl("javascript:alert(1)"))
        assertFalse(ModelCatalogParser.isSafeRemoteFeedUrl("https://bad host/catalog.json"))
    }
}
