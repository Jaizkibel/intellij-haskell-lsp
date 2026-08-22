package boo.fox.haskelllsp.settings

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HaskellLspSettingsComponentTest : BasePlatformTestCase() {
    
    fun testComponentCreation() {
        val component = HaskellLspSettingsComponent()
        assertNotNull(component.panel)
        assertEquals("", component.getHlsPath()) // Should return empty string for actual value
        assertEquals("", component.getCabalPath())
    }
    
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
}