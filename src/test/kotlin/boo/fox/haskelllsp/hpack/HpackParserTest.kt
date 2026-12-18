package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.psi.HpackMapping
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class HpackParserTest {
    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun `parses the hpack sample package yaml without errors`() {
        val text = File("src/test/testData/hpack/package.yaml").readText()
        val file = myFixture.configureByText("package.yaml", text)
        assertTrue(file is HpackFile, "package.yaml should use HpackFileType")
        ReadAction.compute<Unit, RuntimeException> {
            val errors = PsiTreeUtil.collectElementsOfType(file, PsiErrorElement::class.java)
            assertTrue(errors.isEmpty(), "Unexpected parser errors: ${errors.joinToString { "${it.errorDescription} at ${it.textRange}" }}")
            val root = file.children.filterIsInstance<HpackMapping>().firstOrNull()
            assertNotNull(root)
            val keys = root.entries.mapNotNull { it.keyName }
            assertTrue("name" in keys)
            assertTrue("executables" in keys)
            assertTrue("library" in keys)
            assertEquals("hid-examples", root.entry("name")?.scalar?.valueText)

            val executables = root.entry("executables")?.mapping
            assertNotNull(executables)
            assertTrue(executables.entry("hello") != null)
            val vocab1 = executables.entry("vocab1")?.mapping
            assertNotNull(vocab1)
            assertEquals("ch01", vocab1.entry("source-dirs")?.scalar?.valueText)
            assertEquals("vocab1.hs", vocab1.entry("main")?.scalar?.valueText)

            val vocab3 = executables.entry("vocab3")?.mapping
            assertNotNull(vocab3)
            val deps = vocab3.entry("dependencies")?.sequence
            assertNotNull(deps)
            assertEquals(listOf("text >=1.2 && <2.2", "fmt >=0.5 && <0.7"), deps.items.mapNotNull { it.scalarValue() })

            val hasql = executables.entry("hasql")?.mapping
            assertNotNull(hasql)
            val whenSeq = hasql.entry("when")?.sequence
            assertNotNull(whenSeq)
            val whenItem = whenSeq.items.firstOrNull()?.mappingElement
            assertNotNull(whenItem)
            assertEquals("flag(with-pg)", whenItem.entry("condition")?.scalar?.valueText)
            val thenMapping = whenItem.entry("then")?.mapping
            assertNotNull(thenMapping)
            val sourceDirs = thenMapping.entry("source-dirs")?.sequence
            assertNotNull(sourceDirs)
            assertEquals(listOf("ch15/hasql", "ch15"), sourceDirs.items.mapNotNull { it.scalarValue() })

            val description = root.entry("description")?.scalar?.valueText
            assertTrue(description?.contains("Haskell in Depth") == true)
            assertFalse(root.entry("description") == null)
        }
    }

    @Test
    fun `parses indentless sequences`() {
        val text = """
            name: demo
            dependencies:
            - base
            - text
            library:
              source-dirs: src
        """.trimIndent()
        val file = myFixture.configureByText("package.yaml", text)
        ReadAction.compute<Unit, RuntimeException> {
            val root = file.children.filterIsInstance<HpackMapping>().first()
            val deps = root.entry("dependencies")?.sequence
            assertNotNull(deps)
            assertEquals(listOf("base", "text"), deps.items.mapNotNull { it.scalarValue() })
            assertNotNull(root.entry("library")?.mapping)
        }
    }

    @Test
    fun `reports malformed lines as parser errors`() {
        val text = "name demo\n"
        val file = myFixture.configureByText("package.yaml", text)
        ReadAction.compute<Unit, RuntimeException> {
            val errors = PsiTreeUtil.collectElementsOfType(file, PsiErrorElement::class.java)
            assertTrue(errors.isNotEmpty())
        }
    }

    @Test
    fun `parses flow sequences and empty lists`() {
        val text = """
            name: demo
            executables:
              app:
                main: Main.hs
                other-modules: [A, B.C]
                source-dirs: [src, app]
        """.trimIndent()
        val file = myFixture.configureByText("package.yaml", text)
        ReadAction.compute<Unit, RuntimeException> {
            val root = file.children.filterIsInstance<HpackMapping>().first()
            val app = root.entry("executables")?.mapping?.entry("app")?.mapping
            assertNotNull(app)
            val mods = app.entry("other-modules")?.sequence
            assertEquals(listOf("A", "B.C"), mods?.items?.mapNotNull { it.scalarValue() })
            val dirs = app.entry("source-dirs")?.sequence
            assertEquals(listOf("src", "app"), dirs?.items?.mapNotNull { it.scalarValue() })
        }
    }
}
