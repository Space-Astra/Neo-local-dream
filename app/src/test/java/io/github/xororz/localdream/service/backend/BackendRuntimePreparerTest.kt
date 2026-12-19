package io.github.xororz.localdream.service.backend

import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackendRuntimePreparerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeAssets(files: Map<String, ByteArray>) {
        private val entries = files.toMap()
        var openCount = 0
            private set

        fun list(dir: String): List<String>? {
            val prefix = "$dir/"
            val names = entries.keys
                .filter { it.startsWith(prefix) }
                .map { it.removePrefix(prefix) }
                .filter { !it.contains('/') }
            return names.ifEmpty { null }
        }

        fun open(path: String): InputStream {
            openCount += 1
            val bytes = entries[path] ?: throw FileNotFoundException(path)
            return ByteArrayInputStream(bytes)
        }
    }

    @Test
    fun prepareRootDirCreatesRuntimeDirAndVersionStamp() {
        val filesDir = tempFolder.newFolder()
        val runtimeDir = BackendRuntimePreparer.prepareRootDir(filesDir, "runtime_libs")
        assertTrue(runtimeDir.isDirectory)
        assertEquals("runtime_libs", runtimeDir.name)
        val stamp = File(runtimeDir, BackendRuntimePreparer.RUNTIME_VERSION_FILE)
        assertEquals(BackendRuntimePreparer.RUNTIME_VERSION, stamp.readText())
    }

    @Test
    fun prepareRootDirKeepsFilesWhenVersionStampMatches() {
        val filesDir = tempFolder.newFolder()
        val runtimeDir = File(filesDir, "runtime_libs").apply { mkdirs() }
        File(runtimeDir, "keep.so").writeText("kept")
        File(runtimeDir, BackendRuntimePreparer.RUNTIME_VERSION_FILE)
            .writeText(BackendRuntimePreparer.RUNTIME_VERSION)
        val infos = mutableListOf<String>()
        val result = BackendRuntimePreparer.prepareRootDir(
            filesDir = filesDir,
            runtimeDirName = "runtime_libs",
            onInfo = { infos += it },
        )
        assertEquals(runtimeDir, result)
        assertTrue(File(result, "keep.so").exists())
        assertTrue(infos.isEmpty())
    }

    @Test
    fun prepareRootDirWipesStaleVersionAndRewritesStamp() {
        val filesDir = tempFolder.newFolder()
        val runtimeDir = File(filesDir, "runtime_libs").apply { mkdirs() }
        File(runtimeDir, "stale.so").writeText("old")
        File(runtimeDir, BackendRuntimePreparer.RUNTIME_VERSION_FILE).writeText("old_sdk")
        val infos = mutableListOf<String>()
        val result = BackendRuntimePreparer.prepareRootDir(
            filesDir = filesDir,
            runtimeDirName = "runtime_libs",
            onInfo = { infos += it },
        )
        assertFalse(File(result, "stale.so").exists())
        assertEquals(
            BackendRuntimePreparer.RUNTIME_VERSION,
            File(result, BackendRuntimePreparer.RUNTIME_VERSION_FILE).readText(),
        )
        assertEquals(listOf("Runtime dir holds another SDK version, wiping"), infos)
    }

    @Test
    fun prepareRootDirWipesExistingDirWithoutStamp() {
        val filesDir = tempFolder.newFolder()
        val runtimeDir = File(filesDir, "runtime_libs").apply { mkdirs() }
        File(runtimeDir, "stale.so").writeText("old")
        val result = BackendRuntimePreparer.prepareRootDir(filesDir, "runtime_libs")
        assertFalse(File(result, "stale.so").exists())
        assertEquals(
            BackendRuntimePreparer.RUNTIME_VERSION,
            File(result, BackendRuntimePreparer.RUNTIME_VERSION_FILE).readText(),
        )
    }

    @Test
    fun assetRulesCoverSizeAndApkTimestampConditions() {
        assertTrue(
            BackendAssetRules.needsQnnCopy(targetExists = false, targetLength = 0L) {
                fail("asset size must not be read when target is missing")
                0L
            },
        )
        assertTrue(BackendAssetRules.needsQnnCopy(targetExists = true, targetLength = 3L) { 4L })
        assertFalse(BackendAssetRules.needsQnnCopy(targetExists = true, targetLength = 4L) { 4L })

        assertTrue(BackendAssetRules.needsDitCopy(false, 0L, 0L, 4L, 10L))
        assertTrue(BackendAssetRules.needsDitCopy(true, 3L, 100L, 4L, 10L))
        assertTrue(BackendAssetRules.needsDitCopy(true, 4L, 9L, 4L, 10L))
        assertFalse(BackendAssetRules.needsDitCopy(true, 4L, 10L, 4L, 10L))

        assertTrue(BackendAssetRules.needsSafetyCheckerCopy(false, 0L, 4L))
        assertTrue(BackendAssetRules.needsSafetyCheckerCopy(true, 3L, 4L))
        assertFalse(BackendAssetRules.needsSafetyCheckerCopy(true, 4L, 4L))
    }

    @Test
    fun populateCopiesQnnAndDitAssetsWithLogs() {
        val runtimeDir = tempFolder.newFolder()
        val filesDir = tempFolder.newFolder()
        val assets = FakeAssets(
            mapOf(
                "qnnlibs/libqnn.so" to "qnn".toByteArray(),
                "ditlibs/libskel.so" to "skel".toByteArray(),
            ),
        )
        val debugs = mutableListOf<String>()
        val infos = mutableListOf<String>()
        var packageTimeCalls = 0
        val preparer = BackendRuntimeAssetPreparer(
            listAssets = assets::list,
            openAsset = assets::open,
            packageUpdateTime = {
                packageTimeCalls += 1
                123L
            },
            ditSupportedDevice = true,
            filterFlavor = false,
            onDebug = { debugs += it },
            onInfo = { infos += it },
        )
        preparer.populate(runtimeDir, filesDir)
        assertEquals("qnn", File(runtimeDir, "libqnn.so").readText())
        assertEquals("skel", File(runtimeDir, "libskel.so").readText())
        assertEquals(1, packageTimeCalls)
        assertEquals(
            listOf(
                "Copied libqnn.so from assets to runtime directory",
                "Copied libskel.so from assets to runtime directory",
            ),
            debugs,
        )
        assertEquals(listOf("QNN libraries prepared in runtime directory"), infos)
        assertFalse(File(filesDir, "safety_checker.mnn").exists())
    }

    @Test
    fun populateSkipsSameSizeQnnLibButRefreshesStaleDitSkel() {
        val runtimeDir = tempFolder.newFolder()
        val filesDir = tempFolder.newFolder()
        val existingQnn = File(runtimeDir, "libqnn.so").apply { writeText("old!") }
        val existingDit = File(runtimeDir, "libskel.so").apply { writeText("old!") }
        val apkUpdateTime = existingDit.lastModified() + 60_000L
        val assets = FakeAssets(
            mapOf(
                "qnnlibs/libqnn.so" to "new!".toByteArray(),
                "ditlibs/libskel.so" to "new!".toByteArray(),
            ),
        )
        val preparer = BackendRuntimeAssetPreparer(
            listAssets = assets::list,
            openAsset = assets::open,
            packageUpdateTime = { apkUpdateTime },
            ditSupportedDevice = true,
            filterFlavor = false,
        )
        preparer.populate(runtimeDir, filesDir)
        assertEquals("old!", existingQnn.readText())
        assertEquals("new!", existingDit.readText())
    }

    @Test
    fun populateSkipsDitAssetsAndPackageLookupOnUnsupportedDevices() {
        val runtimeDir = tempFolder.newFolder()
        val filesDir = tempFolder.newFolder()
        val assets = FakeAssets(mapOf("ditlibs/libskel.so" to "skel".toByteArray()))
        var packageTimeCalls = 0
        val preparer = BackendRuntimeAssetPreparer(
            listAssets = assets::list,
            openAsset = assets::open,
            packageUpdateTime = {
                packageTimeCalls += 1
                0L
            },
            ditSupportedDevice = false,
            filterFlavor = false,
        )
        preparer.populate(runtimeDir, filesDir)
        assertFalse(File(runtimeDir, "libskel.so").exists())
        assertEquals(0, packageTimeCalls)
        assertEquals(0, assets.openCount)
    }

    @Test
    fun populateCopiesSafetyCheckerOnlyInFilterFlavor() {
        val assets = FakeAssets(mapOf("safety_checker.mnn" to "safe".toByteArray()))
        val filesDir = tempFolder.newFolder()
        val runtimeDir = tempFolder.newFolder()
        val infos = mutableListOf<String>()
        BackendRuntimeAssetPreparer(
            listAssets = assets::list,
            openAsset = assets::open,
            packageUpdateTime = { 0L },
            ditSupportedDevice = false,
            filterFlavor = true,
            onInfo = { infos += it },
        ).populate(runtimeDir, filesDir)
        val target = File(filesDir, "safety_checker.mnn")
        assertEquals("safe", target.readText())
        assertTrue(infos.any { it.startsWith("Safety checker model copied to: ") })

        val basicFilesDir = tempFolder.newFolder()
        val basicAssets = FakeAssets(mapOf("safety_checker.mnn" to "safe".toByteArray()))
        BackendRuntimeAssetPreparer(
            listAssets = basicAssets::list,
            openAsset = basicAssets::open,
            packageUpdateTime = { 0L },
            ditSupportedDevice = false,
            filterFlavor = false,
        ).populate(tempFolder.newFolder(), basicFilesDir)
        assertFalse(File(basicFilesDir, "safety_checker.mnn").exists())
        assertEquals(0, basicAssets.openCount)
    }

    @Test
    fun populateWrapsQnnIoFailureAsRuntimeExceptionAndLogs() {
        val runtimeDir = tempFolder.newFolder()
        val filesDir = tempFolder.newFolder()
        val errors = mutableListOf<Pair<String, Throwable>>()
        val preparer = BackendRuntimeAssetPreparer(
            listAssets = { dir -> if (dir == "qnnlibs") listOf("missing.so") else null },
            openAsset = { throw IOException("asset read failed") },
            packageUpdateTime = { 0L },
            ditSupportedDevice = false,
            filterFlavor = false,
            onError = { message, error -> errors += message to error },
        )
        try {
            preparer.populate(runtimeDir, filesDir)
            fail("expected RuntimeException")
        } catch (e: RuntimeException) {
            assertEquals("Failed to prepare QNN libraries from assets", e.message)
            assertTrue(e.cause is IOException)
        }
        assertEquals(listOf("Failed to prepare QNN libraries from assets"), errors.map { it.first })
        assertTrue(errors.single().second is IOException)
    }

    @Test
    fun populateWrapsSafetyCheckerIoFailureAsRuntimeExceptionAndLogs() {
        val runtimeDir = tempFolder.newFolder()
        val filesDir = tempFolder.newFolder()
        val errors = mutableListOf<Pair<String, Throwable>>()
        val preparer = BackendRuntimeAssetPreparer(
            listAssets = { null },
            openAsset = { throw IOException("missing safety checker") },
            packageUpdateTime = { 0L },
            ditSupportedDevice = false,
            filterFlavor = true,
            onError = { message, error -> errors += message to error },
        )
        try {
            preparer.populate(runtimeDir, filesDir)
            fail("expected RuntimeException")
        } catch (e: RuntimeException) {
            assertEquals("Failed to copy safety checker model", e.message)
            assertTrue(e.cause is IOException)
        }
        assertEquals(listOf("copy safety_checker.mnn failed"), errors.map { it.first })
        assertTrue(errors.single().second is IOException)
    }
}
