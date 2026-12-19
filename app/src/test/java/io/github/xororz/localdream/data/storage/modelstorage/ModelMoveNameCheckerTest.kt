package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.Location
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelMoveNameCheckerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val noReserved: (String, Boolean) -> Boolean = { _, _ -> false }

    private fun mkdir(parent: File, relative: String): File = File(parent, relative).apply { mkdirs() }

    @Test
    fun findReportsExistingDestinationEntriesAndSkipsTakenWhenResuming() {
        val src = tmp.newFolder("src")
        val dst = tmp.newFolder("dst")
        mkdir(src, "models/model_a")
        mkdir(src, "models/model_b")
        mkdir(dst, "models/model_a")
        mkdir(dst, "models/model_c")

        val fresh = ModelMoveNameChecker.find(src, dst, Location.INTERNAL, resuming = false, noReserved)
        val resumed = ModelMoveNameChecker.find(src, dst, Location.INTERNAL, resuming = true, noReserved)

        assertTrue(fresh.clashes.isEmpty())
        assertEquals(listOf("model_a"), fresh.taken)
        assertTrue(resumed.clashes.isEmpty())
        assertTrue(resumed.taken.isEmpty())
    }

    @Test
    fun findReportsCaseTwinForDownloadsEvenWhileResuming() {
        val src = tmp.newFolder("src")
        val dst = tmp.newFolder("dst")
        mkdir(src, "models/my_model")
        mkdir(dst, "models/My_Model")

        val conflicts = ModelMoveNameChecker.find(src, dst, Location.DOWNLOADS, resuming = true, noReserved)

        assertEquals(listOf("my_model / My_Model"), conflicts.clashes)
        assertTrue(conflicts.taken.isEmpty())
    }
}
