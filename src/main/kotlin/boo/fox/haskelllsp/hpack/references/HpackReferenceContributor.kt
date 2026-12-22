package boo.fox.haskelllsp.hpack.references

import boo.fox.haskelllsp.hpack.psi.HpackEntry
import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.psi.HpackScalar
import boo.fox.haskelllsp.hpack.schema.HpackSchema
import boo.fox.haskelllsp.hpack.schema.HpackValueRole
import boo.fox.haskelllsp.hpack.validation.HpackPathResolver
import com.intellij.openapi.util.TextRange
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiReferenceProvider
import com.intellij.psi.PsiReferenceRegistrar
import com.intellij.util.ProcessingContext

class HpackReferenceContributor : PsiReferenceContributor() {
    override fun registerReferenceProviders(registrar: PsiReferenceRegistrar) {
        registrar.registerReferenceProvider(
            PlatformPatterns.psiElement(HpackScalar::class.java),
            object : PsiReferenceProvider() {
                override fun getReferencesByElement(element: PsiElement, context: ProcessingContext): Array<PsiReference> {
                    val scalar = element as? HpackScalar ?: return PsiReference.EMPTY_ARRAY
                    val role = pathRoleFor(scalar) ?: return PsiReference.EMPTY_ARRAY
                    if (scalar.valueText.isBlank()) return PsiReference.EMPTY_ARRAY
                    val range = valueRange(scalar)
                    return arrayOf(HpackPathReference(scalar, range, role))
                }
            },
        )
    }

    private fun pathRoleFor(scalar: HpackScalar): HpackValueRole? {
        var current: PsiElement? = scalar.parent
        var entry: HpackEntry? = null
        while (current != null) {
            if (current is HpackEntry) {
                entry = current
                break
            }
            current = current.parent
        }
        val targetEntry = entry ?: return null
        val mapping = targetEntry.parent as? HpackMapping ?: return null
        val context = HpackSchema.contextForMappingAt(mapping)
        val key = targetEntry.keyName ?: return null
        val spec = HpackSchema.findSpec(context, key) ?: return null
        return spec.role.takeIf {
            it == HpackValueRole.DIR ||
                it == HpackValueRole.FILE ||
                it == HpackValueRole.FILE_GLOB ||
                it == HpackValueRole.MAIN_FILE ||
                it == HpackValueRole.MODULE
        }
    }

    private fun valueRange(scalar: HpackScalar): TextRange {
        val text = scalar.text
        var start = 0
        while (start < text.length && text[start].isWhitespace()) start++
        var end = text.length
        while (end > start && text[end - 1].isWhitespace()) end--
        if (end - start >= 2) {
            val first = text[start]
            val last = text[end - 1]
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                start++
                end--
            }
        }
        return TextRange(start, end)
    }

    private class HpackPathReference(
        element: HpackScalar,
        range: TextRange,
        private val role: HpackValueRole,
    ) : PsiReferenceBase<HpackScalar>(element, range, true) {
        override fun resolve(): PsiElement? {
            return HpackPathResolver.resolveElement(element, role)
        }
    }
}
