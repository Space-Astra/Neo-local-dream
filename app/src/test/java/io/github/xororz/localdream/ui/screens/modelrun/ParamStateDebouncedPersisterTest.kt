package io.github.xororz.localdream.ui.screens.modelrun

import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParamStateDebouncedPersisterTest {
    @Test
    fun schedule_debouncesRapidCallsAndPersistsLatestSample() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        var sample = "first"
        val persisted = mutableListOf<String>()
        val persister = ParamStateDebouncedPersister<String>(
            scope = this,
            ioDispatcher = dispatcher,
            delayMillis = 30L,
            sample = { sample },
            persist = { persisted += it },
        )

        persister.schedule()
        sample = "second"
        persister.schedule()
        sample = "third"
        persister.schedule()
        delay(150)

        assertEquals(listOf("third"), persisted)
    }

    @Test
    fun schedule_samplesOnlyWhenTheDelayFires() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        var sample = "before"
        val persisted = mutableListOf<String>()
        val persister = ParamStateDebouncedPersister<String>(
            scope = this,
            ioDispatcher = dispatcher,
            delayMillis = 30L,
            sample = { sample },
            persist = { persisted += it },
        )

        persister.schedule()
        sample = "after"

        delay(150)
        assertEquals(listOf("after"), persisted)
    }

    @Test
    fun cancel_dropsPendingRunAndAllowsReschedule() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        var sample = "a"
        val persisted = mutableListOf<String>()
        val persister = ParamStateDebouncedPersister<String>(
            scope = this,
            ioDispatcher = dispatcher,
            delayMillis = 30L,
            sample = { sample },
            persist = { persisted += it },
        )

        persister.schedule()
        persister.cancel()
        delay(120)
        assertTrue(persisted.isEmpty())

        sample = "b"
        persister.schedule()
        delay(150)
        assertEquals(listOf("b"), persisted)
    }

    @Test
    fun schedule_canPersistAgainAfterPreviousRunCompletes() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        var sample = "a"
        val persisted = mutableListOf<String>()
        val persister = ParamStateDebouncedPersister<String>(
            scope = this,
            ioDispatcher = dispatcher,
            delayMillis = 30L,
            sample = { sample },
            persist = { persisted += it },
        )

        persister.schedule()
        delay(150)
        sample = "b"
        persister.schedule()
        delay(150)

        assertEquals(listOf("a", "b"), persisted)
    }

    @Test
    fun independentPersisters_doNotCancelEachOther() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val firstPersisted = mutableListOf<String>()
        val secondPersisted = mutableListOf<String>()
        val first = ParamStateDebouncedPersister<String>(
            scope = this,
            ioDispatcher = dispatcher,
            delayMillis = 30L,
            sample = { "all" },
            persist = { firstPersisted += it },
        )
        val second = ParamStateDebouncedPersister<String>(
            scope = this,
            ioDispatcher = dispatcher,
            delayMillis = 30L,
            sample = { "ultrafix" },
            persist = { secondPersisted += it },
        )

        first.schedule()
        second.schedule()
        delay(150)

        assertEquals(listOf("all"), firstPersisted)
        assertEquals(listOf("ultrafix"), secondPersisted)
    }
}
