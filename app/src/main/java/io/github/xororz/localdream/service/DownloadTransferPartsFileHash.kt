package io.github.xororz.localdream.service

import java.io.File
import java.security.MessageDigest

internal fun verifyExpectedFileSha256(file: File, expectedSha256: String?): Boolean {
    if (expectedSha256.isNullOrBlank()) return true
    if (!file.isFile) return false
    val actual = computeFileContentSha256(file)
    return actual.equals(expectedSha256.trim(), ignoreCase = true)
}

internal fun computeFileContentSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered(64 * 1024).use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
