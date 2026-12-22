package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.lineMarker.ExecutorAction
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiRecursiveElementWalkingVisitor
import com.intellij.psi.impl.source.tree.LeafPsiElement
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@TestApplication
class HaskellRunLineMarkerContributorTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    private val contributor = HaskellRunLineMarkerContributor()

    @Test
    fun testInfoForMainTypeSignatureAndDefinition() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nmain :: IO ()\nmain = do\n  putStrLn \"hi\"\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        // Both the type signature and the definition of `main` get a gutter icon.
        assertEquals(listOf(true, true), infos)
    }

    @Test
    fun testNoInfoForMainUsage() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nother :: IO ()\nother = main\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        assertEquals(listOf(false), infos)
    }

    @Test
    fun testNoInfoForSimilarlyNamedIdentifier() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nmainly :: Int\nmainly = 42\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        assertTrue(infos.isEmpty())
        assertNull(infos.firstOrNull())
    }

    @Test
    fun testInfoWithoutModuleHeader() {
        val file = myFixture.configureByText(
            "Main.hs",
            "main :: IO ()\nmain = pure ()\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        assertEquals(listOf(true, true), infos)
        assertNotNull(infos)
    }

    @Test
    fun testRunExecutorActionUsesFilteringAction() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nmain :: IO ()\nmain = pure ()\n"
        )
        val contributorWithHdb = HaskellRunLineMarkerContributor { true }

        val info = ReadAction.compute<com.intellij.execution.lineMarker.RunLineMarkerContributor.Info, RuntimeException> {
            findMainLeaves(file).mapNotNull { contributorWithHdb.getInfo(it) }.first()
        }

        val executorActions = info.actions.filterIsInstance<ExecutorAction>()

        val runAction = executorActions.firstOrNull { it.executor.id == DefaultRunExecutor.EXECUTOR_ID }
        assertNotNull(runAction, "Expected a Run executor action in $executorActions")
        assertTrue(
            runAction.delegate is HaskellRunContextAction,
            "Run action should filter out Debug Adapter Protocol entries, delegate was ${runAction.delegate}"
        )

        // The Debug executor keeps the platform action when hdb is available.
        val debugAction = executorActions.firstOrNull { it.executor.id == DefaultDebugExecutor.EXECUTOR_ID }
        assertNotNull(debugAction, "Expected a Debug executor action in $executorActions")
        assertTrue(debugAction.delegate !is HaskellRunContextAction)
        assertEquals("Run/Debug", info.tooltipProvider?.apply(file))
    }

    @Test
    fun testDebugExecutorActionHiddenWhenHdbUnavailable() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nmain :: IO ()\nmain = pure ()\n"
        )
        val contributorWithoutHdb = HaskellRunLineMarkerContributor { false }

        val info = ReadAction.compute<com.intellij.execution.lineMarker.RunLineMarkerContributor.Info, RuntimeException> {
            findMainLeaves(file).mapNotNull { contributorWithoutHdb.getInfo(it) }.first()
        }

        val executorActions = info.actions.filterIsInstance<ExecutorAction>()

        assertNotNull(executorActions.firstOrNull { it.executor.id == DefaultRunExecutor.EXECUTOR_ID })
        assertNull(
            executorActions.firstOrNull { it.executor.id == DefaultDebugExecutor.EXECUTOR_ID },
            "Debug executor action should be hidden when hdb is unavailable"
        )
        assertEquals("Run", info.tooltipProvider?.apply(file))
    }

    private fun findMainLeaves(file: PsiFile): List<PsiElement> {
        val leaves = mutableListOf<PsiElement>()
        file.accept(object : PsiRecursiveElementWalkingVisitor() {
            override fun visitElement(element: PsiElement) {
                if (element is LeafPsiElement && element.text == "main") {
                    leaves.add(element)
                }
                super.visitElement(element)
            }
        })
        return leaves
    }
}
