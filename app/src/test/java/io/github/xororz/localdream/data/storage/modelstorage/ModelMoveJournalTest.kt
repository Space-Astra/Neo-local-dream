package io.github.xororz.localdream.data.storage.modelstorage

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelMoveJournalTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun journalMatchesRequiresExactlyBothAbsolutePaths() {
        val a = File(tmp.root, "src/unet.bin")
        val b = File(tmp.root, "dst/unet.bin")
        val paths = setOf(a.absolutePath, b.absolutePath)

        assertTrue(journalMatches(paths, a, b))
        assertTrue(journalMatches(paths, b, a))
        assertFalse(journalMatches(null, a, b))
        assertFalse(journalMatches(emptySet(), a, b))
        assertFalse(journalMatches(setOf(a.absolutePath), a, b))
        assertFalse(journalMatches(setOf(a.absolutePath, b.absolutePath, "extra"), a, b))
    }

    @Test
    fun journalRecordsBothPathsMatchesEitherDirectionAndClears() {
        val file = File(tmp.root, "journal")
        val journal = ModelMoveJournal(file)
        val a = File(tmp.root, "src/unet.bin")
        val b = File(tmp.root, "dst/unet.bin")

        assertFalse(journal.names(a, b))
        journal.record(a, b)

        assertEquals(listOf(a.absolutePath, b.absolutePath), file.readLines())
        assertTrue(journal.names(a, b))
        assertTrue(journal.names(b, a))
        assertFalse(journal.names(a, File(tmp.root, "dst/other.bin")))

        journal.clear()
        assertFalse(file.exists())
        assertFalse(journal.names(a, b))
    }

    @Test
    fun recordReplacesPreviousJournalEntry() {
        val file = File(tmp.root, "journal")
        val journal = ModelMoveJournal(file)
        val a = File(tmp.root, "a")
        val b = File(tmp.root, "b")
        val c = File(tmp.root, "c")

        journal.record(a, b)
        journal.record(a, c)

        assertFalse(journal.names(a, b))
        assertTrue(journal.names(c, a))
    }
}
