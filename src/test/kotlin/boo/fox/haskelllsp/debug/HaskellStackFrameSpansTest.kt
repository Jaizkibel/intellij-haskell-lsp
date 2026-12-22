package boo.fox.haskelllsp.debug

import org.eclipse.lsp4j.debug.StackFrame
import org.eclipse.lsp4j.debug.StackTraceArguments
import org.eclipse.lsp4j.debug.StackTraceResponse
import org.eclipse.lsp4j.debug.StepInArguments
import org.eclipse.lsp4j.debug.ThreadsResponse
import org.eclipse.lsp4j.debug.services.IDebugProtocolServer
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class HaskellStackFrameSpansTest {
    @Test
    fun forwardsOtherDapRequestsWithoutChangingTheirArgumentsOrFutures() {
        val threads = CompletableFuture.completedFuture(ThreadsResponse())
        val stepped = CompletableFuture<Void>()
        val stepArguments = StepInArguments().apply { threadId = 1 }
        val server = HaskellStackFrameSpans().decorate(object : IDebugProtocolServer {
            override fun threads() = threads

            override fun stepIn(args: StepInArguments): CompletableFuture<Void> {
                assertSame(stepArguments, args)
                return stepped
            }
        })

        assertSame(threads, server.threads())
        assertSame(stepped, server.stepIn(stepArguments))
    }

    @Test
    fun preservesTheOriginalResponseAndIgnoresLateResponsesFromAnEarlierStop() {
        val spans = HaskellStackFrameSpans()
        val pending = ArrayDeque<CompletableFuture<StackTraceResponse>>()
        val server = spans.decorate(object : IDebugProtocolServer {
            override fun stackTrace(args: StackTraceArguments) =
                CompletableFuture<StackTraceResponse>().also(pending::addLast)
        })
        val args = StackTraceArguments().apply { threadId = 1 }
        spans.beginSuspension()
        val earlierStop = server.stackTrace(args)
        val earlierResponse = pending.removeFirst()

        spans.endSuspension()
        spans.beginSuspension()
        val currentStop = server.stackTrace(args)
        val currentResponse = response(28, 46)
        pending.removeFirst().complete(currentResponse)
        assertSame(currentResponse, currentStop.join())
        assertEquals(HaskellSourceSpan(11, 28, 11, 46), spans[1])

        earlierResponse.complete(response(3, 47))
        earlierStop.join()
        assertEquals(HaskellSourceSpan(11, 28, 11, 46), spans[1])
        assertNull(spans[2])

        spans.endSuspension()
        assertNull(spans[1])
    }

    private fun response(start: Int, end: Int) = StackTraceResponse().apply {
        stackFrames = arrayOf(
            StackFrame().apply {
                id = 1
                line = 11
                column = start
                endLine = 11
                endColumn = end
            },
            StackFrame().apply {
                id = 2
                line = 7
                column = 2
            }
        )
    }
}
