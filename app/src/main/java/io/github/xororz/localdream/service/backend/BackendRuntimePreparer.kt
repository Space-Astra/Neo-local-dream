package io.github.xororz.localdream.service.backend

import java.io.File
import java.io.IOException
import java.io.InputStream

internal object BackendRuntimePreparer {
    const val RUNTIME_VERSION = "qnn_2_51_0_260929"
    const val RUNTIME_VERSION_FILE = ".runtime_version"

    // One reused dir, stamped with the SDK it holds. Per-file copying only
    // refreshes libs whose size changed, so an SDK bump would otherwise
    // leave same-size stale libs and libs the new SDK dropped behind;
    // wiping on a stamp mismatch keeps the dir exactly one version's worth.
    fun prepareRootDir(
        filesDir: File,
        runtimeDirName: String,
        onInfo: (String) -> Unit = {},
        onWarn: (String, Throwable) -> Unit = { _, _ -> },
    ): File {
        val runtimeDir = File(filesDir, runtimeDirName)
        val stamp = File(runtimeDir, RUNTIME_VERSION_FILE)
        if (runtimeDir.exists() &&
            runCatching { stamp.readText() }.getOrNull() != RUNTIME_VERSION
        ) {
            onInfo("Runtime dir holds another SDK version, wiping")
            runtimeDir.deleteRecursively()
        }
        if (!runtimeDir.exists()) runtimeDir.mkdirs()
        runCatching { stamp.writeText(RUNTIME_VERSION) }
            .onFailure { onWarn("Write runtime version stamp failed", it) }
        return runtimeDir
    }
}

internal object BackendAssetRules {
    fun needsQnnCopy(
        targetExists: Boolean,
        targetLength: Long,
        readAssetSize: () -> Long,
    ): Boolean = !targetExists || targetLength != readAssetSize()

    fun needsDitCopy(
        targetExists: Boolean,
        targetLength: Long,
        targetLastModified: Long,
        assetSize: Long,
        apkUpdateTime: Long,
    ): Boolean = !targetExists || targetLength != assetSize || targetLastModified < apkUpdateTime

    fun needsSafetyCheckerCopy(
        targetExists: Boolean,
        targetLength: Long,
        assetSize: Long,
    ): Boolean = !targetExists || targetLength != assetSize
}

internal class BackendRuntimeAssetPreparer(
    private val listAssets: (String) -> List<String>?,
    private val openAsset: (String) -> InputStream,
    private val packageUpdateTime: () -> Long,
    private val ditSupportedDevice: Boolean,
    private val filterFlavor: Boolean,
    private val onDebug: (String) -> Unit = {},
    private val onInfo: (String) -> Unit = {},
    private val onError: (String, Throwable) -> Unit = { _, _ -> },
) {
    fun populate(runtimeDir: File, filesDir: File) {
        try {
            listAssets("qnnlibs")?.forEach { fileName ->
                val targetLib = File(runtimeDir, fileName)
                val needsCopy = BackendAssetRules.needsQnnCopy(
                    targetExists = targetLib.exists(),
                    targetLength = targetLib.length(),
                    readAssetSize = { assetSize("qnnlibs/$fileName") },
                )
                if (needsCopy) {
                    copyAsset("qnnlibs/$fileName", targetLib)
                    onDebug("Copied $fileName from assets to runtime directory")
                }
                targetLib.setReadable(true, true)
                targetLib.setExecutable(true, true)
            }
            onInfo("QNN libraries prepared in runtime directory")

            // The DiT engine's Hexagon skels share this directory: it is
            // already on the DSP search path, and they are only useful on
            // the devices whose HTP version the engine covers.
            if (ditSupportedDevice) {
                // Skel rebuilds often keep the exact (page-aligned) size,
                // so also refresh any copy older than the installed APK.
                val apkUpdateTime = packageUpdateTime()
                listAssets("ditlibs")?.forEach { fileName ->
                    val target = File(runtimeDir, fileName)
                    val assetSize = assetSize("ditlibs/$fileName")
                    val needsCopy = BackendAssetRules.needsDitCopy(
                        targetExists = target.exists(),
                        targetLength = target.length(),
                        targetLastModified = target.lastModified(),
                        assetSize = assetSize,
                        apkUpdateTime = apkUpdateTime,
                    )
                    if (needsCopy) {
                        copyAsset("ditlibs/$fileName", target)
                        onDebug("Copied $fileName from assets to runtime directory")
                    }
                    target.setReadable(true, true)
                    target.setExecutable(true, true)
                }
            }
        } catch (e: IOException) {
            onError("Failed to prepare QNN libraries from assets", e)
            throw RuntimeException("Failed to prepare QNN libraries from assets", e)
        }

        if (filterFlavor) {
            try {
                val safetyCheckerTarget = File(filesDir, "safety_checker.mnn")
                val assetSize = assetSize("safety_checker.mnn")
                val needsCopy = BackendAssetRules.needsSafetyCheckerCopy(
                    targetExists = safetyCheckerTarget.exists(),
                    targetLength = safetyCheckerTarget.length(),
                    assetSize = assetSize,
                )
                if (needsCopy) {
                    copyAsset("safety_checker.mnn", safetyCheckerTarget)
                    onInfo("Safety checker model copied to: ${safetyCheckerTarget.absolutePath}")
                }
                safetyCheckerTarget.setReadable(true, true)
            } catch (e: IOException) {
                onError("copy safety_checker.mnn failed", e)
                throw RuntimeException("Failed to copy safety checker model", e)
            }
        }
    }

    private fun assetSize(path: String): Long = openAsset(path).use { it.available().toLong() }

    private fun copyAsset(assetPath: String, target: File) {
        openAsset(assetPath).use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        }
    }
}
