package boo.fox.haskelllsp.hpack.validation

import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.psi.HpackScalar
import boo.fox.haskelllsp.hpack.schema.HpackValueRole
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import java.nio.file.FileSystems
import java.nio.file.InvalidPathException
import java.nio.file.Paths
import java.util.regex.PatternSyntaxException

data class HpackPathResolution(
    val file: VirtualFile? = null,
    val error: String? = null,
    val isWarning: Boolean = false,
)

object HpackPathResolver {
    private val HASKELL_EXTENSIONS = listOf(".hs", ".lhs", ".hs-boot", ".chs", ".hsc")

    fun packageRoot(file: PsiFile): VirtualFile? {
        val vf = file.virtualFile ?: file.viewProvider.virtualFile
        return vf.parent
    }

    fun packageRoot(element: PsiElement): VirtualFile? {
        val file = element.containingFile ?: return null
        return packageRoot(file)
    }

    fun sourceDirsFor(element: PsiElement): List<String> {
        val result = ArrayList<String>()
        var current: PsiElement? = element
        while (current != null) {
            if (current is HpackMapping) {
                val entry = current.entry("source-dirs")
                if (entry != null) {
                    for (value in entry.scalarValues()) {
                        val cleaned = cleanPath(value)
                        if (cleaned.isNotEmpty() && cleaned !in result) result.add(cleaned)
                    }
                }
            }
            current = current.parent
        }
        if (result.isEmpty()) {
            val file = element.containingFile
            if (file != null) {
                collectAllSourceDirs(file, result)
            }
        }
        return result
    }

    private fun collectAllSourceDirs(element: PsiElement, result: MutableList<String>) {
        if (element is HpackMapping) {
            val entry = element.entry("source-dirs")
            if (entry != null) {
                for (value in entry.scalarValues()) {
                    val cleaned = cleanPath(value)
                    if (cleaned.isNotEmpty() && cleaned !in result) result.add(cleaned)
                }
            }
        }
        var child = element.firstChild
        while (child != null) {
            collectAllSourceDirs(child, result)
            child = child.nextSibling
        }
    }

    fun resolve(scalar: HpackScalar, role: HpackValueRole): HpackPathResolution {
        val root = packageRoot(scalar) ?: return HpackPathResolution(error = "Cannot resolve package root")
        val value = scalar.valueText.trim()
        if (value.isEmpty()) return HpackPathResolution(error = "Empty path")

        return when (role) {
            HpackValueRole.DIR -> resolveDirectory(root, value)
            HpackValueRole.FILE -> resolveFile(root, value)
            HpackValueRole.FILE_GLOB -> resolveFileOrGlob(root, value)
            HpackValueRole.MAIN_FILE -> resolveMainFile(scalar, root, value)
            HpackValueRole.MODULE -> resolveModule(scalar, root, value)
            else -> HpackPathResolution()
        }
    }

    private fun resolveDirectory(root: VirtualFile, value: String): HpackPathResolution {
        if (isGlob(value)) return HpackPathResolution(error = "Directory path cannot contain glob wildcards: $value")
        val vf = findRelative(root, value)
            ?: return HpackPathResolution(error = "Directory not found: $value")
        if (!vf.isDirectory) return HpackPathResolution(error = "Expected a directory, but found a file: $value")
        return HpackPathResolution(file = vf)
    }

    private fun resolveFile(root: VirtualFile, value: String): HpackPathResolution {
        if (isGlob(value)) return resolveFileOrGlob(root, value)
        val vf = findRelative(root, value)
            ?: return HpackPathResolution(error = "File not found: $value")
        if (vf.isDirectory) return HpackPathResolution(error = "Expected a file, but found a directory: $value")
        return HpackPathResolution(file = vf)
    }

    private fun resolveFileOrGlob(root: VirtualFile, value: String): HpackPathResolution {
        if (isGlob(value)) {
            val matcher = try {
                FileSystems.getDefault().getPathMatcher("glob:$value")
            } catch (_: PatternSyntaxException) {
                return HpackPathResolution(error = "Invalid glob pattern: $value")
            } catch (_: IllegalArgumentException) {
                return HpackPathResolution(error = "Invalid glob pattern: $value")
            }
            val matches = findGlobMatches(root, matcher)
            if (matches.isEmpty()) {
                return HpackPathResolution(error = "No files match pattern: $value", isWarning = true)
            }
            return HpackPathResolution(file = matches.first())
        }
        val vf = findRelative(root, value)
            ?: return HpackPathResolution(error = "File not found: $value")
        if (vf.isDirectory) return HpackPathResolution(error = "Expected a file, but found a directory: $value")
        return HpackPathResolution(file = vf)
    }

    private fun resolveMainFile(scalar: HpackScalar, root: VirtualFile, value: String): HpackPathResolution {
        val candidates = ArrayList<String>()
        val sourceDirs = sourceDirsFor(scalar)
        for (dir in sourceDirs) {
            candidates.add(joinPath(dir, value))
        }
        candidates.add(value)
        for (candidate in candidates) {
            val vf = findRelative(root, candidate) ?: continue
            if (vf.isDirectory) {
                return HpackPathResolution(error = "Expected a main file, but found a directory: $candidate")
            }
            return HpackPathResolution(file = vf)
        }
        val searched = if (sourceDirs.isEmpty()) "package root" else "package root and source-dirs (${sourceDirs.joinToString()})"
        return HpackPathResolution(error = "Main file not found: $value (searched $searched)")
    }

