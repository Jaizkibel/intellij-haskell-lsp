package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.Icons
import com.intellij.ide.util.projectWizard.ModuleBuilder
import com.intellij.ide.util.projectWizard.ModuleWizardStep
import com.intellij.ide.util.projectWizard.WizardContext
import com.intellij.openapi.Disposable
import com.intellij.openapi.module.ModuleType
import com.intellij.openapi.roots.ModifiableRootModel
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.File
import javax.swing.Icon

class HaskellModuleBuilder : ModuleBuilder() {

    var projectConfig: HaskellProjectConfig = HaskellProjectConfig()

    override fun getModuleType(): ModuleType<*> = HaskellModuleType.instance

    override fun getNodeIcon(): Icon = Icons.Haskell

    override fun getPresentableName(): String = "Haskell"

    override fun getDescription(): String = "Create a new Haskell Cabal project with optional Nix flake support"

    override fun getBuilderId(): String = "haskell"

    override fun getGroupName(): String = "Haskell"

    override fun getWeight(): Int = 50

    override fun getCustomOptionsStep(context: WizardContext, parentDisposable: Disposable): ModuleWizardStep {
        return HaskellModuleWizardStep(this, context)
    }

    override fun setupRootModel(modifiableRootModel: ModifiableRootModel) {
        val root = doAddContentEntry(modifiableRootModel) ?: return
        val contentEntryPath = contentEntryPath ?: return
        val rootDir = File(contentEntryPath)

        val config = projectConfig.copy(name = name ?: rootDir.name)
        HaskellProjectGenerator.generateProject(rootDir, config)

        LocalFileSystem.getInstance().refreshAndFindFileByIoFile(rootDir)?.let { vf ->
            vf.refresh(false, true)

            when (config.projectType) {
                HaskellProjectType.EXECUTABLE -> {
                    vf.findChild("app")?.let { root.addSourceFolder(it, false) }
                }
                HaskellProjectType.LIBRARY -> {
                    vf.findChild("src")?.let { root.addSourceFolder(it, false) }
                }
                HaskellProjectType.EXECUTABLE_AND_LIBRARY -> {
                    vf.findChild("src")?.let { root.addSourceFolder(it, false) }
                    vf.findChild("app")?.let { root.addSourceFolder(it, false) }
                }
            }

            if (config.includeTests) {
                vf.findChild("test")?.let { root.addSourceFolder(it, true) }
            }
        }
    }
}
