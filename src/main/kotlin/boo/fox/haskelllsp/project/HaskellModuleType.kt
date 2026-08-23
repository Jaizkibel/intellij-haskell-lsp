package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.Icons
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.module.ModuleType
import com.intellij.openapi.module.ModuleTypeManager
import javax.swing.Icon

class HaskellModuleType : ModuleType<HaskellModuleBuilder>(ID) {

    override fun createModuleBuilder(): HaskellModuleBuilder = HaskellModuleBuilder()

    override fun getName(): String = "Haskell"

    override fun getDescription(): String = "Haskell project based on Cabal with optional Nix flake support"

    override fun getNodeIcon(isOpened: Boolean): Icon = Icons.Haskell

    companion object {
        const val ID = "HASKELL_MODULE"

        val instance: HaskellModuleType
            get() = try {
                if (ApplicationManager.getApplication() != null) {
                    ModuleTypeManager.getInstance()?.findByID(ID) as? HaskellModuleType ?: HaskellModuleType()
                } else {
                    HaskellModuleType()
                }
            } catch (_: Throwable) {
                HaskellModuleType()
            }
    }
}
