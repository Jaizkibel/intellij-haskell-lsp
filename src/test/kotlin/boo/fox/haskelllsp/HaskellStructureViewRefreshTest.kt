package boo.fox.haskelllsp

import com.intellij.ide.impl.StructureViewWrapperImpl
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.redhat.devtools.lsp4ij.ServerStatus
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Regression test: a Haskell editor restored on project open left the
 * already-open Structure tool window empty until an editor tab switch.
 * Starting HLS must now publish `STRUCTURE_CHANGED` so the platform rebuilds
 * the structure view (which re-queries the LSP document-symbol factory).
 */
@TestApplication
class HaskellStructureViewRefreshTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)
    private val project by projectFixture

    private fun trackStructureChangedPublishes(): AtomicInteger {
        val count = AtomicInteger(0)
        val connection = ApplicationManager.getApplication().messageBus.connect(project)
        connection.subscribe(
            StructureViewWrapperImpl.STRUCTURE_CHANGED,
            Runnable { count.incrementAndGet() }
        )
        return count
    }

    private fun flushEdt() {
        // Let queued invokeLater / runWhenSmart callbacks run on the EDT.
        repeat(10) {
            ApplicationManager.getApplication().invokeAndWait {}
        }
    }

    @Test
    fun testRefreshPublishesStructureChangedForSelectedHaskellFile() {
        myFixture.configureByText("Main.hs", "main = pure ()\n")
        val publishes = trackStructureChangedPublishes()

        refreshHaskellStructureView(project)
        flushEdt()

        assertTrue(publishes.get() >= 1, "Expected a STRUCTURE_CHANGED publish, got ${publishes.get()}")
    }

    @Test
    fun testRefreshDoesNotPublishForNonHaskellFile() {
        myFixture.configureByText("notes.txt", "hello\n")
        val publishes = trackStructureChangedPublishes()

        refreshHaskellStructureView(project)
        flushEdt()

        assertEquals(0, publishes.get(), "No STRUCTURE_CHANGED publish expected for a non-Haskell file")
    }

    @Test
    fun testServerStartedPublishesStructureChangedButOtherStatusesDoNot() {
        myFixture.configureByText("Main.hs", "main = pure ()\n")
        val publishes = trackStructureChangedPublishes()

        val client = HaskellLanguageClient(project)
        try {
            client.handleServerStatusChanged(ServerStatus.stopped)
            flushEdt()
            assertEquals(0, publishes.get(), "No STRUCTURE_CHANGED publish expected before the server started")

            client.handleServerStatusChanged(ServerStatus.started)
            flushEdt()
            assertTrue(
                publishes.get() >= 1,
                "Expected a STRUCTURE_CHANGED publish on server start, got ${publishes.get()}"
            )
        } finally {
            // See HaskellLanguageServerFactoryTest: dispose manually to avoid leaks.
            client.dispose()
        }
    }
}
