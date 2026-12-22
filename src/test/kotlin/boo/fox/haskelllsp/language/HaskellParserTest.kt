package boo.fox.haskelllsp.language

import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.impl.DebugUtil
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertEquals

@TestApplication
class HaskellParserTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testFunctionDefinition() {
        val testDataDir = System.getProperty("user.dir") + "/src/test/testData/parser"
        val text = File(testDataDir, "FunctionDefinition.hs").readText()
        val file = myFixture.configureByText("FunctionDefinition.hs", text)
        // Equivalent of ParsingTestCase.doTest(true) with its defaults
        // (skipSpaces=false, includeRanges=false): DebugUtil.psiToString(file, true, false)
        val expected = File(testDataDir, "FunctionDefinition.txt").readText().trim()
        val actual = DebugUtil.psiToString(file, true, false).trim()
        assertEquals(expected, actual)
    }
}
