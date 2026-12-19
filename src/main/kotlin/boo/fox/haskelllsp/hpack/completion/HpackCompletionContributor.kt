package boo.fox.haskelllsp.hpack.completion

import boo.fox.haskelllsp.hpack.HpackFile
import boo.fox.haskelllsp.hpack.HpackLanguage
import boo.fox.haskelllsp.hpack.psi.HpackEntry
import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.schema.HpackChildKind
import boo.fox.haskelllsp.hpack.schema.HpackContext
import boo.fox.haskelllsp.hpack.schema.HpackKeySpec
import boo.fox.haskelllsp.hpack.schema.HpackSchema
import boo.fox.haskelllsp.hpack.schema.HpackValueRole
import boo.fox.haskelllsp.hpack.validation.HpackPathResolver
import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.PsiElement

class HpackCompletionContributor : CompletionContributor() {
    init {
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(HpackLanguage.INSTANCE),
            object : CompletionProvider<CompletionParameters>() {
                override fun addCompletions(
                    parameters: CompletionParameters,
                    context: com.intellij.util.ProcessingContext,
                    result: CompletionResultSet,
                ) {
                    val file = parameters.originalFile as? HpackFile
                        ?: parameters.position.containingFile as? HpackFile
                        ?: return
                    val document = parameters.editor.document
                    val offset = parameters.offset.coerceIn(0, document.textLength)
                    val lineNumber = document.getLineNumber(offset)
                    val lineStart = document.getLineStartOffset(lineNumber)
                    val lineEnd = document.getLineEndOffset(lineNumber)
                    val before = document.text.substring(lineStart, offset)
                    val fullLine = document.text.substring(lineStart, lineEnd)

                    val colon = findKeyColon(before)
                    if (colon >= 0) {
                        val keyPart = before.substring(0, colon).trim().removePrefix("-").trim()
                        val afterColon = before.substring(colon + 1)
                        val valuePrefix = trailingValuePrefix(afterColon)
                        val resultSet = result.withPrefixMatcher(valuePrefix)
                        val entry = findEntryOnLine(file, lineNumber, document)
                        val context = contextForEntry(file, entry, lineNumber, document)
                        val spec = HpackSchema.findSpec(context, keyPart)
                            ?: HpackSchema.findSpec(HpackContext.ROOT, keyPart)
                            ?: HpackSchema.findSpec(HpackContext.COMMON, keyPart)
                        if (spec != null) {
                            addValueCompletions(file, entry, spec, resultSet)
                        }
                    } else if (isBlockSequenceItem(before)) {
                        val valuePrefix = trailingValuePrefix(sequenceValueText(before))
                        val resultSet = result.withPrefixMatcher(valuePrefix)
                        val owner = findSequenceOwner(file, lineNumber, document)
                        if (owner != null) {
                            addValueCompletions(file, owner.second, owner.first, resultSet)
                        }
                    } else {
                        val keyPrefix = trailingKeyPrefix(before)
                        val lineIndent = indentWidthBefore(fullLine)
                        val mapping = findMappingForLine(file, lineNumber, lineStart, offset, lineIndent, document)
                        val context = mapping?.let { HpackSchema.contextForMappingAt(it) }
                            ?: contextFromPreviousSectionLine(file, lineNumber, lineIndent, document)
                            ?: HpackContext.ROOT
                        val existingKeys = mapping?.entries?.mapNotNull { it.keyName }?.toSet() ?: emptySet()
                        val resultSet = result.withPrefixMatcher(keyPrefix)
                        for (spec in HpackSchema.specsFor(context)) {
                            if (spec.name in existingKeys) continue
                            val builder = LookupElementBuilder.create(spec.name)
                                .withTypeText(spec.kindSummary)
                                .withTailText(" - ${spec.description}", true)
                                .withInsertHandler { ctx, item ->
                                    val doc = ctx.document
                                    val end = ctx.tailOffset
                                    if (end <= doc.textLength && doc.text.getOrNull(end) != ':') {
                                        doc.insertString(end, ": ")
                                        ctx.editor.caretModel.moveToOffset(end + 2)
                                    }
                                }
                            resultSet.addElement(builder)
                        }
                    }
                }
            },
        )
    }

    private fun findKeyColon(before: String): Int {
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < before.length) {
            val c = before[i]
            if (inSingle) {
                if (c == '\'') inSingle = false
            } else if (inDouble) {
                if (c == '\\') i++ else if (c == '"') inDouble = false
            } else {
                when (c) {
                    '\'' -> inSingle = true
                    '"' -> inDouble = true
                    '#' -> if (i == 0 || before[i - 1].isWhitespace()) return -1
                    ':' -> if (i + 1 >= before.length || before[i + 1].isWhitespace()) return i
                    '[', '{', ',' -> return -1
                }
            }
            i++
        }
        return -1
    }

    private fun trailingKeyPrefix(before: String): String {
        val match = Regex("[A-Za-z0-9_-]*$").find(before) ?: return ""
        return match.value
    }

    private fun trailingValuePrefix(rawValue: String): String {
        val trimmed = rawValue.trimStart()
        val lastSeparator = maxOf(trimmed.lastIndexOf(','), trimmed.lastIndexOf('['), trimmed.lastIndexOf('{'))
        var token = if (lastSeparator >= 0) trimmed.substring(lastSeparator + 1).trimStart() else trimmed
        if (token.startsWith("\"") || token.startsWith("'")) {
            val quote = token.first()
            token = token.substring(1)
            if (token.endsWith(quote)) token = token.dropLast(1)
        }
        val match = Regex("[^\\s,\\[\\]{}:]*$").find(token) ?: return ""
        return match.value
    }

    private fun isBlockSequenceItem(before: String): Boolean {
        val trimmed = before.trimStart()
        return trimmed.startsWith("-") && (trimmed.length == 1 || trimmed[1].isWhitespace())
    }

    private fun sequenceValueText(before: String): String {
        val trimmed = before.trimStart()
        return if (trimmed.length <= 1) "" else trimmed.substring(1)
    }

    private fun findSequenceOwner(
        file: HpackFile,
        lineNumber: Int,
        document: Document,
    ): Pair<HpackKeySpec, HpackEntry?>? {
        val currentIndent = indentWidthBefore(lineText(document, lineNumber))
        var line = lineNumber - 1
        while (line >= 0) {
            val text = lineText(document, line)
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                line--
                continue
            }
            val prevIndent = indentWidthBefore(text)
            if (prevIndent > currentIndent) {
                line--
                continue
            }
            val prevIsDash = trimmed.startsWith("-") && (trimmed.length == 1 || trimmed[1].isWhitespace())
            if (prevIsDash) {
                if (prevIndent < currentIndent) return null
                line--
                continue
            }
            if (prevIndent == currentIndent && !trimmed.endsWith(":")) return null
            if (!trimmed.endsWith(":")) return null
            val key = trimmed.dropLast(1).trim().removePrefix("-").trim()
            val entry = findEntryOnLine(file, line, document)
            val context = contextForEntry(file, entry, line, document)
            val spec = HpackSchema.findSpec(context, key)
                ?: HpackSchema.findSpec(HpackContext.ROOT, key)
                ?: HpackSchema.findSpec(HpackContext.COMMON, key)
                ?: return null
            return spec to entry
        }
        return null
    }

    private fun indentWidthBefore(line: String): Int {
        var width = 0
        for (c in line) {
            when (c) {
                ' ' -> width++
                '\t' -> width = ((width / 8) + 1) * 8
                else -> break
            }
        }
        return width
    }

    private fun lineText(document: Document, lineNumber: Int): String {
        val start = document.getLineStartOffset(lineNumber)
        val end = document.getLineEndOffset(lineNumber)
        return document.getText(TextRange(start, end))
    }

    private fun findEntryOnLine(file: HpackFile, lineNumber: Int, document: Document): HpackEntry? {
        var found: HpackEntry? = null
        fun visit(element: PsiElement) {
            if (element is HpackEntry) {
                val offset = element.textRange.startOffset.coerceAtMost(document.textLength)
                if (document.getLineNumber(offset) == lineNumber) {
                    found = element
                    return
                }
            }
            var child = element.firstChild
            while (child != null) {
                visit(child)
                if (found != null) return
                child = child.nextSibling
            }
        }
        visit(file)
        return found
    }

    private fun contextForEntry(
        file: HpackFile,
        entry: HpackEntry?,
        lineNumber: Int,
        document: Document,
    ): HpackContext {
        entry?.parent?.let { parent ->
            if (parent is HpackMapping) {
                val ctx = HpackSchema.contextForMappingAt(parent)
                if (ctx != HpackContext.UNKNOWN) return ctx
            }
        }
        val lineStart = document.getLineStartOffset(lineNumber)
        val fullLine = lineText(document, lineNumber)
        val indent = indentWidthBefore(fullLine)
        val mapping = findMappingForLine(file, lineNumber, lineStart, lineStart, indent, document)
        if (mapping != null) {
            val ctx = HpackSchema.contextForMappingAt(mapping)
            if (ctx != HpackContext.UNKNOWN) return ctx
        }
        return contextFromPreviousSectionLine(file, lineNumber, indent, document) ?: HpackContext.ROOT
    }

    private fun contextFromPreviousSectionLine(
        file: HpackFile,
        lineNumber: Int,
        indent: Int,
        document: Document,
    ): HpackContext? {
        var line = lineNumber - 1
        while (line >= 0) {
            val text = lineText(document, line)
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                line--
                continue
            }
            val prevIndent = indentWidthBefore(text)
            if (prevIndent >= indent) {
                line--
                continue
            }
            if (!trimmed.endsWith(":")) return null
            val key = trimmed.dropLast(1).trim().removePrefix("-").trim()
            val prevEntry = findEntryOnLine(file, line, document)
            val prevContext = contextForEntry(file, prevEntry, line, document)
            return when (prevContext) {
                HpackContext.EXECUTABLES_MAP -> HpackContext.EXECUTABLE
                HpackContext.TESTS_MAP -> HpackContext.TEST
                HpackContext.BENCHMARKS_MAP -> HpackContext.BENCHMARK
                HpackContext.INTERNAL_LIBRARIES_MAP -> HpackContext.INTERNAL_LIBRARY
                HpackContext.FLAGS_MAP -> HpackContext.FLAG
                else -> {
                    val spec = HpackSchema.findSpec(prevContext, key) ?: return null
                    when (spec.childKind) {
                        HpackChildKind.FIXED_CONTEXT -> spec.childContext
                        HpackChildKind.FLAGS_MAP, HpackChildKind.COMPONENT_MAP -> HpackContext.UNKNOWN
                        HpackChildKind.DEFAULTS -> HpackContext.COMMON
                        HpackChildKind.WHEN -> HpackContext.WHEN
                        HpackChildKind.NONE -> null
                    }
                }
            }
        }
        return null
    }

    private fun findMappingForLine(
        file: HpackFile,
        lineNumber: Int,
        lineStart: Int,
        offset: Int,
        indent: Int,
        document: Document,
    ): HpackMapping? {
        val mappings = ArrayList<HpackMapping>()
        fun visit(element: PsiElement) {
            if (element is HpackMapping) mappings.add(element)
            var child = element.firstChild
            while (child != null) {
                visit(child)
                child = child.nextSibling
            }
        }
        visit(file)

        var best: HpackMapping? = null
        var bestStart = -1
        for (mapping in mappings) {
            val start = mapping.textRange.startOffset.coerceAtMost(document.textLength)
            if (start > offset) continue
            val startLine = document.getLineNumber(start)
            val startLineText = lineText(document, startLine)
            val mappingIndent = indentWidthBefore(startLineText)
            if (mappingIndent != indent) continue
            // Prefer the mapping that starts on this line or the latest mapping before it.
            if (start > bestStart) {
                bestStart = start
                best = mapping
            }
        }
        if (best != null) return best

        // Fall back to the deepest mapping containing the offset.
        var containing: HpackMapping? = null
        for (mapping in mappings) {
            if (mapping.textRange.containsOffset(offset)) {
                if (containing == null || mapping.textRange.startOffset > containing.textRange.startOffset) {
                    containing = mapping
                }
            }
        }
        return containing
    }

    private fun addValueCompletions(
        file: HpackFile,
        entry: HpackEntry?,
        spec: HpackKeySpec,
        result: CompletionResultSet,
    ) {
        val anchor: PsiElement = entry ?: file
        when (spec.role) {
            HpackValueRole.DIR -> {
                val root = HpackPathResolver.packageRoot(file) ?: return
                addDirectoryCompletions(root, result)
            }
            HpackValueRole.FILE, HpackValueRole.FILE_GLOB -> {
                val root = HpackPathResolver.packageRoot(file) ?: return
                addFileCompletions(root, result)
            }
            HpackValueRole.MAIN_FILE -> {
                val root = HpackPathResolver.packageRoot(file) ?: return
                val sourceDirs = HpackPathResolver.sourceDirsFor(anchor)
                if (sourceDirs.isEmpty()) {
                    addFileCompletions(root, result)
                } else {
                    for (dir in sourceDirs) {
                        val base = root.findFileByRelativePath(dir) ?: continue
                        if (base.isDirectory) addFileCompletions(base, result)
                    }
                }
            }
            HpackValueRole.MODULE -> {
                for (module in HpackPathResolver.discoverModules(anchor)) {
                    result.addElement(LookupElementBuilder.create(module))
                }
            }
            HpackValueRole.EXTENSION -> {
                for (extension in HpackSchema.extensionSuggestions()) {
                    result.addElement(LookupElementBuilder.create(extension))
                }
            }
            HpackValueRole.BOOL -> {
                result.addElement(LookupElementBuilder.create("True"))
                result.addElement(LookupElementBuilder.create("False"))
            }
            HpackValueRole.CONDITION -> {
                val flags = collectFlagNames(file)
                for (flag in flags) {
                    result.addElement(LookupElementBuilder.create("flag($flag)"))
                }
                for (base in listOf("os(linux)", "os(windows)", "os(macos)", "arch(x86_64)", "impl(ghc)")) {
                    result.addElement(LookupElementBuilder.create(base))
                }
            }
            HpackValueRole.DEPENDENCY -> {
                for (packageName in collectInternalPackages(file)) {
                    result.addElement(LookupElementBuilder.create(packageName))
                }
            }
            HpackValueRole.NONE -> {
                val context = entry?.parent?.let { it as? HpackMapping }?.let { HpackSchema.contextForMappingAt(it) }
                if (context != null && spec.childKind != HpackChildKind.NONE) {
                    // Nested mapping/sequence completions are handled by key completion on the next line.
                }
            }
        }
    }

    private fun addDirectoryCompletions(root: VirtualFile, result: CompletionResultSet) {
        val seen = HashSet<String>()
        fun visit(dir: VirtualFile, prefix: String, depth: Int) {
            if (depth > 6) return
            for (child in dir.children) {
                if (!child.isDirectory || child.name.startsWith(".") || child.name == "dist-newstyle" || child.name == ".stack-work") continue
                val relative = if (prefix.isEmpty()) child.name else "$prefix/${child.name}"
                if (seen.add(relative)) {
                    result.addElement(LookupElementBuilder.create(relative).withTailText("/", true))
                }
                visit(child, relative, depth + 1)
            }
        }
        visit(root, "", 0)
    }

    private fun addFileCompletions(root: VirtualFile, result: CompletionResultSet) {
        val seen = HashSet<String>()
        fun visit(file: VirtualFile, relative: String, depth: Int) {
            if (depth > 8) return
            if (relative.isNotEmpty()) {
                if (file.isDirectory) {
                    if (seen.add(relative)) {
                        // Add directories too so nested file completion is possible.
                        result.addElement(
                            LookupElementBuilder.create(relative)
                                .withTailText("/", true)
                                .withTypeText("directory"),
                        )
                    }
                } else if (seen.add(relative)) {
                    result.addElement(LookupElementBuilder.create(relative))
                }
            }
            if (file.isDirectory) {
                for (child in file.children) {
                    if (child.name.startsWith(".") || child.name == "dist-newstyle" || child.name == ".stack-work") continue
                    visit(child, if (relative.isEmpty()) child.name else "$relative/${child.name}", depth + 1)
                }
            }
        }
        visit(root, "", 0)
    }

    private fun collectFlagNames(file: HpackFile): List<String> {
        val result = ArrayList<String>()
        fun visit(element: PsiElement) {
            if (element is HpackMapping) {
                val flags = element.entry("flags")?.mapping
                if (flags != null) {
                    result.addAll(flags.entries.mapNotNull { it.keyName })
                }
            }
            var child = element.firstChild
            while (child != null) {
                visit(child)
                child = child.nextSibling
            }
        }
        visit(file)
        return result
    }

    private fun collectInternalPackages(file: HpackFile): List<String> {
        val result = LinkedHashSet<String>()
        val root = file.children.filterIsInstance<HpackMapping>().firstOrNull() ?: return emptyList()
        root.entry("name")?.scalar?.let { result.add(it.valueText) }
        for (section in listOf("executables", "tests", "benchmarks", "internal-libraries")) {
            val mapping = root.entry(section)?.mapping ?: continue
            for (entry in mapping.entries) {
                entry.keyName?.let { result.add(it) }
            }
        }
        return result.toList()
    }
}
