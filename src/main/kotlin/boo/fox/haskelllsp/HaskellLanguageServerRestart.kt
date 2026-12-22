package boo.fox.haskelllsp

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.LanguageServerWrapper
import com.redhat.devtools.lsp4ij.ServerStatus
import com.redhat.devtools.lsp4ij.lifecycle.LanguageServerLifecycleListener
import com.redhat.devtools.lsp4ij.lifecycle.LanguageServerLifecycleManager
import org.eclipse.lsp4j.jsonrpc.MessageConsumer
import org.eclipse.lsp4j.jsonrpc.messages.Message
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal const val HASKELL_LANGUAGE_SERVER_ID = "haskellLanguageServer"

internal const val HASKELL_LANGUAGE_SERVER_RESTART_TITLE =
    "Haskell Language Server: Restarting..."

private val LOG = Logger.getInstance("boo.fox.haskelllsp.HaskellLanguageServerRestart")

/**
 * Restarts the Haskell Language Server for [project], starting it if it is
 * not currently running. Uses LSP4IJ's force-restart path so open documents
 * are cleanly re-initialized, and shows a status bar progress task while the
 * restart is in progress.
 */
internal fun restartHaskellLanguageServer(project: Project) {
    if (project.isDisposed || project.isDefault) {
        return
    }
    val manager = LanguageServerManager.getInstance(project)
    val lifecycleManager = LanguageServerLifecycleManager.getInstance(project)
    ProgressManager.getInstance().run(object : Task.Backgroundable(
        project,
        HASKELL_LANGUAGE_SERVER_RESTART_TITLE,
        false
    ) {
        override fun run(indicator: ProgressIndicator) {
            indicator.isIndeterminate = true
            val waiter = HaskellLanguageServerRestartWaiter()
            lifecycleManager.addLanguageServerLifecycleListener(waiter)
            try {
                try {
                    manager.start(
                        HASKELL_LANGUAGE_SERVER_ID,
                        LanguageServerManager.StartOptions()
                            .setForceRestart(true)
                            .setForceStart(true)
                    )
                } catch (e: Exception) {
                    LOG.warn("Failed to restart $HASKELL_LANGUAGE_SERVER_ID", e)
                    return
                }
                waiter.await(project)
            } finally {
                lifecycleManager.removeLanguageServerLifecycleListener(waiter)
                waiter.dispose()
            }
        }
    })
}

private class HaskellLanguageServerRestartWaiter : LanguageServerLifecycleListener {
    private val finished = CompletableFuture<Unit>()

    @Volatile
    private var restartObserved = false

    override fun handleStatusChanged(server: LanguageServerWrapper) {
        if (server.serverDefinition.id != HASKELL_LANGUAGE_SERVER_ID) {
            return
        }
        when (server.serverStatus) {
            ServerStatus.stopping,
            ServerStatus.stopped,
            ServerStatus.starting -> restartObserved = true
            ServerStatus.started -> if (restartObserved) {
                finished.complete(Unit)
            }
            else -> Unit
        }
        if (server.serverStatus == ServerStatus.stopped &&
            restartObserved &&
            server.serverError != null
        ) {
            finished.complete(Unit)
        }
    }

    override fun handleLSPMessage(
        message: Message,
        consumer: MessageConsumer,
        server: LanguageServerWrapper
    ) = Unit

    override fun handleError(server: LanguageServerWrapper, throwable: Throwable) {
        if (server.serverDefinition.id == HASKELL_LANGUAGE_SERVER_ID) {
            finished.complete(Unit)
        }
    }

    fun await(project: Project) {
        while (!finished.isDone) {
            if (project.isDisposed || project.isDefault) {
                return
            }
            try {
                finished.get(100, TimeUnit.MILLISECONDS)
            } catch (_: TimeoutException) {
                // Keep waiting until the server reaches a terminal status.
            }
        }
    }

    override fun dispose() = Unit
}
