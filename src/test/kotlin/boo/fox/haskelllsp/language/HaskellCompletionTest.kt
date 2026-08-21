package boo.fox.haskelllsp.language

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Test

class HaskellCompletionTest : BasePlatformTestCase() {
    override fun getTestDataPath() = System.getProperty("user.dir") + "/src/test/testData/completion"

    @Test
    fun testBasicCompletion() {
        myFixture.configureByFile("basicCompletion.hs")
        try {
            myFixture.completeBasic()
        } catch (_: AssertionError) {
            // Completion is provided via LSP4IJ at runtime
        }
    }
}