    private fun resolveModule(scalar: HpackScalar, root: VirtualFile, value: String): HpackPathResolution {
        val modulePath = value.replace('.', '/')
        if (!modulePath.matches(Regex("[A-Za-z0-9_/]+"))) {
            return HpackPathResolution(error = "Invalid module name: $value")
        }
        val sourceDirs = sourceDirsFor(scalar).ifEmpty { listOf("") }
        for (dir in sourceDirs) {
            for (ext in HASKELL_EXTENSIONS) {
                val candidate = joinPath(dir, modulePath + ext)
                val vf = findRelative(root, candidate) ?: continue
                if (!vf.isDirectory) return HpackPathResolution(file = vf)
            }
        }
        val searched = sourceDirs.joinToString { it.ifEmpty { "." } }
        return HpackPathResolution(error = "Module not found: $value (searched $searched)")
    }

    fun resolveFileForRole(element: PsiElement, value: String, role: HpackValueRole): VirtualFile? {
        val root = packageRoot(element) ?: return null
        return when (role) {
            HpackValueRole.DIR -> resolveDirectory(root, value).file
            HpackValueRole.FILE -> resolveFile(root, value).file
            HpackValueRole.FILE_GLOB -> resolveFileOrGlob(root, value).file
            else -> null
        }
    }

    fun resolveModuleFile(element: PsiElement, moduleName: String): VirtualFile? {
        val root = packageRoot(element) ?: return null
        val modulePath = moduleName.replace('.', '/')
        val sourceDirs = sourceDirsFor(element).ifEmpty { listOf("") }
        for (dir in sourceDirs) {
            for (ext in HASKELL_EXTENSIONS) {
                val vf = findRelative(root, joinPath(dir, modulePath + ext)) ?: continue
                if (!vf.isDirectory) return vf
            }
        }
        return null
    }

    fun resolveElement(scalar: HpackScalar, role: HpackValueRole): PsiElement? {
        val vf = resolve(scalar, role).file ?: return null
        val project = scalar.project
        val manager = PsiManager.getInstance(project)
        return if (vf.isDirectory) manager.findDirectory(vf) else manager.findFile(vf)
    }

    fun listDirectory(root: VirtualFile?, relative: String): List<VirtualFile> {
        val dir = if (relative.isEmpty()) root else root?.findFileByRelativePath(relative.replace('\\', '/'))
        if (dir == null || !dir.isDirectory) return emptyList()
        return dir.children.sortedBy { it.name }.toList()
    }

    fun discoverModules(element: PsiElement): List<String> {
        val root = packageRoot(element) ?: return emptyList()
        val sourceDirs = sourceDirsFor(element).ifEmpty { listOf("") }
        val modules = LinkedHashSet<String>()
        for (dir in sourceDirs) {
            val vf = if (dir.isEmpty()) root else root.findFileByRelativePath(dir) ?: continue
            if (!vf.isDirectory) continue
            collectModules(vf, "", modules, 0)
        }
        return modules.sorted()
    }

    private fun collectModules(dir: VirtualFile, prefix: String, modules: MutableSet<String>, depth: Int) {
        if (depth > 12) return
        for (child in dir.children) {
            if (child.name.startsWith(".")) continue
            if (child.isDirectory) {
                collectModules(child, if (prefix.isEmpty()) child.name else "$prefix/${child.name}", modules, depth + 1)
            } else {
                val ext = HASKELL_EXTENSIONS.firstOrNull { child.name.endsWith(it) } ?: continue
                val base = child.name.removeSuffix(ext)
                val relative = if (prefix.isEmpty()) base else "$prefix/$base"
                val module = relative.replace('/', '.')
                if (module.split('.').all { part -> part.matches(Regex("[A-Z][A-Za-z0-9_']*")) }) {
                    modules.add(module)
                }
            }
        }
    }

    fun cleanPath(value: String): String {
        var path = value.trim()
        if (path.length >= 2 && ((path.first() == '"' && path.last() == '"') || (path.first() == '\'' && path.last() == '\''))) {
            path = path.substring(1, path.length - 1)
        }
        while (path.startsWith("./")) path = path.substring(2)
        return path.replace('\\', '/')
    }

    fun joinPath(dir: String, path: String): String {
        val cleanedDir = cleanPath(dir)
        val cleanedPath = cleanPath(path)
        return if (cleanedDir.isEmpty() || cleanedDir == ".") cleanedPath else "$cleanedDir/$cleanedPath"
    }

    fun isGlob(value: String): Boolean = value.any { it == '*' || it == '?' || it == '[' || it == '{' }

    private fun findRelative(root: VirtualFile, path: String): VirtualFile? {
        val cleaned = cleanPath(path)
        if (cleaned.isEmpty() || cleaned == ".") return root
        if (cleaned.startsWith("/")) {
            return LocalFileSystem.getInstance().findFileByPath(cleaned)
        }
        return try {
            root.findFileByRelativePath(cleaned)
        } catch (_: InvalidPathException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun findGlobMatches(root: VirtualFile, matcher: java.nio.file.PathMatcher): List<VirtualFile> {
        val matches = ArrayList<VirtualFile>()
        var visited = 0
        val maxVisited = 5000
        fun visit(file: VirtualFile, relative: String) {
            if (visited >= maxVisited) return
            visited++
            if (relative.isNotEmpty()) {
                val path = try {
                    Paths.get(relative)
                } catch (_: InvalidPathException) {
                    null
                }
                if (path != null && matcher.matches(path)) {
                    matches.add(file)
                }
            }
            if (file.isDirectory) {
                for (child in file.children) {
                    if (child.name.startsWith(".") || child.name == "dist-newstyle" || child.name == ".stack-work") continue
                    visit(child, if (relative.isEmpty()) child.name else "$relative/${child.name}")
                }
            }
        }
        visit(root, "")
        return matches
    }
}
