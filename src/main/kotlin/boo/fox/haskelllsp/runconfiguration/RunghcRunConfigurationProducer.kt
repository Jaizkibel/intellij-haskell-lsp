package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.language.HaskellFile
import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.actions.LazyRunConfigurationProducer
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement
import java.io.File

class RunghcRunConfigurationProducer : LazyRunConfigurationProducer<RunghcRunConfiguration>() {

    override fun getConfigurationFactory(): ConfigurationFactory {
        return RunghcRunConfigurationType().configurationFactories[0]
    }

    override fun setupConfigurationFromContext(
        configuration: RunghcRunConfiguration,
        context: ConfigurationContext,
        sourceElement: Ref<PsiElement>
    ): Boolean {
        val psiFile = context.psiLocation?.containingFile ?: return false
        val virtualFile = psiFile.virtualFile ?: return false
        val fileName = virtualFile.name

        if (psiFile is HaskellFile || fileName.endsWith(".hs") || fileName.endsWith(".lhs")) {
            if (!HaskellMainFileDetector.isMainFile(psiFile)) return false

            configuration.name = "Run ${virtualFile.nameWithoutExtension}"
            configuration.options.script = virtualFile.path
            configuration.options.workingDirectory = context.project?.basePath ?: ""
            return true
        }

        return false
    }

    override fun isConfigurationFromContext(
        configuration: RunghcRunConfiguration,
        context: ConfigurationContext
    ): Boolean {
        val psiFile = context.psiLocation?.containingFile ?: return false
        val virtualFile = psiFile.virtualFile ?: return false
        val fileName = virtualFile.name

        if (psiFile is HaskellFile || fileName.endsWith(".hs") || fileName.endsWith(".lhs")) {
            if (!HaskellMainFileDetector.isMainFile(psiFile)) return false

            val configuredScript = configuration.options.script?.takeIf { it.isNotBlank() } ?: return false
            return configuredScript == virtualFile.path ||
                    File(configuredScript).absolutePath == File(virtualFile.path).absolutePath
        }

        return false
    }
}
