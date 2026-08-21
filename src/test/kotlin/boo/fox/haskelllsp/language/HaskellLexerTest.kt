package boo.fox.haskelllsp.language

import com.intellij.lexer.Lexer
import com.intellij.testFramework.LexerTestCase
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

class HaskellLexerTest : LexerTestCase() {
    override fun createLexer(): Lexer {
        return HaskellLexerAdapter()
    }

    override fun getDirPath(): String {
        return ""
    }

    fun testKeywords() {
        doTest("case", "HaskellTokenType.CASE ('case')")
        doTest("class", "HaskellTokenType.CLASS ('class')")
        doTest("data", "HaskellTokenType.DATA ('data')")
        doTest("default", "HaskellTokenType.DEFAULT ('default')")
        doTest("deriving", "HaskellTokenType.DERIVING ('deriving')")
        doTest("do", "HaskellTokenType.DO ('do')")
        doTest("else", "HaskellTokenType.ELSE ('else')")
        doTest("if", "HaskellTokenType.IF ('if')")
        doTest("import", "HaskellTokenType.IMPORT ('import')")
        doTest("in", "HaskellTokenType.IN ('in')")
        doTest("infix", "HaskellTokenType.INFIX ('infix')")
        doTest("infixl", "HaskellTokenType.INFIXL ('infixl')")
        doTest("infixr", "HaskellTokenType.INFIXR ('infixr')")
        doTest("instance", "HaskellTokenType.INSTANCE ('instance')")
        doTest("let", "HaskellTokenType.LET ('let')")
        doTest("module", "HaskellTokenType.MODULE ('module')")
        doTest("newtype", "HaskellTokenType.NEWTYPE ('newtype')")
        doTest("of", "HaskellTokenType.OF ('of')")
        doTest("then", "HaskellTokenType.THEN ('then')")
        doTest("type", "HaskellTokenType.TYPE ('type')")
        doTest("where", "HaskellTokenType.WHERE ('where')")
        doTest("forall", "HaskellTokenType.FORALL ('forall')")
        doTest("∀", "HaskellTokenType.FORALL ('∀')")
        doTest("type family", "HaskellTokenType.TYPE_FAMILY ('type family')")
        doTest("type instance", "HaskellTokenType.TYPE_INSTANCE ('type instance')")
        doTest("foreign import", "HaskellTokenType.FOREIGN_IMPORT ('foreign import')")
        doTest("foreign export", "HaskellTokenType.FOREIGN_EXPORT ('foreign export')")
    }

    fun testNumbers() {
        doTest("123", "HaskellTokenType.DECIMAL ('123')")
        doTest("1_000_000", "HaskellTokenType.DECIMAL ('1_000_000')")
        doTest("0xFF", "HaskellTokenType.HEXADECIMAL ('0xFF')")
        doTest("0o77", "HaskellTokenType.OCTAL ('0o77')")
        doTest("3.1415", "HaskellTokenType.FLOAT ('3.1415')")
        doTest("1.0e-5", "HaskellTokenType.FLOAT ('1.0e-5')")
    }

    fun testStringsAndChars() {
        doTest("\"hello world\"", "HaskellTokenType.STRING_LITERAL ('\"hello world\"')")
        doTest("'a'", "HaskellTokenType.CHARACTER_LITERAL (''a'')")
        doTest("'\\n'", "HaskellTokenType.CHARACTER_LITERAL (''\\n'')")
    }

    fun testComments() {
        doTest("-- line comment", "HaskellTokenType.COMMENT ('-- line comment')")
        doTest("{- block comment -}", "HaskellTokenType.NCOMMENT ('{- block comment -}')")
        doTest("{- nested {- comment -} here -}", "HaskellTokenType.NCOMMENT ('{- nested {- comment -} here -}')")
        doTest("-- | haddock comment", "HaskellTokenType.HADDOCK ('-- | haddock comment')")
        doTest("{-| haddock block -}", "HaskellTokenType.NHADDOCK ('{-| haddock block -}')")
    }

    fun testPragmasAndDirectives() {
        doTest("{-# LANGUAGE OverloadedStrings #-}", "HaskellTokenType.PRAGMA_START ('{-#')\n" +
                "WHITE_SPACE (' ')\n" +
                "HaskellTokenType.ONE_PRAGMA ('LANGUAGE')\n" +
                "WHITE_SPACE (' ')\n" +
                "HaskellTokenType.ONE_PRAGMA ('OverloadedStrings')\n" +
                "WHITE_SPACE (' ')\n" +
                "HaskellTokenType.PRAGMA_END ('#-}')")
        doTest("#ifdef FLAG", "HaskellTokenType.DIRECTIVE ('#ifdef FLAG')")
        doTest("#include \"header.h\"", "HaskellTokenType.INCLUDE_DIRECTIVE ('#include \"header.h\"')")
    }

    fun testReservedSymbols() {
        doTest("::", "HaskellTokenType.COLON_COLON ('::')")
        doTest("->", "HaskellTokenType.RIGHT_ARROW ('->')")
        doTest("<-", "HaskellTokenType.LEFT_ARROW ('<-')")
        doTest("=>", "HaskellTokenType.DOUBLE_RIGHT_ARROW ('=>')")
        doTest("∷", "HaskellTokenType.COLON_COLON ('∷')")
        doTest("→", "HaskellTokenType.RIGHT_ARROW ('→')")
        doTest("←", "HaskellTokenType.LEFT_ARROW ('←')")
        doTest("⇒", "HaskellTokenType.DOUBLE_RIGHT_ARROW ('⇒')")
    }
}
