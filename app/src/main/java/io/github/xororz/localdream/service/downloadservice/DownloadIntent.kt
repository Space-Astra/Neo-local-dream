package io.github.xororz.localdream.service.downloadservice

import android.content.Intent
import io.github.xororz.localdream.service.DownloadFileEntry
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.ModelDownloadService

internal sealed interface DownloadServiceCommand {
    data class Start(val spec: DownloadTaskSpec) : DownloadServiceCommand
    data class Pause(val modelId: String?) : DownloadServiceCommand
    data class Resume(val modelId: String) : DownloadServiceCommand
    data class Cancel(val modelId: String?) : DownloadServiceCommand
    data class DismissFailed(val modelId: String) : DownloadServiceCommand
    data object NoOp : DownloadServiceCommand
}

internal interface DownloadIntentReader {
    val action: String?
    fun getStringExtra(key: String): String?
    fun getBooleanExtra(key: String, defaultValue: Boolean): Boolean
    fun getStringArrayListExtra(key: String): List<String>?
}

internal class DownloadIntentReaderAdapter(
    private val intent: Intent,
) : DownloadIntentReader {
    override val action: String? get() = intent.action

    override fun getStringExtra(key: String): String? = intent.getStringExtra(key)

    override fun getBooleanExtra(key: String, defaultValue: Boolean): Boolean = intent.getBooleanExtra(key, defaultValue)

    override fun getStringArrayListExtra(key: String): List<String>? = intent.getStringArrayListExtra(key)
}

internal object DownloadIntentParser {
    fun parse(reader: DownloadIntentReader?): DownloadServiceCommand {
        if (reader == null) return DownloadServiceCommand.NoOp
        return when (reader.action) {
            ModelDownloadService.ACTION_START_DOWNLOAD,
            ModelDownloadService.ACTION_ENQUEUE_DOWNLOAD,
            -> parseSpec(reader)?.let(DownloadServiceCommand::Start) ?: DownloadServiceCommand.NoOp

            ModelDownloadService.ACTION_PAUSE_DOWNLOAD -> DownloadServiceCommand.Pause(
                reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_ID),
            )

            ModelDownloadService.ACTION_RESUME_DOWNLOAD,
            ModelDownloadService.ACTION_RETRY_DOWNLOAD,
            -> reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_ID)
                ?.let(DownloadServiceCommand::Resume)
                ?: DownloadServiceCommand.NoOp

            ModelDownloadService.ACTION_CANCEL_DOWNLOAD -> DownloadServiceCommand.Cancel(
                reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_ID),
            )

            ModelDownloadService.ACTION_DISMISS_FAILED -> reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_ID)
                ?.let(DownloadServiceCommand::DismissFailed)
                ?: DownloadServiceCommand.NoOp

            else -> DownloadServiceCommand.NoOp
        }
    }

    fun parseSpec(reader: DownloadIntentReader): DownloadTaskSpec? {
        val modelId = reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_ID) ?: return null
        val modelName = reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_NAME) ?: modelId
        val fileUrl = reader.getStringExtra(ModelDownloadService.EXTRA_FILE_URL) ?: return null
        val isZip = reader.getBooleanExtra(ModelDownloadService.EXTRA_IS_ZIP, false)
        val modelType = reader.getStringExtra(ModelDownloadService.EXTRA_MODEL_TYPE) ?: ModelDownloadService.TYPE_SD
        val entries = parseDownloadFileEntries(
            rawFileNames = reader.getStringArrayListExtra(ModelDownloadService.EXTRA_FILE_NAMES).orEmpty(),
            sharedKeys = reader.getStringArrayListExtra(ModelDownloadService.EXTRA_SHARED_KEYS).orEmpty(),
            fileShas = reader.getStringArrayListExtra(ModelDownloadService.EXTRA_FILE_SHA256S).orEmpty(),
        )
        return DownloadTaskSpec(
            modelId = modelId,
            modelName = modelName,
            fileUrl = fileUrl,
            isZip = isZip,
            modelType = modelType,
            fileEntries = entries,
            markerFile = reader.getStringExtra(ModelDownloadService.EXTRA_MARKER_FILE),
            targetFileName = reader.getStringExtra(ModelDownloadService.EXTRA_TARGET_FILE_NAME),
            expectedSha256 = reader.getStringExtra(ModelDownloadService.EXTRA_EXPECTED_SHA256),
        )
    }
}

internal fun parseDownloadFileEntries(
    rawFileNames: List<String>,
    sharedKeys: List<String>,
    fileShas: List<String>,
): List<DownloadFileEntry> = rawFileNames.mapIndexed { idx, entry ->
    val remote = entry.substringBefore('|')
    val local = entry.substringAfter('|', remote.substringAfterLast('/'))
    val sharedKey = sharedKeys.getOrNull(idx)?.takeIf { it.isNotBlank() }
    val sha = fileShas.getOrNull(idx)?.takeIf { it.isNotBlank() }
    DownloadFileEntry(remote = remote, local = local, sharedKey = sharedKey, sha256 = sha)
}
