package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.DownloadTransferHelpers
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream

internal fun verifyDownloadedFileOrThrow(
    file: File,
    expectedSha256: String?,
    onVerifying: () -> Unit,
    mismatchMessage: () -> String,
) {
    if (expectedSha256.isNullOrBlank()) return
    onVerifying()
    if (!DownloadTransferHelpers.verifyFileSha256(file, expectedSha256)) {
        file.delete()
        throw IOException(mismatchMessage())
    }
}

internal fun moveDownloadedFile(
    source: File,
    destination: File,
    deleteDestinationFirst: Boolean = false,
) {
    if (deleteDestinationFirst && destination.exists()) destination.delete()
    if (!source.renameTo(destination)) {
        source.copyTo(destination, overwrite = true)
        source.delete()
    }
}

internal fun extractZipEntries(zipFile: File, destDir: File) {
    ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
            if (!entry.isDirectory) {
                val fileName = resolveZipEntryFileName(entry.name)
                if (fileName != null) {
                    val file = File(destDir, fileName)
                    BufferedOutputStream(FileOutputStream(file)).use { output ->
                        zis.copyTo(output)
                    }
                }
            }
            zis.closeEntry()
            entry = zis.nextEntry
        }
    }
}
