package boo.fox.haskelllsp.hpack.validation

import boo.fox.haskelllsp.hpack.HpackFile
import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import boo.fox.haskelllsp.hpack.psi.HpackEntry
import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.psi.HpackPsiUtils
import boo.fox.haskelllsp.hpack.psi.HpackScalar
import boo.fox.haskelllsp.hpack.psi.HpackSequence
import boo.fox.haskelllsp.hpack.schema.HpackChildKind
import boo.fox.haskelllsp.hpack.schema.HpackContext
import boo.fox.haskelllsp.hpack.schema.HpackKeySpec
import boo.fox.haskelllsp.hpack.schema.HpackSchema
import boo.fox.haskelllsp.hpack.schema.HpackValueKind
import boo.fox.haskelllsp.hpack.schema.HpackValueRole
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement

class HpackSemanticAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is HpackFile) return

        checkTabs(element, holder)
        checkBadTokens(element, holder)
        checkFlowBrackets(element, holder)

        val rootMapping = element.children.filterIsInstance<HpackMapping>().firstOrNull() ?: return
        validateMapping(rootMapping, HpackContext.ROOT, holder)
    }

    private fun checkTabs(file: HpackFile, holder: AnnotationHolder) {
        val text = file.text
        var offset = 0
        while (offset < text.length) {
            val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
            var i = offset
            var hasTab = false
            while (i < lineEnd && (text[i] == ' ' || text[i] == '\t')) {
                if (text[i] == '\t') hasTab = true
                i++
            }
            if (hasTab) {
                holder.newAnnotation(HighlightSeverity.ERROR, "Tabs are not allowed for indentation in YAML")
                    .range(TextRange(offset, i))
                    .create()
            }
            offset = if (lineEnd < text.length) lineEnd + 1 else lineEnd
        }
    }

    private fun checkBadTokens(file: HpackFile, holder: AnnotationHolder) {
        for (leaf in HpackPsiUtils.leafTokens(file)) {
            when (leaf.node.elementType) {
                HpackTokens.BAD_STRING -> holder.newAnnotation(HighlightSeverity.ERROR, "Unterminated quoted string")
                    .range(leaf.textRange).create()
                HpackTokens.BAD -> holder.newAnnotation(HighlightSeverity.ERROR, "Unexpected token")
                    .range(leaf.textRange).create()
            }
        }
    }

    private fun checkFlowBrackets(file: HpackFile, holder: AnnotationHolder) {
        val stack = ArrayDeque<Pair<PsiElement, com.intellij.psi.tree.IElementType>>()
        for (leaf in HpackPsiUtils.leafTokens(file)) {
            when (leaf.node.elementType) {
                HpackTokens.LBRACKET, HpackTokens.LBRACE -> stack.addLast(leaf to leaf.node.elementType)
                HpackTokens.RBRACKET, HpackTokens.RBRACE -> {
                    val expected = if (leaf.node.elementType == HpackTokens.RBRACKET) HpackTokens.LBRACKET else HpackTokens.LBRACE
                    if (stack.isEmpty() || stack.last().second != expected) {
                        reportError(holder, leaf, "Unmatched closing bracket")
                    } else {
                        stack.removeLast()
                    }
                }
            }
        }
        for ((leaf, _) in stack) {
            reportError(holder, leaf, "Unclosed flow bracket")
        }
    }

    private fun validateMapping(mapping: HpackMapping, context: HpackContext, holder: AnnotationHolder) {
        if (context == HpackContext.EXECUTABLES_MAP ||
            context == HpackContext.TESTS_MAP ||
            context == HpackContext.BENCHMARKS_MAP ||
            context == HpackContext.INTERNAL_LIBRARIES_MAP ||
            context == HpackContext.FLAGS_MAP
        ) {
            val childContext = when (context) {
                HpackContext.EXECUTABLES_MAP -> HpackContext.EXECUTABLE
                HpackContext.TESTS_MAP -> HpackContext.TEST
                HpackContext.BENCHMARKS_MAP -> HpackContext.BENCHMARK
                HpackContext.INTERNAL_LIBRARIES_MAP -> HpackContext.INTERNAL_LIBRARY
                else -> HpackContext.FLAG
            }
            checkDuplicateKeys(mapping, holder)
            for (entry in mapping.entries) {
                val value = entry.valueElement
                if (value is HpackMapping) {
                    validateMapping(value, childContext, holder)
                } else if (value != null) {
                    reportError(holder, value, "Expected a mapping for section '${entry.keyName}'")
                }
            }
            return
        }

        checkDuplicateKeys(mapping, holder)
        val seen = HashSet<String>()

        for (entry in mapping.entries) {
            val key = entry.key ?: continue
            val keyName = entry.keyName ?: continue
            seen.add(keyName)

            if ((context == HpackContext.LIBRARY || context == HpackContext.INTERNAL_LIBRARY) && keyName == "main") {
                reportError(holder, key, "'main' is not allowed in library sections")
                continue
            }

            val spec = HpackSchema.findSpec(context, keyName)
            if (spec == null) {
                val suggestion = suggestKey(context, keyName)
                val suffix = if (suggestion != null) ". Did you mean '$suggestion'?" else ""
                reportWarning(holder, key, "Unknown key '$keyName'$suffix")
                continue
            }

            validateEntry(entry, spec, context, holder)
        }

        for (spec in HpackSchema.specsFor(context)) {
            if (spec.required && spec.name !in seen) {
                val severity = if (context == HpackContext.WHEN) HighlightSeverity.ERROR else HighlightSeverity.WARNING
                holder.newAnnotation(severity, "Missing required field '${spec.name}'")
                    .range(mapping.textRange)
                    .create()
            }
        }
    }

    private fun checkDuplicateKeys(mapping: HpackMapping, holder: AnnotationHolder) {
        val seen = HashMap<String, HpackEntry>()
        for (entry in mapping.entries) {
            val keyName = entry.keyName ?: continue
            val previous = seen.putIfAbsent(keyName, entry)
            if (previous != null) {
                val key = entry.key ?: entry
                reportError(holder, key, "Duplicate key '$keyName'")
            }
        }
    }

    private fun validateEntry(
        entry: HpackEntry,
        spec: HpackKeySpec,
        context: HpackContext,
        holder: AnnotationHolder,
    ) {
        val value = entry.valueElement
        val actualKind = when (value) {
            is HpackMapping -> HpackValueKind.MAPPING
            is HpackSequence -> HpackValueKind.SEQUENCE
            is HpackScalar -> HpackValueKind.SCALAR
            else -> null
        }

        if (value == null) {
            if (spec.kinds == setOf(HpackValueKind.MAPPING)) {
                reportError(holder, entry, "Expected mapping for key '${spec.name}'")
            }
            return
        }

        if (actualKind == null || actualKind !in spec.kinds) {
            reportError(holder, value, "Expected ${spec.kindSummary} for key '${spec.name}'")
            return
        }

        if (spec.role != HpackValueRole.NONE) {
            validateRole(entry, spec.role, holder)
        }

        when (spec.childKind) {
            HpackChildKind.FIXED_CONTEXT -> {
                if (value is HpackMapping) {
                    validateMapping(value, spec.childContext ?: HpackContext.UNKNOWN, holder)
                }
            }
            HpackChildKind.COMPONENT_MAP -> {
                if (value is HpackMapping) {
                    val mapContext = when (spec.childContext) {
                        HpackContext.EXECUTABLE -> HpackContext.EXECUTABLES_MAP
                        HpackContext.TEST -> HpackContext.TESTS_MAP
                        HpackContext.BENCHMARK -> HpackContext.BENCHMARKS_MAP
                        HpackContext.INTERNAL_LIBRARY -> HpackContext.INTERNAL_LIBRARIES_MAP
                        else -> HpackContext.UNKNOWN
                    }
                    validateMapping(value, mapContext, holder)
                }
            }
            HpackChildKind.FLAGS_MAP -> {
                if (value is HpackMapping) validateMapping(value, HpackContext.FLAGS_MAP, holder)
            }
            HpackChildKind.DEFAULTS -> {
                if (value is HpackMapping) validateMapping(value, HpackContext.COMMON, holder)
            }
            HpackChildKind.WHEN -> validateWhenValue(value, context, holder)
            HpackChildKind.NONE -> {}
        }
    }

    private fun validateWhenValue(value: PsiElement, enclosingContext: HpackContext, holder: AnnotationHolder) {
        when (value) {
            is HpackMapping -> validateWhenItem(value, enclosingContext, holder)
            is HpackSequence -> {
                for (item in value.items) {
                    val mapping = item.mappingElement
                    if (mapping == null) {
                        reportError(holder, item, "Expected a mapping in 'when' sequence")
                    } else {
                        validateWhenItem(mapping, enclosingContext, holder)
                    }
                }
            }
        }
    }

    private fun validateWhenItem(mapping: HpackMapping, enclosingContext: HpackContext, holder: AnnotationHolder) {
        checkDuplicateKeys(mapping, holder)
        val seen = HashSet<String>()
        for (entry in mapping.entries) {
            val keyName = entry.keyName ?: continue
            val key = entry.key ?: entry
            seen.add(keyName)
            when (keyName) {
                "condition" -> {
                    val scalar = entry.scalar
                    if (scalar == null) {
                        reportError(holder, entry, "Expected scalar for 'condition'")
                    } else {
                        validateCondition(scalar, holder)
                    }
                }
                "then" -> {
                    val branch = entry.mapping
                    if (branch == null) {
                        reportError(holder, entry, "Expected mapping for 'then'")
                    } else {
                        validateMapping(branch, enclosingContext, holder)
                    }
                }
                "else" -> {
                    val branch = entry.mapping
                    if (branch == null) {
                        reportError(holder, entry, "Expected mapping for 'else'")
                    } else {
                        validateMapping(branch, enclosingContext, holder)
                    }
                }
                else -> reportWarning(holder, key, "Unknown key '$keyName' in 'when' block")
            }
        }
        if ("condition" !in seen) {
            reportError(holder, mapping, "Missing required field 'condition' in 'when' block")
        }
        if ("then" !in seen) {
            reportError(holder, mapping, "Missing required field 'then' in 'when' block")
        }
    }

    private fun validateRole(entry: HpackEntry, role: HpackValueRole, holder: AnnotationHolder) {
        val scalars = entry.scalarElements()
        for (scalar in scalars) {
            when (role) {
                HpackValueRole.BOOL -> validateBoolean(scalar, holder)
                HpackValueRole.DEPENDENCY -> validateDependency(scalar, holder)
                HpackValueRole.EXTENSION -> validateExtensions(scalar, holder)
                HpackValueRole.CONDITION -> validateCondition(scalar, holder)
                HpackValueRole.DIR,
                HpackValueRole.FILE,
                HpackValueRole.FILE_GLOB,
                HpackValueRole.MAIN_FILE,
                HpackValueRole.MODULE -> validatePath(scalar, role, holder)
                HpackValueRole.NONE -> {}
            }
        }
    }

    private fun validateBoolean(scalar: HpackScalar, holder: AnnotationHolder) {
        val value = scalar.valueText.trim().lowercase()
        if (value !in setOf("true", "false", "yes", "no", "on", "off")) {
            reportError(holder, scalar, "Expected a boolean value (true/false)")
        }
    }

    private fun validateDependency(scalar: HpackScalar, holder: AnnotationHolder) {
        val value = scalar.valueText.trim()
        if (value.isEmpty()) {
            reportError(holder, scalar, "Empty dependency")
            return
        }
        val packageName = value.takeWhile { !it.isWhitespace() }
        if (!packageName.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]*"))) {
            reportError(holder, scalar, "Invalid dependency name: $packageName")
        }
        if (value.count { it == '(' } != value.count { it == ')' }) {
            reportError(holder, scalar, "Unbalanced parentheses in dependency: $value")
        }
    }

    private fun validateExtensions(scalar: HpackScalar, holder: AnnotationHolder) {
        val value = scalar.valueText.trim()
        if (value.isEmpty()) return
        val extensions = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        for (extension in extensions) {
            if (!extension.matches(Regex("[A-Za-z][A-Za-z0-9_]*"))) {
                reportError(holder, scalar, "Invalid GHC extension name: $extension")
            } else if (!HpackSchema.isKnownExtension(extension)) {
                reportWarning(holder, scalar, "Unknown GHC extension: $extension")
            }
        }
    }

    private fun validateCondition(scalar: HpackScalar, holder: AnnotationHolder) {
        val value = scalar.valueText.trim()
        if (value.isEmpty()) {
            reportError(holder, scalar, "Empty condition")
            return
        }
        var depth = 0
        for (c in value) {
            if (c == '(') depth++
            if (c == ')') {
                depth--
                if (depth < 0) {
                    reportError(holder, scalar, "Unbalanced parentheses in condition")
                    return
                }
            }
        }
        if (depth != 0) {
            reportError(holder, scalar, "Unbalanced parentheses in condition")
            return
        }
        val predicateRegex = Regex("\\b([A-Za-z_][A-Za-z0-9_]*)\\s*\\(")
        for (match in predicateRegex.findAll(value)) {
            val predicate = match.groupValues[1]
            if (predicate !in setOf("flag", "os", "arch", "impl")) {
                reportWarning(holder, scalar, "Unknown condition predicate: $predicate")
            }
            if (predicate == "flag") {
                val content = value.substring(match.range.last + 1).substringBefore(')').trim()
                if (content.isEmpty()) reportError(holder, scalar, "Empty flag name in condition")
            }
        }
    }

    private fun validatePath(scalar: HpackScalar, role: HpackValueRole, holder: AnnotationHolder) {
        if (scalar.valueText.isBlank()) {
            reportError(holder, scalar, "Empty path or module name")
            return
        }
        val resolution = HpackPathResolver.resolve(scalar, role)
        if (resolution.error != null) {
            val severity = if (resolution.isWarning) HighlightSeverity.WARNING else HighlightSeverity.ERROR
            holder.newAnnotation(severity, resolution.error)
                .range(scalar.textRange)
                .create()
        }
    }

    private fun suggestKey(context: HpackContext, key: String): String? {
        val candidates = HpackSchema.specsFor(context)
        var best: String? = null
        var bestDistance = Int.MAX_VALUE
        for (spec in candidates) {
            val d = levenshtein(key, spec.name)
            if (d < bestDistance) {
                bestDistance = d
                best = spec.name
            }
        }
        return if (best != null && bestDistance <= 3 && bestDistance < key.length) best else null
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }

    private fun reportError(holder: AnnotationHolder, element: PsiElement, message: String) {
        holder.newAnnotation(HighlightSeverity.ERROR, message).range(element.textRange).create()
    }

    private fun reportWarning(holder: AnnotationHolder, element: PsiElement, message: String) {
        holder.newAnnotation(HighlightSeverity.WARNING, message).range(element.textRange).create()
    }
}
