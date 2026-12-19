package boo.fox.haskelllsp.runconfiguration

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import java.io.IOException
import java.nio.file.InvalidPathException
import java.nio.file.Paths

internal enum class CabalTargetKind(val cabalPrefix: String) {
    EXECUTABLE("exe"),
    TEST_SUITE("test")
}

internal fun cabalTargetKindForCommand(command: String): CabalTargetKind? = when (command.trim()) {
    "run", "v2-run" -> CabalTargetKind.EXECUTABLE
    "test", "v2-test" -> CabalTargetKind.TEST_SUITE
    else -> null
}

internal fun isCabalTestCommand(command: String): Boolean =
    cabalTargetKindForCommand(command) == CabalTargetKind.TEST_SUITE

internal data class CabalTarget(
    val packageName: String,
    val name: String,
    val kind: CabalTargetKind
)

internal data class CabalTargets(
    val executables: List<String> = emptyList(),
    val testSuites: List<String> = emptyList()
) {
    fun forKind(kind: CabalTargetKind): List<String> = when (kind) {
        CabalTargetKind.EXECUTABLE -> executables
        CabalTargetKind.TEST_SUITE -> testSuites
    }
}

internal data class ParsedCabalFile(
    val packageName: String,
    val targets: List<CabalTarget>
)

internal object CabalTargetDiscovery {
    private val excludedDirectories = setOf(
        ".git", ".hg", ".svn", ".idea", ".stack-work", ".venv",
        "dist", "dist-newstyle", "node_modules", "vendor"
    )

    fun discover(project: Project, workingDirectory: String?): CabalTargets {
        val rootPath = resolveRootPath(project, workingDirectory) ?: return CabalTargets()
        val root = findVirtualFile(rootPath) ?: return CabalTargets()

        val targets = ReadAction.compute<List<CabalTarget>, RuntimeException> {
            val files = findCabalFiles(root)
            files.flatMap { file ->
                val fallbackPackageName = file.nameWithoutExtension
                readText(file)?.let { parseCabalFile(it, fallbackPackageName).targets }.orEmpty()
            }
        }
        return buildCabalTargets(targets)
    }

    private fun resolveRootPath(project: Project, workingDirectory: String?): String? {
        val basePath = project.basePath ?: project.guessProjectDir()?.path
        val configured = workingDirectory?.trim().orEmpty()
        if (configured.isEmpty()) return basePath

        return try {
            val configuredPath = Paths.get(FileUtil.toSystemIndependentName(configured))
            when {
                configuredPath.isAbsolute -> configuredPath.normalize().toString()
                basePath != null -> Paths.get(FileUtil.toSystemIndependentName(basePath))
                    .resolve(configuredPath)
                    .normalize()
                    .toString()
                else -> configuredPath.toAbsolutePath().normalize().toString()
            }
        } catch (_: InvalidPathException) {
            configured
        }
    }

    private fun findVirtualFile(path: String, refreshIfMissing: Boolean = true): VirtualFile? {
        val normalized = FileUtil.toSystemIndependentName(path)
        val localFileSystem = LocalFileSystem.getInstance()
        localFileSystem.findFileByPath(normalized)?.let { return it }
        if (!refreshIfMissing) return null
        return ApplicationManager.getApplication().runWriteAction<VirtualFile?> {
            localFileSystem.refreshAndFindFileByPath(normalized)
        }
    }

    private fun findCabalFiles(root: VirtualFile): List<VirtualFile> {
        val allUnderRoot = LinkedHashMap<String, VirtualFile>()
        collectCabalFilesUnder(root, allUnderRoot)

        val projectFile = root.findChild("cabal.project") ?: return allUnderRoot.values.toList()
        val specs = readText(projectFile)?.let(::parseCabalProjectPackageSpecs).orEmpty()
        if (specs.isEmpty()) return allUnderRoot.values.toList()

        val selected = LinkedHashMap<String, VirtualFile>()
        for (spec in specs) {
            if (containsGlob(spec)) {
                val pattern = globToRegex(normalizeRelativeSpec(spec))
                for ((relativePath, file) in allUnderRoot) {
                    if (pattern.matches(relativePath)) {
                        selected[file.path] = file
                    }
                }
            } else {
                val target = resolveRelative(root, spec) ?: continue
                when {
                    target.isDirectory -> collectCabalFilesUnder(target, selected)
                    !target.isDirectory && target.extension == "cabal" -> selected[target.path] = target
                }
            }
        }

        // Do not hide every suggestion when cabal.project uses syntax this lightweight
        // reader does not understand. Falling back still leaves free-text targets usable.
        return if (selected.isEmpty()) allUnderRoot.values.toList() else selected.values.toList()
    }

    private fun collectCabalFilesUnder(directory: VirtualFile, result: MutableMap<String, VirtualFile>) {
        if (!directory.isDirectory) return
        for (child in directory.children) {
            if (!child.isValid) continue
            when {
                child.isDirectory -> {
                    if (child.name !in excludedDirectories) {
                        collectCabalFilesUnder(child, result)
                    }
                }
                child.extension == "cabal" -> result[child.path] = child
            }
        }
    }

    private fun resolveRelative(root: VirtualFile, spec: String): VirtualFile? {
        val normalizedSpec = normalizeRelativeSpec(spec)
        val targetPath = try {
            Paths.get(root.path).resolve(FileUtil.toSystemIndependentName(normalizedSpec)).normalize().toString()
        } catch (_: InvalidPathException) {
            return null
        }
        return findVirtualFile(targetPath, refreshIfMissing = false)
    }

