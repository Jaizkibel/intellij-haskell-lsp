package boo.fox.haskelllsp.settings

import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@TestApplication
class HaskellLspSettingsComponentTest {
    
    @Test
    fun testComponentCreation() {
        val component = HaskellLspSettingsComponent()
        assertNotNull(component.panel)
        assertEquals("", component.getHlsPath()) // Should return empty string for actual value
        assertEquals("", component.getCabalPath())
        assertEquals("", component.getHdbPath())
        assertEquals("", component.getRunghcPath())
    }
    
    @Test
    fun testHlsPathSetting() {
        val component = HaskellLspSettingsComponent()
        
        // Initially should be empty (default shown in UI but empty value)
        assertEquals("", component.getHlsPath())
        
        // Test setting path
        component.setHlsPath("/usr/bin/haskell-language-server")
        assertEquals("/usr/bin/haskell-language-server", component.getHlsPath())
        
        // Test setting empty path should return to default
        component.setHlsPath("")
        assertEquals("", component.getHlsPath())
        
        // Test setting complex path
        val complexPath = "/opt/custom/bin/haskell-language-server-wrapper"
        component.setHlsPath(complexPath)
        assertEquals(complexPath, component.getHlsPath())
    }

    @Test
    fun testCabalPathSetting() {
        val component = HaskellLspSettingsComponent()
        
        assertEquals("", component.getCabalPath())
        
        component.setCabalPath("/usr/bin/cabal")
        assertEquals("/usr/bin/cabal", component.getCabalPath())
        
        component.setCabalPath("")
        assertEquals("", component.getCabalPath())
        
        val complexPath = "/home/user/.ghcup/bin/cabal"
        component.setCabalPath(complexPath)
        assertEquals(complexPath, component.getCabalPath())
    }

    @Test
    fun testHdbPathSetting() {
        val component = HaskellLspSettingsComponent()

        assertEquals("", component.getHdbPath())

        component.setHdbPath("/home/user/.cabal/bin/hdb")
        assertEquals("/home/user/.cabal/bin/hdb", component.getHdbPath())

        component.setHdbPath("")
        assertEquals("", component.getHdbPath())
    }

    @Test
    fun testRunghcPathSetting() {
        val component = HaskellLspSettingsComponent()

        assertEquals("", component.getRunghcPath())

        component.setRunghcPath("/home/user/.ghcup/bin/runghc")
        assertEquals("/home/user/.ghcup/bin/runghc", component.getRunghcPath())

        component.setRunghcPath("")
        assertEquals("", component.getRunghcPath())
    }
}