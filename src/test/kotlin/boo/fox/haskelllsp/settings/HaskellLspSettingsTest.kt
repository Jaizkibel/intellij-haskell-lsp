package boo.fox.haskelllsp.settings

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotNull

class HaskellLspSettingsTest : BasePlatformTestCase() {
    
    fun testSettingsDefaults() {
        val settings = HaskellLspSettings()
        assertEquals("", settings.hlsPath)
        assertEquals("", settings.cabalPath)
    }
    
    fun testSettingsPersistence() {
        val originalSettings = HaskellLspSettings()
        originalSettings.hlsPath = "/usr/bin/haskell-language-server-wrapper"
        originalSettings.cabalPath = "/usr/bin/cabal"
        assertEquals("/usr/bin/haskell-language-server-wrapper", originalSettings.hlsPath)
        assertEquals("/usr/bin/cabal", originalSettings.cabalPath)
        
        // Test loading state (simulate what happens when settings are loaded)
        val newSettings = HaskellLspSettings()
        newSettings.loadState(originalSettings)
        assertEquals(originalSettings.hlsPath, newSettings.hlsPath)
        assertEquals(originalSettings.cabalPath, newSettings.cabalPath)
    }
    
    fun testSettingsStateCopy() {
        val originalSettings = HaskellLspSettings()
        originalSettings.hlsPath = "/custom/path/hls"
        originalSettings.cabalPath = "/custom/path/cabal"
        
        val copiedSettings = HaskellLspSettings()
        copiedSettings.loadState(originalSettings)
        
        assertEquals(originalSettings.hlsPath, copiedSettings.hlsPath)
        assertEquals(originalSettings.cabalPath, copiedSettings.cabalPath)
        assertTrue(originalSettings !== copiedSettings)
    }
    
    fun testGetInstance() {
        val instance = HaskellLspSettings.getInstance()
        assertNotNull(instance)
    }
}