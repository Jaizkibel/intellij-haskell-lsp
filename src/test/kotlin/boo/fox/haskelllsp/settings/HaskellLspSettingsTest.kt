package boo.fox.haskelllsp.settings

import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotNull

@TestApplication
class HaskellLspSettingsTest {
    
    @Test
    fun testSettingsDefaults() {
        val settings = HaskellLspSettings()
        assertEquals("", settings.hlsPath)
        assertEquals("", settings.cabalPath)
        assertEquals("", settings.hdbPath)
        assertEquals("", settings.runghcPath)
    }
    
    @Test
    fun testSettingsPersistence() {
        val originalSettings = HaskellLspSettings()
        originalSettings.hlsPath = "/usr/bin/haskell-language-server-wrapper"
        originalSettings.cabalPath = "/usr/bin/cabal"
        originalSettings.hdbPath = "/usr/bin/hdb"
        originalSettings.runghcPath = "/usr/bin/runghc"
        assertEquals("/usr/bin/haskell-language-server-wrapper", originalSettings.hlsPath)
        assertEquals("/usr/bin/cabal", originalSettings.cabalPath)
        assertEquals("/usr/bin/hdb", originalSettings.hdbPath)
        assertEquals("/usr/bin/runghc", originalSettings.runghcPath)

        // Test loading state (simulate what happens when settings are loaded)
        val newSettings = HaskellLspSettings()
        newSettings.loadState(originalSettings)
        assertEquals(originalSettings.hlsPath, newSettings.hlsPath)
        assertEquals(originalSettings.cabalPath, newSettings.cabalPath)
        assertEquals(originalSettings.hdbPath, newSettings.hdbPath)
        assertEquals(originalSettings.runghcPath, newSettings.runghcPath)
    }
    
    @Test
    fun testSettingsStateCopy() {
        val originalSettings = HaskellLspSettings()
        originalSettings.hlsPath = "/custom/path/hls"
        originalSettings.cabalPath = "/custom/path/cabal"
        originalSettings.runghcPath = "/custom/path/runghc"
        
        val copiedSettings = HaskellLspSettings()
        copiedSettings.loadState(originalSettings)
        
        assertEquals(originalSettings.hlsPath, copiedSettings.hlsPath)
        assertEquals(originalSettings.cabalPath, copiedSettings.cabalPath)
        assertEquals(originalSettings.runghcPath, copiedSettings.runghcPath)
        assertTrue(originalSettings !== copiedSettings)
    }
    
    @Test
    fun testGetInstance() {
        val instance = HaskellLspSettings.getInstance()
        assertNotNull(instance)
    }
}