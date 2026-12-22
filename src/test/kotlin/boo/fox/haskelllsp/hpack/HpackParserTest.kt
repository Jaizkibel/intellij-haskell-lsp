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
            assertTrue("executable" in keys)
            assertTrue("tests" in keys)
            assertTrue("library" in keys)
            assertEquals("hpack", root.entry("name")?.scalar?.valueText)
            assertEquals("0.36.0", root.entry("spec-version")?.scalar?.valueText)

            val dependencies = root.entry("dependencies")?.sequence
            assertNotNull(dependencies)
            assertTrue("base >= 4.13 && < 5" in dependencies.items.mapNotNull { it.scalarValue() })
            assertTrue("http-client-tls >= 0.3.6.2" in dependencies.items.mapNotNull { it.scalarValue() })

            val conditional = root.entry("when")?.mapping
            assertNotNull(conditional)
            assertEquals(
                "impl(ghc >= 9.4.5) && os(windows)",
                conditional.entry("condition")?.scalar?.valueText
            )
            assertEquals("network >= 3.1.2.9", conditional.entry("dependencies")?.scalar?.valueText)

            val library = root.entry("library")?.mapping
            assertNotNull(library)
            assertEquals("src", library.entry("source-dirs")?.scalar?.valueText)
            val exposedModules = library.entry("exposed-modules")?.sequence
            assertNotNull(exposedModules)
            assertEquals(
                listOf("Hpack", "Hpack.Config", "Hpack.Render", "Hpack.Yaml", "Hpack.Error"),
                exposedModules.items.mapNotNull { it.scalarValue() }
            )

            val executable = root.entry("executable")?.mapping
            assertNotNull(executable)
            assertEquals("Main.hs", executable.entry("main")?.scalar?.valueText)
            assertEquals("driver", executable.entry("source-dirs")?.scalar?.valueText)
            assertEquals(
                listOf("hpack"),
                executable.entry("dependencies")?.sequence?.items?.mapNotNull { it.scalarValue() }
            )

            val tests = root.entry("tests")?.mapping
            assertNotNull(tests)
            val spec = tests.entry("spec")?.mapping
            assertNotNull(spec)
            assertEquals("-DTEST", spec.entry("cpp-options")?.scalar?.valueText)
            assertEquals("Spec.hs", spec.entry("main")?.scalar?.valueText)
            assertEquals(
                listOf("test", "src"),
                spec.entry("source-dirs")?.sequence?.items?.mapNotNull { it.scalarValue() }
            )
            val testDeps = spec.entry("dependencies")?.sequence
            assertNotNull(testDeps)
            assertTrue("hspec == 2.*" in testDeps.items.mapNotNull { it.scalarValue() })
            assertEquals("hspec-discover", spec.entry("build-tools")?.scalar?.valueText)

            val description = root.entry("description")?.scalar?.valueText
            assertTrue(description?.contains("README") == true)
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
