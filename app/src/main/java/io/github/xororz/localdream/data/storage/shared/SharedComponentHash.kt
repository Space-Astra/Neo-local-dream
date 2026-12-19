package io.github.xororz.localdream.data.storage.shared

import java.io.File
import java.security.MessageDigest

/**
 * SHA-256 streaming plus the reusable-blob size/hash acceptance rule.
 */
internal object SharedComponentHash {
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(64 * 1024).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Returns whether a non-empty blob file satisfies the optional expected size/hash.
     * A cached digest that already matches [expectedSha256] (ignoring case) avoids reading
     * the file; otherwise [computeSha256] is invoked to verify the actual bytes.
     */
    fun matchesExpected(
        actualSize: Long,
        cachedSha256: String?,
        expectedSize: Long,
        expectedSha256: String?,
        computeSha256: () -> String,
    ): Boolean {
        if (expectedSize > 0L && actualSize != expectedSize) return false
        if (!expectedSha256.isNullOrBlank()) {
            val actualSha = cachedSha256?.takeIf { it.equals(expectedSha256, ignoreCase = true) }
                ?: computeSha256()
            if (!actualSha.equals(expectedSha256, ignoreCase = true)) return false
        }
        return true
    }
}
