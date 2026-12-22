package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.language.HaskellFile
import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.actions.ConfigurationFromContext
import com.intellij.execution.actions.LazyRunConfigurationProducer
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile

class CabalRunConfigurationProducer : LazyRunConfigurationProducer<CabalRunConfiguration>() {

    override fun getConfigurationFactory(): ConfigurationFactory {
        return CabalRunConfigurationType().configurationFactories[0]
    }

    override fun setupConfigurationFromContext(
        configuration: CabalRunConfiguration,
        context: ConfigurationContext,
        sourceElement: Ref<PsiElement>
    ): Boolean {
        val psiFile = context.psiLocation?.containingFile ?: return false
        val virtualFile = psiFile.virtualFile ?: return false
        val fileName = virtualFile.name

        if (fileName.endsWith(".cabal")) {
            configuration.name = "Cabal build"
            configuration.options.command = "build"
            configuration.options.workingDirectory = virtualFile.parent?.path ?: ""
            return true
        }

        if (psiFile is HaskellFile || fileName.endsWith(".hs") || fileName.endsWith(".lhs")) {
            val isTestFile = isTestFile(psiFile)
            val fileBaseName = virtualFile.nameWithoutExtension

            if (isTestFile) {
                configuration.name = "Test $fileBaseName"
                configuration.options.command = "test"
                configuration.options.testFramework = TestFramework.AutoDetect
            } else if (isMainFile(psiFile)) {
                configuration.name = "Run $fileBaseName"
                configuration.options.command = "run"
            } else {
                configuration.name = "Cabal build"
                configuration.options.command = "build"
            }

            configuration.options.workingDirectory = context.project?.basePath ?: ""
            return true
        }

        return false
    }

    override fun isConfigurationFromContext(
        configuration: CabalRunConfiguration,
        context: ConfigurationContext
    ): Boolean {
        val psiFile = context.psiLocation?.containingFile ?: return false
        val virtualFile = psiFile.virtualFile ?: return false
        val fileName = virtualFile.name

        if (fileName.endsWith(".cabal")) {
            return configuration.options.command == "build"
        }

        if (psiFile is HaskellFile || fileName.endsWith(".hs") || fileName.endsWith(".lhs")) {
            val isTest = isTestFile(psiFile)
            val isMain = isMainFile(psiFile)

            return when {
                isTest -> configuration.options.command == "test"
                isMain -> configuration.options.command == "run"
                else -> configuration.options.command == "build"
            }
        }

        return false
    }

    fun isTestFile(psiFile: PsiFile): Boolean {
        val name = psiFile.name
        if (name.endsWith("Spec.hs") || name.endsWith("Test.hs") || name.startsWith("Spec") || name.startsWith("Test")) {
            return true
        }
        val path = psiFile.virtualFile?.path ?: ""
        if (path.contains("/test/") || path.contains("\\test\\")) {
            return true
        }
        val text = try { psiFile.text } catch (_: Exception) { "" }
        if (text.contains("hspec") || text.contains("defaultMain") || text.contains("Test.Hspec") || text.contains("Test.Tasty")) {
            return true
        }
        return false
    }

    fun isMainFile(psiFile: PsiFile): Boolean =
        HaskellMainFileDetector.isMainFile(psiFile)

    /**
     * runghc is the preferred way to run a file with `main`, so Cabal
     * yields preference to it in the gutter popup / default run selection.
     */
    override fun isPreferredConfiguration(
        self: ConfigurationFromContext,
        other: ConfigurationFromContext
    ): Boolean {
        return !other.isProducedBy(RunghcRunConfigurationProducer::class.java)
    }
}
