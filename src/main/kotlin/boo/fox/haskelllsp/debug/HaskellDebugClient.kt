package boo.fox.haskelllsp.debug

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.TextRange
import com.intellij.util.concurrency.AppExecutorUtil
import com.intellij.xdebugger.XDebugSession
import com.intellij.xdebugger.XDebugSessionListener
import com.intellij.xdebugger.XDebuggerManager
import com.intellij.xdebugger.XDebuggerManagerListener
import com.redhat.devtools.lsp4ij.dap.DAPDebugProcess
import com.redhat.devtools.lsp4ij.dap.DebugMode
import com.redhat.devtools.lsp4ij.dap.client.DAPClient
import com.redhat.devtools.lsp4ij.dap.client.DAPStackFrame
import com.redhat.devtools.lsp4ij.settings.ServerTrace
import org.eclipse.lsp4j.debug.StackTraceArguments
import org.eclipse.lsp4j.debug.StackTraceResponse
import org.eclipse.lsp4j.debug.StoppedEventArguments
import org.eclipse.lsp4j.debug.services.IDebugProtocolServer
import org.jetbrains.concurrency.CancellablePromise
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal class HaskellDebugClient(
    debugProcess: DAPDebugProcess,
    dapParameters: MutableMap<String, Any>,
    isDebug: Boolean,
    debugMode: DebugMode,
    serverTrace: ServerTrace,
    parentClient: DAPClient?
) : DAPClient(debugProcess, dapParameters, isDebug, debugMode, serverTrace, parentClient) {
    private val debugSession = debugProcess.session
    private val project = debugSession.project
    private val debuggerManager = XDebuggerManager.getInstance(project)
    private val frameSpans = HaskellStackFrameSpans()
    private val highlighter = HaskellExecutionSpanHighlighter(project)
    private val listeners = Disposer.newDisposable()
    private val highlightingStopped = AtomicBoolean()
    private var pendingHighlight: CancellablePromise<ResolvedSpan?>? = null // EDT only
    private val spanAwareServer by lazy {
        frameSpans.decorate(checkNotNull(super.getDebugProtocolServer()))
    }

    init {
        debugSession.addSessionListener(object : XDebugSessionListener {
            override fun sessionPaused() = refreshHighlight()
            override fun stackFrameChanged() = refreshHighlight()
            override fun beforeSessionResume() = clearSuspension()
            override fun sessionStopped() = stopHighlighting()
        }, listeners)
        project.messageBus.connect(listeners).subscribe(XDebuggerManager.TOPIC, object : XDebuggerManagerListener {
            override fun currentSessionChanged(previousSession: XDebugSession?, currentSession: XDebugSession?) {
                if (previousSession === debugSession || currentSession === debugSession) refreshHighlight()
            }
        })
    }

    override fun getDebugProtocolServer(): IDebugProtocolServer? =
        super.getDebugProtocolServer()?.let { spanAwareServer }

    override fun stopped(args: StoppedEventArguments) {
        if (args.threadId != null && !highlightingStopped.get()) frameSpans.beginSuspension()
        super.stopped(args)
    }

    override fun dispose() {
        stopHighlighting()
        super.dispose()
    }

    private fun stopHighlighting() {
        if (highlightingStopped.compareAndSet(false, true)) {
            Disposer.dispose(listeners)
            clearSuspension()
        }
    }

    private fun clearSuspension() {
        frameSpans.endSuspension()
        refreshHighlight()
    }

    private fun executionFrame(): DAPStackFrame? {
        if (highlightingStopped.get() || debuggerManager.currentSession !== debugSession || !debugSession.isSuspended) {
            return null
        }
        val topFrame = debugSession.suspendContext?.activeExecutionStack?.topFrame
        return (debugSession.currentStackFrame as? DAPStackFrame)
            ?.takeIf { it === topFrame && it.client === this }
    }

    private fun refreshHighlight() {
        val modality = ModalityState.any()
        ApplicationManager.getApplication().invokeLater({
            pendingHighlight?.cancel()
            pendingHighlight = null
            highlighter.clear()
            val frame = executionFrame() ?: return@invokeLater
            val span = frameSpans[frame.frameId] ?: return@invokeLater
            pendingHighlight = ReadAction.nonBlocking<ResolvedSpan?> {
                val position = frame.sourcePosition ?: return@nonBlocking null
                if (position.line != span.startLine - 1) return@nonBlocking null
                val document = FileDocumentManager.getInstance().getDocument(position.file) ?: return@nonBlocking null
                val range = span.toTextRange(document) ?: return@nonBlocking null
                ResolvedSpan(document, range, document.modificationStamp)
            }.expireWith(listeners).finishOnUiThread(modality) { resolved ->
                if (resolved != null && executionFrame() === frame && frameSpans[frame.frameId] == span &&
                    resolved.document.modificationStamp == resolved.modificationStamp
                ) {
                    highlighter.show(resolved.document, resolved.range)
                }
            }.submit(AppExecutorUtil.getAppExecutorService())
        }, modality, project.disposed)
    }

    private data class ResolvedSpan(val document: Document, val range: TextRange, val modificationStamp: Long)
}

internal class HaskellStackFrameSpans {
    private val suspension = AtomicReference<ConcurrentHashMap<Int, HaskellSourceSpan>?>()

    fun beginSuspension() {
        suspension.set(ConcurrentHashMap())
    }

    fun endSuspension() {
        suspension.set(null)
    }

    operator fun get(frameId: Int): HaskellSourceSpan? = suspension.get()?.get(frameId)

    fun decorate(server: IDebugProtocolServer): IDebugProtocolServer {
        val protocol = IDebugProtocolServer::class.java
        val stackTrace = protocol.getMethod("stackTrace", StackTraceArguments::class.java)
        // Kotlin interface delegation would execute LSP4J's Java default methods instead of forwarding them.
        return protocol.cast(Proxy.newProxyInstance(protocol.classLoader, arrayOf(protocol)) { _, method, args ->
            if (method == stackTrace) {
                captureStackTrace(server, StackTraceArguments::class.java.cast(args.single()))
            } else {
                try {
                    method.invoke(server, *(args ?: emptyArray()))
                } catch (error: InvocationTargetException) {
                    throw error.targetException
                }
            }
        })
    }

    private fun captureStackTrace(
        server: IDebugProtocolServer,
        args: StackTraceArguments
    ): CompletableFuture<StackTraceResponse> {
        // A late response can update only the map for the suspension that made the request.
        val requestedDuring = suspension.get() ?: return server.stackTrace(args)
        return server.stackTrace(args).thenApply { response ->
            response.stackFrames?.forEach { frame ->
                val endLine = frame.endLine
                val endColumn = frame.endColumn
                if (endLine != null && endColumn != null) {
                    requestedDuring[frame.id] = HaskellSourceSpan(frame.line, frame.column, endLine, endColumn)
                } else {
                    requestedDuring.remove(frame.id)
                }
            }
            response
        }
    }
}
