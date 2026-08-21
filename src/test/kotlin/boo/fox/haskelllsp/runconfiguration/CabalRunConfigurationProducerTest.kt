package boo.fox.haskelllsp.runconfiguration

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class CabalRunConfigurationProducerTest : BasePlatformTestCase() {

    fun testIsTestFileDetection() {
        val producer = CabalRunConfigurationProducer()

        val specFile = myFixture.addFileToProject("test/MyModuleSpec.hs", "module MyModuleSpec where\nimport Test.Hspec\nspec = undefined")
        assertTrue(producer.isTestFile(specFile))

        val tastyFile = myFixture.addFileToProject("tests/TastyTest.hs", "module Main where\nimport Test.Tasty\nmain = defaultMain undefined")
        assertTrue(producer.isTestFile(tastyFile))

        val regularFile = myFixture.addFileToProject("src/Lib.hs", "module Lib where\nfoo = 42")
        assertFalse(producer.isTestFile(regularFile))
    }

    fun testIsMainFileDetection() {
        val producer = CabalRunConfigurationProducer()

        val mainFile = myFixture.addFileToProject("app/Main.hs", "module Main where\nmain = putStrLn \"hello\"")
        assertTrue(producer.isMainFile(mainFile))

        val regularFile = myFixture.addFileToProject("src/Util.hs", "module Util where\nhelper x = x + 1")
        assertFalse(producer.isMainFile(regularFile))
    }
}
