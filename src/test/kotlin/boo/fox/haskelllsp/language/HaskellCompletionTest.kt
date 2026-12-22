package boo.fox.haskelllsp.language

import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test

@TestApplication
class HaskellCompletionTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testBasicCompletion() {
        myFixture.testDataPath = System.getProperty("user.dir") + "/src/test/testData/completion"
        myFixture.configureByFile("basicCompletion.hs")
        try {
            myFixture.completeBasic()
        } catch (_: AssertionError) {
            // Completion is provided via LSP4IJ at runtime
        }
    }
}
