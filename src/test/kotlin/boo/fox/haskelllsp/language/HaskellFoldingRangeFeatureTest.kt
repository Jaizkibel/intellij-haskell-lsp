package boo.fox.haskelllsp.language

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse

@TestApplication
class HaskellFoldingRangeFeatureTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testLspFoldingRangeIsDisabled() {
        val file = myFixture.configureByText("Test.hs", "main = (\n")
        val feature = HaskellFoldingRangeFeature()
        ReadAction.run<RuntimeException> {
            assertFalse(feature.isEnabled(file))
            assertFalse(feature.isSupported(file))
            assertFalse(feature.isFoldingRangeSupported(file))
        }
    }
}
