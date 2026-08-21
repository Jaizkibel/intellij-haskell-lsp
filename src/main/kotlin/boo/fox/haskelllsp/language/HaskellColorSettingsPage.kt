package boo.fox.haskelllsp.language

import boo.fox.haskelllsp.Icons
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import javax.swing.Icon

class HaskellColorSettingsPage : ColorSettingsPage {
    companion object {
        private val DESCRIPTORS = arrayOf(
            AttributesDescriptor("Keywords", HaskellSyntaxHighlighter.Keyword),
            AttributesDescriptor("Types and constructors", HaskellSyntaxHighlighter.Constructor),
            AttributesDescriptor("Identifiers//Variable", HaskellSyntaxHighlighter.Variable),
            AttributesDescriptor("Identifiers//Function", HaskellSyntaxHighlighter.FunctionName),
            AttributesDescriptor("Comments//Line comment", HaskellSyntaxHighlighter.Comment),
            AttributesDescriptor("Comments//Block comment", HaskellSyntaxHighlighter.BlockComment),
            AttributesDescriptor("Comments//Haddock doc", HaskellSyntaxHighlighter.DocComment),
            AttributesDescriptor("String//String text", HaskellSyntaxHighlighter.String),
            AttributesDescriptor("String//Character", HaskellSyntaxHighlighter.Character),
            AttributesDescriptor("Number", HaskellSyntaxHighlighter.Number),
            AttributesDescriptor("Operators and signs//Operator", HaskellSyntaxHighlighter.Operator),
            AttributesDescriptor("Operators and signs//Reserved symbol", HaskellSyntaxHighlighter.ReservedSymbol),
            AttributesDescriptor("Brackets and punctuation//Parentheses", HaskellSyntaxHighlighter.Parentheses),
            AttributesDescriptor("Brackets and punctuation//Braces", HaskellSyntaxHighlighter.Brace),
            AttributesDescriptor("Brackets and punctuation//Brackets", HaskellSyntaxHighlighter.Bracket),
            AttributesDescriptor("Brackets and punctuation//Comma", HaskellSyntaxHighlighter.Comma),
            AttributesDescriptor("Brackets and punctuation//Semicolon", HaskellSyntaxHighlighter.Semicolon),
            AttributesDescriptor("Brackets and punctuation//Dot", HaskellSyntaxHighlighter.Dot),
            AttributesDescriptor("Metadata//Pragma", HaskellSyntaxHighlighter.Pragma),
            AttributesDescriptor("Metadata//Preprocessor directive", HaskellSyntaxHighlighter.Directive),
            AttributesDescriptor("Metadata//Quasiquote", HaskellSyntaxHighlighter.Quasiquote),
            AttributesDescriptor("Errors//Bad character", HaskellSyntaxHighlighter.Illegal),
        )

        private val ADDITIONAL_HIGHLIGHTING_TAGS = mapOf(
            "fn" to HaskellSyntaxHighlighter.FunctionName,
            "type" to HaskellSyntaxHighlighter.Constructor,
            "var" to HaskellSyntaxHighlighter.Variable,
            "pragma" to HaskellSyntaxHighlighter.Pragma,
            "directive" to HaskellSyntaxHighlighter.Directive,
            "doc" to HaskellSyntaxHighlighter.DocComment,
            "qq" to HaskellSyntaxHighlighter.Quasiquote,
        )
    }

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = DESCRIPTORS

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    override fun getDisplayName(): String = "Haskell"

    override fun getIcon(): Icon = Icons.Haskell

    override fun getHighlighter(): SyntaxHighlighter = HaskellSyntaxHighlighter()

    override fun getDemoText(): String = """
{-# LANGUAGE OverloadedStrings, ScopedTypeVariables #-}
#ifdef DEBUG
#include "debug.h"
#endif

-- | A sample Haskell module demonstrating syntax highlighting.
module Example.Syntax (
    <type>Shape</type>(..),
    <fn>area</fn>,
    <fn>describe</fn>,
    <fn>main</fn>
) where

import qualified Data.Map as <type>Map</type>
import Data.Text (Text)
import qualified Data.Text.IO as <type>TIO</type>

{-| Multi-line haddock documentation
    for the Shape algebraic data type. -}
data <type>Shape</type>
    = <type>Circle</type> !<type>Double</type>
    | <type>Rectangle</type> !<type>Double</type> !<type>Double</type>
    deriving (<type>Show</type>, <type>Eq</type>)

{- Standard block comment
   explaining the type class below -}
class <type>Describable</type> a where
    <fn>describe</fn> :: a -> <type>String</type>

instance <type>Describable</type> <type>Shape</type> where
    <fn>describe</fn> (<type>Circle</type> r) = "Circle with radius " ++ show r
    <fn>describe</fn> (<type>Rectangle</type> w h) = "Rectangle " ++ show (w, h)

-- Calculate area with pattern matching and numbers
<fn>area</fn> :: forall a. (<type>Floating</type> a, <type>Ord</type> a) => <type>Shape</type> -> a
<fn>area</fn> shape = case shape of
    <type>Circle</type> r      -> pi * realToFrac (r ^ (2 :: <type>Int</type>))
    <type>Rectangle</type> w h -> realToFrac (w * h)

-- Numbers in various formats
hexVal :: <type>Int</type>
hexVal = 0xFF + 0o77

charVal :: <type>Char</type>
charVal = 'x'

<fn>main</fn> :: <type>IO</type> ()
<fn>main</fn> = do
    let shapes = [<type>Circle</type> 5.0, <type>Rectangle</type> 3.0 4.0]
    mapM_ (putStrLn . <fn>describe</fn>) shapes
    putStrLn "Finished successfully!"
""".trimIndent()

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey> =
        ADDITIONAL_HIGHLIGHTING_TAGS
}
