package io.github.xororz.localdream.data.storage.modelstorage

import io.github.xororz.localdream.data.ModelStorage.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelMoveNameRulesTest {
    private val noReserved: (String, Boolean) -> Boolean = { _, _ -> false }

    @Test
    fun clashesAreNotCheckedForInternalStorage() {
        var reservedCalls = 0
        val result = ModelMoveNameRules.clashes(
            to = Location.INTERNAL,
            subdir = ModelStorageLayout.MODELS_DIR,
            names = listOf("Foo", "foo", "AnythingV5"),
            destinationNames = listOf("FOO"),
            isReserved = { _, _ ->
                reservedCalls++
                true
            },
        )

        assertTrue(result.isEmpty())
        assertEquals(0, reservedCalls)
    }

    @Test
    fun caseInsensitiveDuplicatesAreGroupedInSourceOrder() {
        val result = ModelMoveNameRules.clashes(
            to = Location.DOWNLOADS,
            subdir = ModelStorageLayout.MODELS_DIR,
            names = listOf("Foo", "foo", "Bar", "bar", "baz"),
            destinationNames = emptyList(),
            isReserved = noReserved,
        )

        assertEquals(listOf("Foo / foo", "Bar / bar"), result)
    }

    @Test
    fun destinationCaseTwinIsReportedButExactSameNameIsLeftToTakenCheck() {
        val result = ModelMoveNameRules.clashes(
            to = Location.DOWNLOADS,
            subdir = ModelStorageLayout.MODELS_DIR,
            names = listOf("Foo", "bar", "Baz", "extra"),
            destinationNames = listOf("foo", "bar", "baz"),
            isReserved = noReserved,
        )

        assertEquals(listOf("Foo / foo", "Baz / baz"), result)
    }

    @Test
    fun customModelNameReservedOnlyInAnotherCaseClashesOnlyUnderModels() {
        val reserved: (String, Boolean) -> Boolean = { id, ignoreCase ->
            if (ignoreCase) id.equals("anythingv5", ignoreCase = true) else id == "anythingv5"
        }
        val names = listOf("AnythingV5", "custom")

        val models = ModelMoveNameRules.clashes(
            to = Location.DOWNLOADS,
            subdir = ModelStorageLayout.MODELS_DIR,
            names = names,
            destinationNames = emptyList(),
            isReserved = reserved,
        )
        val embeddings = ModelMoveNameRules.clashes(
            to = Location.DOWNLOADS,
            subdir = "embeddings",
            names = names,
            destinationNames = emptyList(),
            isReserved = reserved,
        )
        val exactBuiltIn = ModelMoveNameRules.clashes(
            to = Location.DOWNLOADS,
            subdir = ModelStorageLayout.MODELS_DIR,
            names = listOf("anythingv5", "custom"),
            destinationNames = emptyList(),
            isReserved = reserved,
        )

        assertEquals(listOf("AnythingV5"), models)
        assertTrue(embeddings.isEmpty())
        assertTrue(exactBuiltIn.isEmpty())
    }

    @Test
    fun duplicateGroupsComeBeforeTwinAndReservedNameClashes() {
        val reserved: (String, Boolean) -> Boolean = { id, ignoreCase ->
            if (ignoreCase) id.equals("anythingv5", ignoreCase = true) else id == "anythingv5"
        }
        val result = ModelMoveNameRules.clashes(
            to = Location.DOWNLOADS,
            subdir = ModelStorageLayout.MODELS_DIR,
            names = listOf("AnythingV5", "Mini", "mini"),
            destinationNames = listOf("MINI"),
            isReserved = reserved,
        )

        assertEquals(
            listOf("Mini / mini", "AnythingV5", "Mini / MINI", "mini / MINI"),
            result,
        )
    }

    @Test
    fun takenListsDestinationMatchesOnlyWhenNotResuming() {
        var checks = 0
        val existsAtDestination: (String) -> Boolean = { name ->
            checks++
            name == "b" || name == "c"
        }

        assertEquals(
            listOf("b", "c"),
            ModelMoveNameRules.taken(listOf("a", "b", "c"), resuming = false, existsAtDestination),
        )
        assertEquals(3, checks)

        checks = 0
        assertTrue(ModelMoveNameRules.taken(listOf("a", "b", "c"), resuming = true, existsAtDestination).isEmpty())
        assertEquals(0, checks)
    }
}
