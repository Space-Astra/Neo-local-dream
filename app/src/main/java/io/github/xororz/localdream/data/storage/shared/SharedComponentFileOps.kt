package io.github.xororz.localdream.data.storage.shared

import io.github.xororz.localdream.data.storage.LinkMode
import io.github.xororz.localdream.data.storage.LinkStrategy
import java.io.File
import java.io.IOException

/**
 * File validation plus the move/copy/link fallbacks used by the shared store.
 */
internal object SharedComponentFileOps {
    fun isNonEmptyFile(file: File): Boolean = file.isFile && file.length() > 0L

    fun moveReplacing(source: File, target: File) {
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
    }

    fun materialize(
        blobFile: File,
        targetFile: File,
        allowLink: Boolean,
        linkStrategy: LinkStrategy,
    ): LinkMode {
        targetFile.parentFile?.mkdirs()
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (allowLink) {
            val linked = linkStrategy.tryLink(blobFile, targetFile)
            if (linked != null && targetFile.exists()) {
                return linked
            }
        }
        val tmp = File(targetFile.parentFile, "${targetFile.name}.copytmp")
        try {
            blobFile.copyTo(tmp, overwrite = true)
            moveReplacing(tmp, targetFile)
        } catch (e: Exception) {
            tmp.delete()
            throw IOException("Failed to materialize shared component ${blobFile.name}", e)
        }
        return LinkMode.COPY
    }
}
