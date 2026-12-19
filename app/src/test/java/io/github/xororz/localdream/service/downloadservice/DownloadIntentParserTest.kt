package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadFileEntry
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadIntentParserTest {
    private class FakeIntentReader(
        override val action: String? = null,
        private val strings: Map<String, String?> = emptyMap(),
        private val booleans: Map<String, Boolean> = emptyMap(),
        private val stringLists: Map<String, List<String>> = emptyMap(),
    ) : DownloadIntentReader {
        override fun getStringExtra(key: String): String? = strings[key]

        override fun getBooleanExtra(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue

        override fun getStringArrayListExtra(key: String): List<String>? = stringLists[key]
    }

    private fun controlReader(action: String, modelId: String? = null): FakeIntentReader = FakeIntentReader(
        action = action,
        strings = modelId?.let { mapOf(ModelDownloadService.EXTRA_MODEL_ID to it) }.orEmpty(),
    )

    @Test
    fun serviceActionAndExtraConstantsStayStable() {
        assertEquals("action_start_download", ModelDownloadService.ACTION_START_DOWNLOAD)
        assertEquals("action_enqueue_download", ModelDownloadService.ACTION_ENQUEUE_DOWNLOAD)
        assertEquals("action_pause_download", ModelDownloadService.ACTION_PAUSE_DOWNLOAD)
        assertEquals("action_resume_download", ModelDownloadService.ACTION_RESUME_DOWNLOAD)
        assertEquals("action_retry_download", ModelDownloadService.ACTION_RETRY_DOWNLOAD)
        assertEquals("action_cancel_download", ModelDownloadService.ACTION_CANCEL_DOWNLOAD)
        assertEquals("action_dismiss_failed", ModelDownloadService.ACTION_DISMISS_FAILED)

        assertEquals("model_id", ModelDownloadService.EXTRA_MODEL_ID)
        assertEquals("model_name", ModelDownloadService.EXTRA_MODEL_NAME)
        assertEquals("file_url", ModelDownloadService.EXTRA_FILE_URL)
        assertEquals("is_zip", ModelDownloadService.EXTRA_IS_ZIP)
        assertEquals("model_type", ModelDownloadService.EXTRA_MODEL_TYPE)
        assertEquals("sd", ModelDownloadService.TYPE_SD)
        assertEquals("upscaler", ModelDownloadService.TYPE_UPSCALER)
        assertEquals("multi_file", ModelDownloadService.TYPE_MULTI_FILE)
        assertEquals("file_names", ModelDownloadService.EXTRA_FILE_NAMES)
        assertEquals("marker_file", ModelDownloadService.EXTRA_MARKER_FILE)
        assertEquals("shared_keys", ModelDownloadService.EXTRA_SHARED_KEYS)
        assertEquals("file_sha256s", ModelDownloadService.EXTRA_FILE_SHA256S)
        assertEquals("expected_sha256", ModelDownloadService.EXTRA_EXPECTED_SHA256)
        assertEquals("target_file_name", ModelDownloadService.EXTRA_TARGET_FILE_NAME)
    }

    @Test
    fun nullReaderUnknownActionAndWrongCaseProduceNoOp() {
        assertEquals(DownloadServiceCommand.NoOp, DownloadIntentParser.parse(null))
        assertEquals(DownloadServiceCommand.NoOp, DownloadIntentParser.parse(FakeIntentReader(action = null)))
        assertEquals(
            DownloadServiceCommand.NoOp,
            DownloadIntentParser.parse(FakeIntentReader(action = "unknown_action")),
        )
        assertEquals(
            DownloadServiceCommand.NoOp,
            DownloadIntentParser.parse(FakeIntentReader(action = "action_start_download ")),
        )
        assertEquals(
            DownloadServiceCommand.NoOp,
            DownloadIntentParser.parse(FakeIntentReader(action = "ACTION_START_DOWNLOAD")),
        )
    }

    @Test
    fun startAndEnqueueParseMinimalSpecWithLegacyDefaults() {
        val actions = listOf(
            ModelDownloadService.ACTION_START_DOWNLOAD,
            ModelDownloadService.ACTION_ENQUEUE_DOWNLOAD,
        )
        for (action in actions) {
            val command = DownloadIntentParser.parse(
                FakeIntentReader(
                    action = action,
                    strings = mapOf(
                        ModelDownloadService.EXTRA_MODEL_ID to "sd_xl",
                        ModelDownloadService.EXTRA_FILE_URL to "https://example.test/sd_xl.zip",
                    ),
                ),
            )
            assertEquals(
                DownloadServiceCommand.Start(
                    DownloadTaskSpec(
                        modelId = "sd_xl",
                        modelName = "sd_xl",
                        fileUrl = "https://example.test/sd_xl.zip",
                        isZip = false,
                        modelType = ModelDownloadService.TYPE_SD,
                    ),
                ),
                command,
            )
        }
    }

    @Test
    fun startRequiresNonNullModelIdAndFileUrl() {
        val noId = FakeIntentReader(
            action = ModelDownloadService.ACTION_START_DOWNLOAD,
            strings = mapOf(ModelDownloadService.EXTRA_FILE_URL to "https://example.test/a.bin"),
        )
        assertEquals(DownloadServiceCommand.NoOp, DownloadIntentParser.parse(noId))

        val noUrl = FakeIntentReader(
            action = ModelDownloadService.ACTION_START_DOWNLOAD,
            strings = mapOf(ModelDownloadService.EXTRA_MODEL_ID to "m1"),
        )
        assertEquals(DownloadServiceCommand.NoOp, DownloadIntentParser.parse(noUrl))

        val emptyNonNullId = FakeIntentReader(
            action = ModelDownloadService.ACTION_START_DOWNLOAD,
            strings = mapOf(
                ModelDownloadService.EXTRA_MODEL_ID to "",
                ModelDownloadService.EXTRA_FILE_URL to "https://example.test/a.bin",
            ),
        )
        val command = DownloadIntentParser.parse(emptyNonNullId) as DownloadServiceCommand.Start
        assertEquals("", command.spec.modelId)
        assertEquals("", command.spec.modelName)
    }

    @Test
    fun parseSpecMapsEveryExplicitExtra() {
        val reader = FakeIntentReader(
            action = ModelDownloadService.ACTION_ENQUEUE_DOWNLOAD,
            strings = mapOf(
                ModelDownloadService.EXTRA_MODEL_ID to "flux_dit",
                ModelDownloadService.EXTRA_MODEL_NAME to "FLUX DiT",
                ModelDownloadService.EXTRA_FILE_URL to "https://huggingface.co/org/repo",
                ModelDownloadService.EXTRA_MODEL_TYPE to ModelDownloadService.TYPE_MULTI_FILE,
                ModelDownloadService.EXTRA_MARKER_FILE to ".complete",
                ModelDownloadService.EXTRA_TARGET_FILE_NAME to "model.mnn",
                ModelDownloadService.EXTRA_EXPECTED_SHA256 to "abc123",
            ),
            booleans = mapOf(ModelDownloadService.EXTRA_IS_ZIP to true),
            stringLists = mapOf(
                ModelDownloadService.EXTRA_FILE_NAMES to listOf(
                    "dit/flux.safetensors|dit.safetensors",
                    "vae/deep/flux_vae.safetensors",
                    "https://cdn.example.test/t5/encoder.safetensors",
                    "clip/clip_l.bin|clip.bin",
                ),
                ModelDownloadService.EXTRA_SHARED_KEYS to listOf("shared_dit", "", "  "),
                ModelDownloadService.EXTRA_FILE_SHA256S to listOf("deadbeef", "cafebabe", ""),
            ),
        )

        assertEquals(
            DownloadTaskSpec(
                modelId = "flux_dit",
                modelName = "FLUX DiT",
                fileUrl = "https://huggingface.co/org/repo",
                isZip = true,
                modelType = ModelDownloadService.TYPE_MULTI_FILE,
                fileEntries = listOf(
                    DownloadFileEntry("dit/flux.safetensors", "dit.safetensors", "shared_dit", "deadbeef"),
                    DownloadFileEntry("vae/deep/flux_vae.safetensors", "flux_vae.safetensors", null, "cafebabe"),
                    DownloadFileEntry(
                        "https://cdn.example.test/t5/encoder.safetensors",
                        "encoder.safetensors",
                        null,
                        null,
                    ),
                    DownloadFileEntry("clip/clip_l.bin", "clip.bin", null, null),
                ),
                markerFile = ".complete",
                targetFileName = "model.mnn",
                expectedSha256 = "abc123",
            ),
            DownloadIntentParser.parseSpec(reader),
        )
    }

    @Test
    fun controlActionsMapModelIdAndRequireItOnlyForResumeRetryAndDismiss() {
        assertEquals(
            DownloadServiceCommand.Pause(null),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_PAUSE_DOWNLOAD)),
        )
        assertEquals(
            DownloadServiceCommand.Pause("m1"),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_PAUSE_DOWNLOAD, "m1")),
        )
        assertEquals(
            DownloadServiceCommand.Resume("m1"),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_RESUME_DOWNLOAD, "m1")),
        )
        assertEquals(
            DownloadServiceCommand.NoOp,
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_RESUME_DOWNLOAD)),
        )
        assertEquals(
            DownloadServiceCommand.Resume("m2"),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_RETRY_DOWNLOAD, "m2")),
        )
        assertEquals(
            DownloadServiceCommand.NoOp,
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_RETRY_DOWNLOAD)),
        )
        assertEquals(
            DownloadServiceCommand.Cancel(null),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_CANCEL_DOWNLOAD)),
        )
        assertEquals(
            DownloadServiceCommand.Cancel("m1"),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, "m1")),
        )
        assertEquals(
            DownloadServiceCommand.DismissFailed("m1"),
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_DISMISS_FAILED, "m1")),
        )
        assertEquals(
            DownloadServiceCommand.NoOp,
            DownloadIntentParser.parse(controlReader(ModelDownloadService.ACTION_DISMISS_FAILED)),
        )
    }

    @Test
    fun parseDownloadFileEntriesUsesPipeOverrideAndBlankMetadataRules() {
        val entries = parseDownloadFileEntries(
            rawFileNames = listOf(
                "dir/sub/file.bin",
                "remote.bin|custom/name.bin",
                "a|b|c",
                "|fallback/only.bin",
            ),
            sharedKeys = listOf(" ", "key", ""),
            fileShas = listOf("", "sha2"),
        )

        assertEquals(
            listOf(
                DownloadFileEntry("dir/sub/file.bin", "file.bin", null, null),
                DownloadFileEntry("remote.bin", "custom/name.bin", "key", "sha2"),
                DownloadFileEntry("a", "b|c", null, null),
                DownloadFileEntry("", "fallback/only.bin", null, null),
            ),
            entries,
        )
        assertTrue(parseDownloadFileEntries(emptyList(), emptyList(), emptyList()).isEmpty())
    }
}
