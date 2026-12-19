package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.documentation.HpackDocumentationProvider
import boo.fox.haskelllsp.hpack.psi.HpackKey
import boo.fox.haskelllsp.hpack.psi.HpackScalar
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class HpackReferencesAndNavigationTest {
    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun `path references resolve to files and directories`() {
        myFixture.addFileToProject("src/Demo.hs", "module Demo where")
        myFixture.addFileToProject("app/Main.hs", "module Main where\nmain = pure ()")
        val file = myFixture.configureByText(
            "package.yaml",
            """
            name: demo
            library:
              source-dirs: src
              exposed-modules: Demo
            executables:
              app:
                source-dirs: app
                main: Main.hs
            """.trimIndent(),
        )
        ReadAction.compute<Unit, RuntimeException> {
            val scalars = PsiTreeUtil.findChildrenOfType(file, HpackScalar::class.java)
            val sourceDir = scalars.first { it.valueText == "src" }
            val directory = sourceDir.references.firstOrNull()?.resolve()
            assertTrue(directory is PsiDirectory, "source-dirs should resolve to PsiDirectory, got $directory")
            assertTrue(directory.name == "src")

            val main = scalars.first { it.valueText == "Main.hs" }
            val mainFile = main.references.firstOrNull()?.resolve()
            assertTrue(mainFile is PsiFile, "main should resolve to PsiFile, got $mainFile")
            assertTrue(mainFile.name == "Main.hs")

            val module = scalars.first { it.valueText == "Demo" }
            val moduleFile = module.references.firstOrNull()?.resolve()
            assertTrue(moduleFile is PsiFile, "module should resolve to PsiFile, got $moduleFile")
            assertTrue(moduleFile.name == "Demo.hs")
        }
    }

    @Test
    fun `documentation provider describes keys and resolved paths`() {
        myFixture.addFileToProject("src/Demo.hs", "module Demo where")
        val file = myFixture.configureByText(
            "package.yaml",
            "name: demo\nlibrary:\n  source-dirs: src\n  exposed-modules: Demo\n",
        )
        val provider = HpackDocumentationProvider()
        ReadAction.compute<Unit, RuntimeException> {
            val key = PsiTreeUtil.findChildrenOfType(file, HpackKey::class.java).first { it.valueText == "source-dirs" }
            val doc = provider.generateDoc(key, null)
            assertNotNull(doc)
            assertTrue(doc.contains("Directories containing Haskell source files"), doc)

            val scalar = PsiTreeUtil.findChildrenOfType(file, HpackScalar::class.java).first { it.valueText == "src" }
            val pathDoc = provider.generateDoc(scalar, null)
            assertNotNull(pathDoc)
            assertTrue(pathDoc.contains("Resolves to"), pathDoc)
        }
    }
}
