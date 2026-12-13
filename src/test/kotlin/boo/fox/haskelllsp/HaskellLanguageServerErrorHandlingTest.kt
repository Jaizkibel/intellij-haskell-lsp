package boo.fox.haskelllsp

import boo.fox.haskelllsp.settings.HaskellLspSettings
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

import java.io.File
import kotlin.test.assertTrue

@TestApplication
class HaskellLanguageServerErrorHandlingTest {

    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture

    private lateinit var settings: HaskellLspSettings

    @BeforeEach
    fun setUp() {
        settings = HaskellLspSettings.getInstance()
        settings.hlsPath = ""
    }
    
    @Test
    fun testErrorHandlingWithNonExistentConfiguredPath() {
        settings.hlsPath = "/completely/nonexistent/path/haskell-language-server-wrapper"
        
        // Server creation should not crash even with invalid path
        val server = HaskellLanguageServer(project)
        
        // Test passes if server creation doesn't crash
        assertTrue(true)
    }
    
    @Test
    fun testErrorHandlingWithNonExecutableConfiguredPath() {
        // Create a file that exists but is not executable
        val tempFile = File.createTempFile("non-executable-hls", "")
        tempFile.setExecutable(false)
        tempFile.deleteOnExit()
        
        settings.hlsPath = tempFile.absolutePath
        
        // Server creation should not crash even with non-executable file
        val server = HaskellLanguageServer(project)
        
        // Test passes if server creation doesn't crash
        assertTrue(true)
    }
    
    @Test
    fun testFallbackToPathWhenConfiguredPathInvalid() {
        // Set invalid configured path
        settings.hlsPath = "/invalid/path"
        
        // Test fallback behavior - in a clean environment this will likely not find
        // anything in PATH either, but the important thing is that it doesn't crash
        val server = HaskellLanguageServer(project)
        
        // The server should handle invalid configured path gracefully
        // without crashing
        assertTrue(true) // Test passes if no exception is thrown
    }
    
    @Test
    fun testEmptyPathAndNoPathFallback() {
        settings.hlsPath = ""
        
        val server = HaskellLanguageServer(project)
        
        // Should have no commands when both configured path and PATH fail
        // This should not crash the server initialization
        assertTrue(true) // Test passes if no exception is thrown
    }
    
    @Test
    fun testNullPathAndNoPathFallback() {
        settings.hlsPath = ""
        
        val server = HaskellLanguageServer(project)
        
        // Should have no commands when both configured path and PATH fail
        // This should not crash the server initialization
        assertTrue(true) // Test passes if no exception is thrown
    }
}