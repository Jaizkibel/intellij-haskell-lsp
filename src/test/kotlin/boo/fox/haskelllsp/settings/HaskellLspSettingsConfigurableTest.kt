package boo.fox.haskelllsp.settings

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class HaskellLspSettingsConfigurableTest {

    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture
    
    @Test
    fun testConfigurableCreation() {
        val configurable = HaskellLspSettingsConfigurable(project)
        assertEquals("Haskell LSP", configurable.displayName)
    }
    
    @Test
    fun testConfigurableComponentCreation() {
        val configurable = HaskellLspSettingsConfigurable(project)
        
        // Create component to test initial state
        val component = configurable.createComponent()
        assertNotNull(component)
    }
    
    @Test
    fun testConfigurableApplyAndReset() {
        val configurable = HaskellLspSettingsConfigurable(project)
        
        // Create component to ensure UI is initialized
        configurable.createComponent()
        
        // Test basic functionality - these operations should not crash
        configurable.reset()
        configurable.apply()
        
        // Test passes if no exception is thrown
        assertTrue(true)
    }
}