    private fun readText(file: VirtualFile): String? = try {
        VfsUtilCore.loadText(file)
    } catch (_: IOException) {
        null
    }

    internal fun buildCabalTargets(rawTargets: List<CabalTarget>): CabalTargets {
        val uniqueTargets = rawTargets.distinctBy { Triple(it.kind, it.packageName, it.name) }
        val nameCounts = uniqueTargets.groupingBy { it.kind to it.name }.eachCount()

        fun label(target: CabalTarget): String {
            val count = nameCounts[target.kind to target.name] ?: 0
            return if (count > 1) {
                "${target.packageName}:${target.kind.cabalPrefix}:${target.name}"
            } else {
                target.name
            }
        }

        fun labels(kind: CabalTargetKind): List<String> =
            uniqueTargets.asSequence()
                .filter { it.kind == kind }
                .map(::label)
                .distinct()
                .sortedBy { it.lowercase() }
                .toList()

        return CabalTargets(
            executables = labels(CabalTargetKind.EXECUTABLE),
            testSuites = labels(CabalTargetKind.TEST_SUITE)
        )
    }
}

internal fun parseCabalFile(text: String, fallbackPackageName: String): ParsedCabalFile {
    val lines = text.lineSequence()
        .map(::stripCabalComment)
        .filter { it.isNotBlank() }
        .toList()
    val baseIndent = lines.minOfOrNull(::indentationWidth) ?: 0

    var packageName = fallbackPackageName
    val rawTargets = mutableListOf<CabalTarget>()

    for (line in lines) {
        if (indentationWidth(line) != baseIndent) continue
        val content = line.trim()

        val nameMatch = packageNamePattern.matchEntire(content)
        if (nameMatch != null) {
            packageName = unquote(nameMatch.groupValues[1])
            continue
        }

        val stanzaMatch = stanzaPattern.matchEntire(content) ?: continue
        val kind = when (stanzaMatch.groupValues[1].lowercase()) {
            "executable" -> CabalTargetKind.EXECUTABLE
            "test-suite" -> CabalTargetKind.TEST_SUITE
            else -> continue
        }
        val targetName = unquote(stanzaMatch.groupValues[2])
        rawTargets += CabalTarget(packageName = packageName, name = targetName, kind = kind)
    }

    return ParsedCabalFile(
        packageName = packageName,
        targets = rawTargets.map { it.copy(packageName = packageName) }
    )
}

internal fun parseCabalProjectPackageSpecs(text: String): List<String> {
    val specs = mutableListOf<String>()
    var readingPackages = false

    for (rawLine in text.lineSequence()) {
        val line = stripCabalComment(rawLine)
        if (line.isBlank()) continue

        if (!line.first().isWhitespace()) {
            readingPackages = false
            val match = projectPackagesPattern.matchEntire(line.trim()) ?: continue
            readingPackages = true
            specs += splitProjectPackageSpecs(match.groupValues[2])
        } else if (readingPackages) {
            specs += splitProjectPackageSpecs(line.trim())
        }
    }
    return specs
}

private val packageNamePattern = Regex("""^name\s*:\s*(\S+).*$""", RegexOption.IGNORE_CASE)
private val stanzaPattern = Regex("""^(executable|test-suite)\s+(\S+).*$""", RegexOption.IGNORE_CASE)
private val projectPackagesPattern = Regex("""^(packages|optional-packages)\s*:(.*)$""", RegexOption.IGNORE_CASE)

private fun indentationWidth(line: String): Int {
    var width = 0
    for (char in line) {
        when (char) {
            ' ' -> width++
            '\t' -> width += 8 - (width % 8)
            else -> return width
        }
    }
    return width
}

private fun stripCabalComment(line: String): String {
    var quote: Char? = null
    var index = 0
    while (index < line.length) {
        val char = line[index]
        if (quote != null) {
            if (char == quote && (index == 0 || line[index - 1] != '\\')) {
                quote = null
            }
        } else {
            when {
                char == '"' || char == '\'' -> quote = char
                char == '-' && index + 1 < line.length && line[index + 1] == '-' &&
                    (index == 0 || line[index - 1].isWhitespace()) -> return line.substring(0, index)
            }
        }
        index++
    }
    return line
}

private fun unquote(value: String): String =
    value.removeSurrounding("\"").removeSurrounding("'")

private fun splitProjectPackageSpecs(value: String): List<String> =
    value.trim().split(Regex("""[\s,]+""")).filter { it.isNotEmpty() }

private fun normalizeRelativeSpec(spec: String): String {
    var normalized = FileUtil.toSystemIndependentName(spec.trim())
    while (normalized.startsWith("./")) normalized = normalized.removePrefix("./")
    normalized = normalized.removeSuffix("/")
    return if (normalized.isEmpty()) "." else normalized
}

private fun containsGlob(spec: String): Boolean = spec.any { it == '*' || it == '?' || it == '[' }

private fun globToRegex(glob: String): Regex {
    val regex = StringBuilder("^")
    var index = 0
    while (index < glob.length) {
        val char = glob[index]
        when (char) {
            '*' -> {
                if (index + 1 < glob.length && glob[index + 1] == '*') {
                    regex.append(".*")
                    index++
                } else {
                    regex.append("[^/]*")
                }
            }
            '?' -> regex.append("[^/]")
            '[' -> {
                val closing = glob.indexOf(']', index + 1)
                if (closing > index) {
                    regex.append(glob.substring(index, closing + 1))
                    index = closing
                } else {
                    regex.append("\\[")
                }
            }
            else -> regex.append(Regex.escape(char.toString()))
        }
        index++
    }
    return Regex(regex.append('$').toString())
}
