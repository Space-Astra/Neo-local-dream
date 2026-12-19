package io.github.xororz.localdream.data.catalog.parse

import io.github.xororz.localdream.data.ModelConfig
import io.github.xororz.localdream.data.catalog.CatalogRejection
import io.github.xororz.localdream.data.catalog.SocGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogDocumentParserTest {
    @Test
    fun parseUsesCallerAwareIdDefaultsAndTrimsEnvelopeFields() {
        val builtin = CatalogDocumentParser.parse("""{"schemaVersion":1}""", isFromRemote = false)
        assertEquals(1, builtin.schemaVersion)
        assertEquals("builtin", builtin.catalogId)
        assertEquals("", builtin.updatedAt)
        assertTrue(builtin.models.isEmpty())
        assertTrue(builtin.upscalers.isEmpty())
        assertTrue(builtin.rejected.isEmpty())

        val remote = CatalogDocumentParser.parse(
            """{"schemaVersion":1,"catalogId":"  community  ","updatedAt":"  2026-12-19T10:00:00Z  "}""",
            isFromRemote = true,
        )
        assertEquals("community", remote.catalogId)
        assertEquals("2026-12-19T10:00:00Z", remote.updatedAt)
        assertTrue(remote.models.isEmpty())
        assertTrue(remote.upscalers.isEmpty())
    }

    @Test
    fun parseMapsModelVariantsDefaultsAndUpscalerFields() {
        val upperSha = "0123456789ABCDEF".repeat(4)
        val raw = """
            {
              "schemaVersion": 1,
              "catalogId": "community",
              "updatedAt": "2026-12-19",
              "models": [
                {
                  "id": "  z_image_turbo  ",
                  "name": "  Z Image Turbo  ",
                  "description": "  Fast model  ",
                  "descriptionResKey": "  model_z_image_desc  ",
                  "backendType": "  ZIMAGE ",
                  "ditKind": " ZImage ",
                  "generationSize": 9999,
                  "approximateSize": "   ",
                  "socGate": " DIT_8550 ",
                  "fileUri": "  org/repo/{chipset}/model.zip  ",
                  "sha256": "  $upperSha  ",
                  "markerFile": "  ZIMAGE  ",
                  "legacyCleanupFiles": ["  dit.gguf  ", "old.bin"],
                  "defaults": {
                    "prompt": "p",
                    "negativePrompt": "",
                    "steps": 99,
                    "cfg": 0.5,
                    "scheduler": "dpm_sde_karras",
                    "denoiseStrength": 1.2
                  },
                  "variants": {
                    "default": {
                      "label": "   ",
                      "approximateSize": "  2GB  ",
                      "files": [
                        {
                          "remote": " org/repo/variant_a.bin ",
                          "local": " a.safetensors ",
                          "sharedKey": " shared.v1 ",
                          "sha256": " $upperSha "
                        },
                        {
                          "remote": "org/repo/b.bin",
                          "local": "b.bin"
                        }
                      ]
                    }
                  }
                },
                {
                  "id": "sd15_model",
                  "name": "SD15",
                  "backendType": "sd15cpu",
                  "fileUri": "org/repo/model.zip",
                  "generationSize": 100,
                  "approximateSize": " 1.5GB ",
                  "socGate": "NONE"
                }
              ],
              "upscalers": [
                {
                  "id": " upscaler_x ",
                  "name": " Upscaler X ",
                  "nameResKey": "  upscaler_name_x  ",
                  "description": "  Nice  ",
                  "descriptionResKey": "  upscaler_desc_x  ",
                  "fileUri": " org/repo/{chipset}/upscaler.mnn ",
                  "fileName": " upscaler.mnn ",
                  "sha256": " $upperSha "
                }
              ]
            }
        """.trimIndent()

        val doc = CatalogDocumentParser.parse(raw, isFromRemote = true)
        assertTrue("Unexpected rejections: ${doc.rejected}", doc.rejected.isEmpty())
        assertEquals(2, doc.models.size)
        assertEquals(1, doc.upscalers.size)

        val dit = doc.models[0]
        assertEquals("z_image_turbo", dit.id)
        assertEquals("Z Image Turbo", dit.name)
        assertEquals("Fast model", dit.description)
        assertEquals("model_z_image_desc", dit.descriptionResKey)
        assertEquals("zimage", dit.backendType)
        assertEquals("zimage", dit.ditKind)
        assertEquals(2048, dit.generationSize)
        assertEquals("1GB", dit.approximateSize)
        assertEquals(SocGate.DIT_8550, dit.socGate)
        assertEquals("org/repo/{chipset}/model.zip", dit.fileUri)
        assertEquals(upperSha.lowercase(), dit.fileSha256)
        assertEquals("ZIMAGE", dit.markerFile)
        assertEquals(listOf("dit.gguf", "old.bin"), dit.legacyCleanupFiles)
        assertEquals("p", dit.defaults.prompt)
        assertEquals("", dit.defaults.negativePrompt)
        assertEquals(50f, dit.defaults.steps)
        assertEquals(1f, dit.defaults.cfg)
        assertEquals("dpm_sde_karras", dit.defaults.scheduler)
        assertEquals(1f, dit.defaults.denoiseStrength)
        assertTrue(dit.isFromRemote)

        val variant = dit.variants.getValue("default")
        assertEquals("default", variant.key)
        assertEquals("default", variant.label)
        assertEquals("2GB", variant.approximateSize)
        assertEquals(2, variant.files.size)
        assertEquals("org/repo/variant_a.bin", variant.files[0].remote)
        assertEquals("a.safetensors", variant.files[0].local)
        assertEquals("shared.v1", variant.files[0].sharedKey)
        assertEquals(upperSha.lowercase(), variant.files[0].sha256)
        assertEquals("org/repo/b.bin", variant.files[1].remote)
        assertEquals("b.bin", variant.files[1].local)
        assertNull(variant.files[1].sharedKey)
        assertNull(variant.files[1].sha256)

        val sd15 = doc.models[1]
        assertEquals("sd15_model", sd15.id)
        assertEquals("sd15cpu", sd15.backendType)
        assertEquals("", sd15.ditKind)
        assertEquals(256, sd15.generationSize)
        assertEquals("1.5GB", sd15.approximateSize)
        assertEquals(SocGate.NONE, sd15.socGate)
        assertEquals("org/repo/model.zip", sd15.fileUri)
        assertNull(sd15.fileSha256)
        assertTrue(sd15.legacyCleanupFiles.isEmpty())
        assertTrue(sd15.variants.isEmpty())
        assertEquals(ModelConfig(), sd15.defaults)
        assertTrue(sd15.isFromRemote)

        val upscaler = doc.upscalers.single()
        assertEquals("upscaler_x", upscaler.id)
        assertEquals("Upscaler X", upscaler.name)
        assertEquals("upscaler_name_x", upscaler.nameResKey)
        assertEquals("Nice", upscaler.description)
        assertEquals("upscaler_desc_x", upscaler.descriptionResKey)
        assertEquals("upscaler", upscaler.backendType)
        assertEquals("org/repo/{chipset}/upscaler.mnn", upscaler.fileUri)
        assertEquals("upscaler.mnn", upscaler.fileName)
        assertEquals(upperSha.lowercase(), upscaler.sha256)
        assertTrue(upscaler.isFromRemote)
    }

    @Test
    fun parseReportsMalformedEntriesAndDuplicatesThenContinues() {
        val raw = """
            {
              "schemaVersion": 1,
              "models": [
                "not-an-object",
                {"id":"dup","name":"First","backendType":"sd15cpu","fileUri":"org/repo/first.zip"},
                {"id":"dup","name":"Second","backendType":"sd15cpu","fileUri":"org/repo/second.zip"},
                {"name":"No id","backendType":"sd15cpu","fileUri":"org/repo/no-id.zip"},
                {"id":"missing_name","backendType":"sd15cpu","fileUri":"org/repo/no-name.zip"},
                {"id":"bad_backend","name":"Fake","backendType":" FLUX999 ","fileUri":"org/repo/fake.zip"},
                {"id":"good","name":"Good","backendType":"sd15cpu","fileUri":"org/repo/good.zip"}
              ],
              "upscalers": [
                42,
                {"id":"up","name":"Up","fileUri":"org/repo/up.bin"},
                {"id":"up","name":"Up Again","fileUri":"org/repo/up2.bin"}
              ]
            }
        """.trimIndent()

        val doc = CatalogDocumentParser.parse(raw, isFromRemote = true)
        assertEquals(listOf("dup", "good"), doc.models.map { it.id })
        assertEquals("First", doc.models[0].name)
        assertEquals(listOf("up"), doc.upscalers.map { it.id })
        assertEquals("Up", doc.upscalers[0].name)
        assertEquals(
            listOf(
                CatalogRejection("models[0]", "Entry is not a JSON object"),
                CatalogRejection("dup", "Duplicate model id in catalog"),
                CatalogRejection("<missing-id>", "Invalid model id"),
                CatalogRejection("missing_name", "Missing model name"),
                CatalogRejection("bad_backend", "Unsupported backendType 'flux999'"),
                CatalogRejection("upscalers[0]", "Entry is not a JSON object"),
                CatalogRejection("up", "Duplicate upscaler id in catalog"),
            ),
            doc.rejected,
        )
    }

    @Test
    fun parseReportsModelCompatibilityAndSourceValidationErrors() {
        val models = listOf(
            """{"id":"bad_dit_mismatch","name":"M","backendType":" ZImage ","ditKind":" KLEIN ","markerFile":"ZIMAGE","variants":${validVariant()}}""",
            """{"id":"bad_nondit_ditkind","name":"M","backendType":"sdxl","ditKind":" ZIMAGE ","fileUri":"org/repo/a.zip"}""",
            """{"id":"bad_soc_gate","name":"M","backendType":"sd15cpu","socGate":" a100 ","fileUri":"org/repo/a.zip"}""",
            """{"id":"bad_marker","name":"M","backendType":"zimage","ditKind":"zimage","markerFile":"zimage","variants":${validVariant()}}""",
            """{"id":"bad_cleanup","name":"M","backendType":"sd15cpu","fileUri":"org/repo/a.zip","legacyCleanupFiles":["ok.bin","../escape.bin"]}""",
            """{"id":"bad_model_sha","name":"M","backendType":"sd15cpu","fileUri":"org/repo/a.zip","sha256":"xyz"}""",
            """{"id":"dit_without_variants","name":"M","backendType":"zimage","ditKind":"zimage","markerFile":"ZIMAGE"}""",
            """{"id":"dit_without_marker","name":"M","backendType":"zimage","ditKind":"zimage","variants":${validVariant()}}""",
            """{"id":"bad_file_uri","name":"M","backendType":"sd15cpu","fileUri":"https://evil/a.zip"}""",
            """{"id":"valid_after_errors","name":"Valid","backendType":"sd15cpu","fileUri":"org/repo/ok.zip"}""",
        )

        val doc = CatalogDocumentParser.parse(catalogJson(models), isFromRemote = true)
        assertEquals(listOf("valid_after_errors"), doc.models.map { it.id })
        assertEquals(
            listOf(
                CatalogRejection("bad_dit_mismatch", "DiT backend 'zimage' must declare matching ditKind"),
                CatalogRejection("bad_nondit_ditkind", "Non-DiT backend 'sdxl' must not declare ditKind"),
                CatalogRejection("bad_soc_gate", "Unknown socGate 'a100'"),
                CatalogRejection("bad_marker", "Unsupported markerFile 'zimage'"),
                CatalogRejection("bad_cleanup", "Unsafe legacyCleanupFiles entry '../escape.bin'"),
                CatalogRejection("bad_model_sha", "Invalid sha256 checksum"),
                CatalogRejection("dit_without_variants", "DiT model requires at least one variant"),
                CatalogRejection("dit_without_marker", "DiT model requires markerFile"),
                CatalogRejection("bad_file_uri", "Invalid fileUri 'https://evil/a.zip'"),
            ),
            doc.rejected,
        )
    }

    @Test
    fun parseReportsVariantFileValidationErrors() {
        val entries = listOf(
            Triple(
                "bad_variant_key",
                """{"../bad":{"files":[{"remote":"org/repo/a.bin","local":"a.bin"}]}}""",
                "Invalid variant key '../bad'",
            ),
            Triple(
                "non_object_variant",
                """{"default":"nope"}""",
                "Variant 'default' is not a JSON object",
            ),
            Triple(
                "empty_variant",
                """{"default":{}}""",
                "Variant 'default' has no files",
            ),
            Triple(
                "non_object_file",
                """{"default":{"files":["nope"]}}""",
                "Variant 'default' file[0] is not a JSON object",
            ),
            Triple(
                "bad_remote",
                """{"default":{"files":[{"remote":"org/{chipset}/a.bin","local":"a.bin"}]}}""",
                "Unsafe remote path 'org/{chipset}/a.bin' in variant 'default'",
            ),
            Triple(
                "bad_local",
                """{"default":{"files":[{"remote":"org/repo/a.bin","local":"../a.bin"}]}}""",
                "Unsafe local file '../a.bin' in variant 'default'",
            ),
            Triple(
                "duplicate_local",
                """{"default":{"files":[{"remote":"org/repo/a.bin","local":"a.bin"},{"remote":"org/repo/b.bin","local":"a.bin"}]}}""",
                "Duplicate local file 'a.bin' in variant 'default'",
            ),
            Triple(
                "bad_shared_key",
                """{"default":{"files":[{"remote":"org/repo/a.bin","local":"a.bin","sharedKey":"Shared"}]}}""",
                "Invalid sharedKey 'Shared' in variant 'default'",
            ),
            Triple(
                "bad_variant_sha",
                """{"default":{"files":[{"remote":"org/repo/a.bin","local":"a.bin","sha256":"xyz"}]}}""",
                "Invalid sha256 in variant 'default'",
            ),
        )
        val models = entries.map { (id, variants, _) -> ditVariantModel(id, variants) }

        val doc = CatalogDocumentParser.parse(catalogJson(models), isFromRemote = true)
        assertTrue(doc.models.isEmpty())
        assertEquals(
            entries.map { (id, _, reason) -> CatalogRejection(id, reason) },
            doc.rejected,
        )
    }

    @Test
    fun parseReportsUpscalerValidationErrorsThenContinues() {
        val upscalers = listOf(
            """{"name":"Up","fileUri":"org/repo/up.bin"}""",
            """{"id":"up_missing_name","fileUri":"org/repo/up.bin"}""",
            """{"id":"up_bad_backend","name":"Up","backendType":" ZImage ","fileUri":"org/repo/up.bin"}""",
            """{"id":"up_bad_uri","name":"Up","fileUri":"https://evil/up.bin"}""",
            """{"id":"up_bad_file","name":"Up","fileUri":"org/repo/up.bin","fileName":"evil.exe"}""",
            """{"id":"up_bad_sha","name":"Up","fileUri":"org/repo/up.bin","sha256":"bad"}""",
            """{"id":"up_good","name":"Good Up","fileUri":"org/repo/up.bin"}""",
        )

        val doc = CatalogDocumentParser.parse(catalogJson(upscalers = upscalers), isFromRemote = true)
        assertEquals(listOf("up_good"), doc.upscalers.map { it.id })
        assertEquals(
            listOf(
                CatalogRejection("<missing-upscaler-id>", "Invalid upscaler id"),
                CatalogRejection("up_missing_name", "Missing upscaler name"),
                CatalogRejection("up_bad_backend", "Unsupported upscaler backendType 'zimage'"),
                CatalogRejection("up_bad_uri", "Invalid upscaler fileUri 'https://evil/up.bin'"),
                CatalogRejection("up_bad_file", "Unsupported upscaler fileName 'evil.exe'"),
                CatalogRejection("up_bad_sha", "Invalid upscaler sha256"),
            ),
            doc.rejected,
        )
    }

    private fun validVariant(): String = """{"default":{"files":[{"remote":"org/repo/a.bin","local":"a.bin"}]}}"""

    private fun ditVariantModel(id: String, variantsJson: String): String = """{"id":"$id","name":"Model","backendType":"zimage","ditKind":"zimage","markerFile":"ZIMAGE","variants":$variantsJson}"""

    private fun catalogJson(
        models: List<String> = emptyList(),
        upscalers: List<String> = emptyList(),
    ): String {
        val modelsJson = models.joinToString(",")
        val upscalersJson = upscalers.joinToString(",")
        return """{"schemaVersion":1,"catalogId":"test","updatedAt":"2026-12-19","models":[$modelsJson],"upscalers":[$upscalersJson]}"""
    }
}
