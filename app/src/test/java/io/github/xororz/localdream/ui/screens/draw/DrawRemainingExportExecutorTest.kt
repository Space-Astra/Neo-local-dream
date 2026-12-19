package io.github.xororz.localdream.ui.screens.draw

import java.util.concurrent.Executors
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawRemainingExportExecutorTest {
    private fun CoroutineScope.exportExecutor(renderDispatcher: CoroutineDispatcher) = DrawRemainingExportExecutor(
        scope = this,
        renderDispatcher = renderDispatcher,
    )

    @Test
    fun launch_rendersOnWorkerAndDeliversResultOnCallerBeforeFinishing() = runBlocking {
        val callerThread = Thread.currentThread().name
        val worker = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "draw-export-test")
        }.asCoroutineDispatcher()
        try {
            val events = mutableListOf<String>()
            var renderedThread = ""
            var callbackThread = ""
            val job = exportExecutor(worker).launch(
                render = {
                    renderedThread = Thread.currentThread().name
                    events += "render"
                    42
                },
                onSuccess = { value: Int ->
                    callbackThread = Thread.currentThread().name
                    events += "success:$value"
                },
                onFailure = { events += "failure" },
                onFinished = { events += "finished" },
            )

            job.join()

            assertTrue(renderedThread.startsWith("draw-export-test"))
            assertTrue(callbackThread.startsWith(callerThread.substringBefore(" @coroutine")))
            assertEquals(listOf("render", "success:42", "finished"), events)
            assertFalse(job.isCancelled)
            assertTrue(job.isCompleted)
        } finally {
            worker.close()
        }
    }

    @Test
    fun launch_reportsRenderFailureAndStillFinishes() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val failure = IllegalStateException("render failed")
        var received: Exception? = null
        var successCalled = false
        var finishedCalls = 0

        val job = exportExecutor(dispatcher).launch(
            render = { throw failure },
            onSuccess = { _: Int -> successCalled = true },
            onFailure = { received = it },
            onFinished = { finishedCalls++ },
        )

        job.join()

        assertTrue(received is IllegalStateException)
        assertEquals("render failed", received?.message)
        assertFalse(successCalled)
        assertEquals(1, finishedCalls)
        assertFalse(job.isCancelled)
        assertTrue(job.isCompleted)
    }

    @Test
    fun launch_reportsSuccessCallbackFailureAndFinishes() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val callbackFailure = IllegalStateException("save callback failed")
        var received: Exception? = null
        var finishedCalls = 0

        val job = exportExecutor(dispatcher).launch(
            render = { "rendered" },
            onSuccess = { _: String -> throw callbackFailure },
            onFailure = { received = it },
            onFinished = { finishedCalls++ },
        )

        job.join()

        assertSame(callbackFailure, received)
        assertEquals(1, finishedCalls)
        assertFalse(job.isCancelled)
        assertTrue(job.isCompleted)
    }

    @Test
    fun launch_rethrowsCancellationWithoutReportingFailure() = runBlocking {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val events = mutableListOf<String>()

        val job = exportExecutor(dispatcher).launch(
            render = { throw CancellationException("cancelled") },
            onSuccess = { _: Int -> events += "success" },
            onFailure = { events += "failure" },
            onFinished = { events += "finished" },
        )

        job.join()

        assertTrue(job.isCancelled)
        assertEquals(listOf("finished"), events)
    }
}
