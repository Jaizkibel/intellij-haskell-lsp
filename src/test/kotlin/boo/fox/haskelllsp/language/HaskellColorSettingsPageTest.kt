package boo.fox.haskelllsp.language

import boo.fox.haskelllsp.Icons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaskellColorSettingsPageTest {

    private val page = HaskellColorSettingsPage()

    @Test
    fun testDisplayName() {
        assertEquals("Haskell", page.displayName)
    }

    @Test
    fun testIcon() {
        assertEquals(Icons.Haskell, page.icon)
    }

    @Test
    fun testHighlighter() {
        val highlighter = page.highlighter
        assertTrue("Highlighter should be HaskellSyntaxHighlighter", highlighter is HaskellSyntaxHighlighter)
    }

    @Test
    fun testDemoText() {
        val demoText = page.demoText
        assertNotNull(demoText)
        assertTrue(demoText.isNotEmpty())
        assertTrue(demoText.contains("module Example.Syntax"))
        assertTrue(demoText.contains("data <type>Shape</type>"))
        assertTrue(demoText.contains("forall"))
        assertTrue(demoText.contains("{-# LANGUAGE"))
        assertTrue(demoText.contains("#ifdef"))
    }

    @Test
    fun testAttributeDescriptors() {
        val descriptors = page.attributeDescriptors
        assertNotNull(descriptors)
        assertTrue("Should define attribute descriptors", descriptors.isNotEmpty())

        val keys = descriptors.map { it.key }.toSet()
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Keyword))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Constructor))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Variable))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Comment))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.BlockComment))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.DocComment))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.String))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Character))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Number))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Operator))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.ReservedSymbol))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Pragma))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Directive))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Parentheses))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Brace))
        assertTrue(keys.contains(HaskellSyntaxHighlighter.Bracket))
    }

    @Test
    fun testColorDescriptors() {
        assertEquals(0, page.colorDescriptors.size)
    }

    @Test
    fun testAdditionalHighlightingTags() {
        val tags = page.additionalHighlightingTagToDescriptorMap
        assertNotNull(tags)
        assertTrue(tags.containsKey("type"))
        assertTrue(tags.containsKey("fn"))
        assertTrue(tags.containsKey("var"))
        assertTrue(tags.containsKey("pragma"))
        assertTrue(tags.containsKey("directive"))
        assertTrue(tags.containsKey("doc"))
    }
}
