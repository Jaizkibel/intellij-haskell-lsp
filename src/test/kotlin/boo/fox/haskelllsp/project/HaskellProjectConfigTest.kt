package boo.fox.haskelllsp.project

import kotlin.test.Test
import kotlin.test.assertEquals

class HaskellProjectConfigTest {

    @Test
    fun `test packageName sanitization`() {
        assertEquals("my-haskell-project", HaskellProjectConfig.sanitizePackageName("my-haskell-project"))
        assertEquals("my-haskell-project", HaskellProjectConfig.sanitizePackageName("My Haskell Project"))
        assertEquals("my-haskell-project", HaskellProjectConfig.sanitizePackageName("my_haskell_project"))
        assertEquals("p-123-proj", HaskellProjectConfig.sanitizePackageName("123-proj"))
        assertEquals("my-app", HaskellProjectConfig.sanitizePackageName("  My---App!  "))
        assertEquals("haskell-project", HaskellProjectConfig.sanitizePackageName(""))
    }

    @Test
    fun `test moduleName sanitization`() {
        assertEquals("MyHaskellProject", HaskellProjectConfig.sanitizeModuleName("my-haskell-project"))
        assertEquals("MyHaskellProject", HaskellProjectConfig.sanitizeModuleName("My Haskell Project"))
        assertEquals("MyHaskellProject", HaskellProjectConfig.sanitizeModuleName("my_haskell_project"))
        assertEquals("Lib123Proj", HaskellProjectConfig.sanitizeModuleName("123-proj"))
        assertEquals("MyApp", HaskellProjectConfig.sanitizeModuleName("  My---App!  "))
        assertEquals("MyLib", HaskellProjectConfig.sanitizeModuleName(""))
    }

    @Test
    fun `test default config properties`() {
        val config = HaskellProjectConfig(name = "hello-world")
        assertEquals("hello-world", config.cabalPackageName)
        assertEquals("HelloWorld", config.moduleName)
        assertEquals("hello-world.cabal", config.cabalFileName)
        assertEquals(HaskellProjectType.EXECUTABLE, config.projectType)
        assertEquals(HaskellLanguageEdition.GHC2021, config.languageEdition)
        assertEquals(true, config.includeTests)
        assertEquals(false, config.useHpack)
        assertEquals(false, config.addNixFlake)
        assertEquals(true, config.addDirenv)
    }
}
