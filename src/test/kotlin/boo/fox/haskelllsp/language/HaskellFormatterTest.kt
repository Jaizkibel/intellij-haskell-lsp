package boo.fox.haskelllsp.language

import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test

@TestApplication
class HaskellFormatterTest {
    // Instance (per-test) fixtures: the project is closed after each test, which
    // also stops the LSP server that LSP4IJ starts for opened Haskell files.
    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()

    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testFormatting() {
        myFixture.configureByText("test.hs", "main=do\nputStrLn\"Hello\"")
        CodeStyleManager.getInstance(myFixture.project).reformat(myFixture.file)
        myFixture.checkResult("main=do\nputStrLn\"Hello\"")
    }
}
