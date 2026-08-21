package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.Location
import com.intellij.execution.PsiLocation
import com.intellij.execution.testframework.sm.runner.SMTestLocator
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import java.io.File

class CabalTestLocator : SMTestLocator {
    override fun getLocation(
        protocol: String,
        path: String,
        project: Project,
        scope: GlobalSearchScope
    ): MutableList<Location<PsiElement>> {
        val result = mutableListOf<Location<PsiElement>>()

        when (protocol) {
            "file", "haskell_spec" -> {
                val parsed = parseFilePathWithCoordinates(path)
                val virtualFile = findVirtualFile(parsed.filePath, project, scope) ?: return result
                val psiFile = PsiManager.getInstance(project).findFile(virtualFile) ?: return result

                val location: Location<PsiElement> = if (parsed.line > 0) {
                    val document = PsiDocumentManager.getInstance(project).getDocument(psiFile)
                    if (document != null && document.lineCount > 0) {
                        val lineIndex = (parsed.line - 1).coerceIn(0, document.lineCount - 1)
                        val lineStart = document.getLineStartOffset(lineIndex)
                        val lineEnd = document.getLineEndOffset(lineIndex)
                        val colOffset = if (parsed.column > 0) (parsed.column - 1) else 0
                        val targetOffset = (lineStart + colOffset).coerceIn(lineStart, lineEnd)
                        val element: PsiElement = psiFile.findElementAt(targetOffset) ?: psiFile
                        PsiLocation(project, element)
                    } else {
                        PsiLocation(project, psiFile as PsiElement)
                    }
                } else {
                    PsiLocation(project, psiFile as PsiElement)
                }

                result.add(location)
            }
            "haskell_test" -> {
                // Test name search fallback: find by filename or spec definition
                val parts = path.split("::", ":", "/")
                val filenameCandidate = parts.firstOrNull { it.endsWith(".hs") }
                if (filenameCandidate != null) {
                    val virtualFile = findVirtualFile(filenameCandidate, project, scope)
                    if (virtualFile != null) {
                        PsiManager.getInstance(project).findFile(virtualFile)?.let { psiFile ->
                            result.add(PsiLocation(project, psiFile as PsiElement))
                        }
                    }
                }
            }
        }

        return result
    }

    private fun findVirtualFile(rawPath: String, project: Project, scope: GlobalSearchScope): VirtualFile? {
        val normalized = rawPath.replace('\\', '/')
        
        // 1. Direct path lookup
        LocalFileSystem.getInstance().findFileByPath(normalized)?.let { return it }

        // 2. Relative to project base path
        project.basePath?.let { basePath ->
            val file = File(basePath, normalized)
            if (file.exists()) {
                LocalFileSystem.getInstance().findFileByIoFile(file)?.let { return it }
            }
        }

        // 3. Relative to guessProjectDir
        project.guessProjectDir()?.let { dir ->
            dir.findFileByRelativePath(normalized)?.let { return it }
        }

        // 4. By filename in scope
        val fileName = File(normalized).name
        val files = FilenameIndex.getVirtualFilesByName(fileName, scope)
        if (files.isNotEmpty()) {
            return files.first()
        }

        return null
    }

    data class ParsedCoordinates(val filePath: String, val line: Int, val column: Int)

    companion object {
        fun parseFilePathWithCoordinates(path: String): ParsedCoordinates {
            // Examples:
            // test/Spec.hs:24:5
            // /home/user/proj/test/Spec.hs:24:5
            // C:\proj\test\Spec.hs:24:5
            // Spec.hs:24
            val regex = Regex("""^(.*?)(?::(\d+)(?::(\d+))?)?$""")
            val match = regex.matchEntire(path) ?: return ParsedCoordinates(path, -1, -1)
            val filePath = match.groupValues[1]
            val line = match.groupValues[2].toIntOrNull() ?: -1
            val col = match.groupValues[3].toIntOrNull() ?: -1
            return ParsedCoordinates(filePath, line, col)
        }
    }
}