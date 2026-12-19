package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.Icons
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import javax.swing.Icon

class HpackColorSettingsPage : ColorSettingsPage {
    companion object {
        private val DESCRIPTORS = arrayOf(
            AttributesDescriptor("Key", HpackSyntaxHighlighter.Key),
            AttributesDescriptor("Value", HpackSyntaxHighlighter.String),
            AttributesDescriptor("Block scalar", HpackSyntaxHighlighter.BlockScalar),
            AttributesDescriptor("Comment", HpackSyntaxHighlighter.Comment),
            AttributesDescriptor("Punctuation", HpackSyntaxHighlighter.Punctuation),
            AttributesDescriptor("Sequence dash", HpackSyntaxHighlighter.Dash),
            AttributesDescriptor("Error", HpackSyntaxHighlighter.Error),
        )

        private val ADDITIONAL_TAGS = mapOf(
            "key" to HpackSyntaxHighlighter.Key,
            "str" to HpackSyntaxHighlighter.String,
            "comment" to HpackSyntaxHighlighter.Comment,
        )
    }

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = DESCRIPTORS

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    override fun getDisplayName(): String = "hpack package.yaml"

    override fun getIcon(): Icon = Icons.Cabal

    override fun getHighlighter(): SyntaxHighlighter = HpackSyntaxHighlighter()

    override fun getDemoText(): String = """
# hpack package description
<key>name</key>: example
<key>version</key>: 0.1.0
<key>description</key>: <str>An example package</str>
<key>dependencies</key>:
  - <str>base >=4.14 && <5</str>
  - <str>text</str>
<key>library</key>:
  <key>source-dirs</key>: src
  <key>exposed-modules</key>: [<str>Example</str>]
""".trimIndent()

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey> = ADDITIONAL_TAGS
}
