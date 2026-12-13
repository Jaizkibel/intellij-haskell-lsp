package boo.fox.haskelllsp.runconfiguration

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@TestApplication
class CabalRunConfigurationProducerTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testIsTestFileDetection() {
        val producer = CabalRunConfigurationProducer()

        val specFile = myFixture.addFileToProject("test/MyModuleSpec.hs", "module MyModuleSpec where\nimport Test.Hspec\nspec = undefined")
        assertTrue(ReadAction.compute<Boolean, RuntimeException> { producer.isTestFile(specFile) })

        val tastyFile = myFixture.addFileToProject("tests/TastyTest.hs", "module Main where\nimport Test.Tasty\nmain = defaultMain undefined")
        assertTrue(ReadAction.compute<Boolean, RuntimeException> { producer.isTestFile(tastyFile) })

        val regularFile = myFixture.addFileToProject("src/Lib.hs", "module Lib where\nfoo = 42")
        assertFalse(ReadAction.compute<Boolean, RuntimeException> { producer.isTestFile(regularFile) })
    }

    @Test
    fun testIsMainFileDetection() {
        val producer = CabalRunConfigurationProducer()

        val mainFile = myFixture.addFileToProject("app/Main.hs", "module Main where\nmain = putStrLn \"hello\"")
        assertTrue(ReadAction.compute<Boolean, RuntimeException> { producer.isMainFile(mainFile) })

        val regularFile = myFixture.addFileToProject("src/Util.hs", "module Util where\nhelper x = x + 1")
        assertFalse(ReadAction.compute<Boolean, RuntimeException> { producer.isMainFile(regularFile) })
    }
}
