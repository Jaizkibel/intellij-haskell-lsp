package boo.fox.haskelllsp.hpack.documentation

import boo.fox.haskelllsp.hpack.psi.HpackEntry
import boo.fox.haskelllsp.hpack.psi.HpackKey
import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.psi.HpackScalar
import boo.fox.haskelllsp.hpack.schema.HpackSchema
import boo.fox.haskelllsp.hpack.schema.HpackValueRole
import boo.fox.haskelllsp.hpack.validation.HpackPathResolver
import com.intellij.lang.documentation.DocumentationProvider
import com.intellij.psi.PsiElement

class HpackDocumentationProvider : DocumentationProvider {
    override fun getQuickNavigateInfo(element: PsiElement?, originalElement: PsiElement?): String? {
        val target = element ?: return null
        val scalar = target as? HpackScalar ?: target.parent as? HpackScalar
        if (scalar != null) {
            val role = roleForScalar(scalar)
            if (role != null) {
                val resolution = HpackPathResolver.resolve(scalar, role)
                resolution.file?.let { return it.path }
                resolution.error?.let { return it }
            }
        }
        val key = findAncestorKey(target)
        if (key != null) {
            val spec = specForKey(key)
            if (spec != null) {
                return "${spec.name}: ${spec.kindSummary}"
            }
        }
        return null
    }

    override fun generateDoc(element: PsiElement?, originalElement: PsiElement?): String? {
        val target = element ?: return null
        val scalar = target as? HpackScalar ?: target.parent as? HpackScalar
        if (scalar != null) {
            val role = roleForScalar(scalar)
            if (role != null) {
                val resolution = HpackPathResolver.resolve(scalar, role)
                val targetFile = resolution.file
                if (targetFile != null) {
                    return "<html><body><b>${escape(scalar.valueText)}</b><br/>Resolves to: ${escape(targetFile.path)}</body></html>"
                }
                resolution.error?.let {
                    return "<html><body><b>${escape(scalar.valueText)}</b><br/>${escape(it)}</body></html>"
                }
            }
        }
        val key = findAncestorKey(target)
        if (key != null) {
            val spec = specForKey(key)
            if (spec != null) {
                val description = spec.description.ifEmpty { "hpack configuration key." }
                return "<html><body><b>${escape(spec.name)}</b> <i>(${escape(spec.kindSummary)})</i><br/>${escape(description)}</body></html>"
            }
        }
        return null
    }

    private fun findAncestorKey(element: PsiElement): HpackKey? {
        var current: PsiElement? = element
        while (current != null) {
            if (current is HpackKey) return current
            if (current is HpackEntry) return current.key
            current = current.parent
        }
        return null
    }

    private fun entryForKey(key: HpackKey): HpackEntry? = key.parent as? HpackEntry

    private fun specForKey(key: HpackKey): boo.fox.haskelllsp.hpack.schema.HpackKeySpec? {
        val entry = entryForKey(key) ?: return null
        val keyName = entry.keyName ?: return null
        val mapping = entry.parent as? HpackMapping ?: return null
        val context = HpackSchema.contextForMappingAt(mapping)
        return HpackSchema.findSpec(context, keyName)
    }

    private fun roleForScalar(scalar: HpackScalar): HpackValueRole? {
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
        return HpackSchema.findSpec(context, key)?.role
    }

    private fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
