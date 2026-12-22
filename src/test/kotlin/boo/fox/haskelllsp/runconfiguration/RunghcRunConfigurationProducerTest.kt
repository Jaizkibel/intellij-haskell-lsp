package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.RunnerAndConfigurationSettings
import com.intellij.execution.actions.ConfigurationFromContext
import com.intellij.execution.actions.RunConfigurationProducer
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiElement
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@TestApplication
class RunghcRunConfigurationProducerTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testIsMainFileDetection() {
        val mainByName = myFixture.addFileToProject("app/Main.hs", "module Main where\nmain = putStrLn \"hello\"")
        assertTrue(ReadAction.compute<Boolean, RuntimeException> { HaskellMainFileDetector.isMainFile(mainByName) })

        val mainBySignature = myFixture.addFileToProject(
            "src/Script.hs",
            "module Script where\nmain :: IO ()\nmain = putStrLn \"hello\""
        )
        assertTrue(ReadAction.compute<Boolean, RuntimeException> { HaskellMainFileDetector.isMainFile(mainBySignature) })

        val regularFile = myFixture.addFileToProject("src/Util.hs", "module Util where\nhelper x = x + 1")
        assertFalse(ReadAction.compute<Boolean, RuntimeException> { HaskellMainFileDetector.isMainFile(regularFile) })
    }

    @Test
    fun testCabalYieldsPreferenceToRunghc() {
        val cabalProducer = CabalRunConfigurationProducer()
        val ownContext = FakeContext(producedByRunghc = false)
        val runghcContext = FakeContext(producedByRunghc = true)

        // Cabal must not claim preference over a runghc-produced context,
        // so runghc sorts first / is the default in the gutter popup.
        assertFalse(cabalProducer.isPreferredConfiguration(ownContext, runghcContext))
        assertTrue(cabalProducer.isPreferredConfiguration(ownContext, FakeContext(producedByRunghc = false)))
    }

    private class FakeContext(private val producedByRunghc: Boolean) : ConfigurationFromContext() {
        override fun getConfigurationSettings(): RunnerAndConfigurationSettings =
            throw UnsupportedOperationException()

        override fun setConfigurationSettings(settings: RunnerAndConfigurationSettings) = Unit

        override fun getSourceElement(): PsiElement = throw UnsupportedOperationException()

        override fun isProducedBy(clazz: Class<out RunConfigurationProducer<*>>): Boolean =
            producedByRunghc && clazz == RunghcRunConfigurationProducer::class.java
    }
}
