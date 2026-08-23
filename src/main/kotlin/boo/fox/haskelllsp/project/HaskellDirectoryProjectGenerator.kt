package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.Icons
import com.intellij.openapi.module.Module
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.DirectoryProjectGeneratorBase
import javax.swing.Icon

class HaskellDirectoryProjectGenerator : DirectoryProjectGeneratorBase<HaskellProjectConfig>() {

    override fun getName(): String = "Haskell"

    override fun getDescription(): String = "Haskell project based on Cabal with optional Nix flake support"

    override fun getLogo(): Icon = Icons.Haskell

    override fun generateProject(project: Project, baseDir: VirtualFile, settings: HaskellProjectConfig, module: Module) {
        val rootDir = VfsUtil.virtualToIoFile(baseDir)
        val config = settings.copy(name = project.name.ifBlank { rootDir.name })
        HaskellProjectGenerator.generateProject(rootDir, config)
        baseDir.refresh(false, true)
    }
}
