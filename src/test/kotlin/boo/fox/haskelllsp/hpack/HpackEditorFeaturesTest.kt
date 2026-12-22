package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import boo.fox.haskelllsp.hpack.structure.HpackStructureViewElement
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class HpackEditorFeaturesTest {
    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun `file type is registered for package yaml`() {
        val file = myFixture.configureByText("package.yaml", "name: demo\n")
        assertTrue(file is HpackFile)
        assertEquals(HpackFileType.INSTANCE, file.fileType)
        assertEquals("hpack package.yaml", HpackFileType.INSTANCE.name)
        assertEquals("yaml", HpackFileType.INSTANCE.defaultExtension)
    }

    @Test
    fun `syntax highlighter colors tokens`() {
        val highlighter = HpackSyntaxHighlighter()
        assertEquals(HpackSyntaxHighlighter.Key, highlighter.getTokenHighlights(HpackTokens.KEY).first())
        assertEquals(HpackSyntaxHighlighter.String, highlighter.getTokenHighlights(HpackTokens.PLAIN).first())
        assertEquals(HpackSyntaxHighlighter.Comment, highlighter.getTokenHighlights(HpackTokens.COMMENT).first())
        assertEquals(HpackSyntaxHighlighter.Error, highlighter.getTokenHighlights(HpackTokens.BAD_STRING).first())
        assertEquals(HpackSyntaxHighlighter.Punctuation, highlighter.getTokenHighlights(HpackTokens.COLON).first())
        assertEquals(HpackSyntaxHighlighter.Dash, highlighter.getTokenHighlights(HpackTokens.DASH).first())
    }

    @Test
    fun `folding builder folds nested blocks`() {
        val file = myFixture.configureByText(
            "package.yaml",
            """
            name: demo
            executables:
              app:
                source-dirs: app
                main: Main.hs
            dependencies:
              - base
            """.trimIndent() + "\n",
        )
        val document = myFixture.editor.document
        ReadAction.compute<Unit, RuntimeException> {
            val regions = HpackFoldingBuilder().buildFoldRegions(file, document, false)
            assertTrue(regions.isNotEmpty(), "Expected folding regions")
            assertTrue(regions.any { it.range.length > 0 })
        }
    }

    @Test
    fun `structure view exposes package sections`() {
        val file = myFixture.configureByText(
            "package.yaml",
            """
            name: demo
            library:
              source-dirs: src
              exposed-modules: Demo
            executables:
              app:
                main: Main.hs
            """.trimIndent(),
        )
        ReadAction.compute<Unit, RuntimeException> {
            val root = HpackStructureViewElement(file)
            val children = root.children
            assertTrue(children.isNotEmpty())
            val presentations = children.mapNotNull { it.presentation.presentableText }
            assertTrue(presentations.any { it.startsWith("name:") }, presentations.toString())
            assertTrue(presentations.any { it.startsWith("library:") }, presentations.toString())
            assertTrue(presentations.any { it.startsWith("executables:") }, presentations.toString())
            assertNotNull(root.presentation.getIcon(false))
        }
    }

    @Test
    fun `commenter uses hash line comments`() {
        val commenter = HpackCommenter()
        assertEquals("#", commenter.lineCommentPrefix)
        assertEquals(null, commenter.blockCommentPrefix)
        assertEquals(null, commenter.blockCommentSuffix)
    }

    @Test
    fun `color settings page exposes descriptors and demo`() {
        val page = HpackColorSettingsPage()
        assertEquals("hpack package.yaml", page.displayName)
        assertTrue(page.attributeDescriptors.isNotEmpty())
        assertTrue(page.demoText.contains("name"))
        assertFalse(page.additionalHighlightingTagToDescriptorMap.isEmpty())
    }

    @Test
    fun `brace matcher pairs brackets and braces`() {
        val pairs = HpackBraceMatcher().pairs
        assertEquals(2, pairs.size)
        assertTrue(pairs.any { it.leftBraceType == HpackTokens.LBRACKET && it.rightBraceType == HpackTokens.RBRACKET })
        assertTrue(pairs.any { it.leftBraceType == HpackTokens.LBRACE && it.rightBraceType == HpackTokens.RBRACE })
    }
}
