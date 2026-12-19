package boo.fox.haskelllsp.hpack.psi

import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import com.intellij.lang.ASTNode
import com.intellij.psi.ContributedReferenceHost
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry
import com.intellij.psi.tree.IElementType

open class HpackCompositeElement(node: ASTNode) : com.intellij.extapi.psi.ASTWrapperPsiElement(node)

class HpackMapping(node: ASTNode) : HpackCompositeElement(node) {
    val entries: List<HpackEntry>
        get() = children.filterIsInstance<HpackEntry>()

    fun entry(key: String): HpackEntry? = entries.firstOrNull { it.keyName == key }
}

class HpackEntry(node: ASTNode) : HpackCompositeElement(node) {
    val key: HpackKey?
        get() = children.filterIsInstance<HpackKey>().firstOrNull()

    val keyName: String?
        get() = key?.valueText

    val valueElement: PsiElement?
        get() = children.firstOrNull {
            it is HpackMapping || it is HpackSequence || it is HpackScalar
        }

    val scalar: HpackScalar?
        get() = valueElement as? HpackScalar

    val mapping: HpackMapping?
        get() = valueElement as? HpackMapping

    val sequence: HpackSequence?
        get() = valueElement as? HpackSequence

    fun scalarValues(): List<String> = when (val value = valueElement) {
        is HpackScalar -> listOf(value.valueText)
        is HpackSequence -> value.items.mapNotNull { it.scalarValue() }
        else -> emptyList()
    }

    fun scalarElements(): List<HpackScalar> = when (val value = valueElement) {
        is HpackScalar -> listOf(value)
        is HpackSequence -> value.items.mapNotNull { it.scalarElement }
        else -> emptyList()
    }
}

class HpackKey(node: ASTNode) : HpackCompositeElement(node) {
    val valueText: String
        get() = HpackPsiUtils.unquote(text.trim())
}

class HpackScalar(node: ASTNode) : HpackCompositeElement(node), ContributedReferenceHost {
    override fun getReferences(): Array<PsiReference> = ReferenceProvidersRegistry.getReferencesFromProviders(this)

    val valueText: String
        get() = HpackPsiUtils.scalarValue(this)

    val isBlockScalar: Boolean
        get() = text.trimStart().let { it.startsWith("|") || it.startsWith(">") }
}

class HpackSequence(node: ASTNode) : HpackCompositeElement(node) {
    val items: List<HpackSequenceItem>
        get() = children.filterIsInstance<HpackSequenceItem>()
}

class HpackSequenceItem(node: ASTNode) : HpackCompositeElement(node) {
    val valueElement: PsiElement?
        get() = children.firstOrNull {
            it is HpackMapping || it is HpackSequence || it is HpackScalar
        }

    val scalarElement: HpackScalar?
        get() = valueElement as? HpackScalar

    val mappingElement: HpackMapping?
        get() = valueElement as? HpackMapping

    fun scalarValue(): String? = scalarElement?.valueText
}

class HpackError(node: ASTNode) : HpackCompositeElement(node)

object HpackPsiUtils {
    fun unquote(text: String): String {
        if (text.length >= 2) {
            val first = text.first()
            val last = text.last()
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return text.substring(1, text.length - 1)
            }
        }
        return text
    }

    fun scalarValue(scalar: HpackScalar): String {
        val builder = StringBuilder()
        var node: ASTNode? = scalar.node.firstChildNode
        var firstLine = true
        while (node != null) {
            val elementType: IElementType = node.elementType
            when (elementType) {
                HpackTokens.PLAIN, HpackTokens.STRING, HpackTokens.BLOCK_TEXT -> {
                    val text = node.text
                    if (elementType == HpackTokens.BLOCK_TEXT) {
                        if (builder.isNotEmpty()) builder.append('\n')
                        builder.append(text.trimEnd())
                    } else {
                        if (!firstLine && builder.isNotEmpty()) builder.append('\n')
                        builder.append(text.trim())
                        firstLine = false
                    }
                }
            }
            node = node.treeNext
        }
        return unquote(builder.toString().trim())
    }

    fun leafTokens(element: PsiElement): List<PsiElement> {
        val result = ArrayList<PsiElement>()
        fun visit(e: PsiElement) {
            if (e.firstChild == null) {
                result.add(e)
            } else {
                var child = e.firstChild
                while (child != null) {
                    visit(child)
                    child = child.nextSibling
                }
            }
        }
        visit(element)
        return result
    }
}
