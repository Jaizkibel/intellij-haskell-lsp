package boo.fox.haskelllsp.debug

import com.intellij.execution.configurations.RunConfiguration
import com.intellij.execution.configurations.RunConfigurationOptions
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VirtualFile
import com.redhat.devtools.lsp4ij.dap.DebugMode
import com.redhat.devtools.lsp4ij.dap.LaunchConfiguration
import com.redhat.devtools.lsp4ij.dap.configurations.DAPRunConfiguration
import com.redhat.devtools.lsp4ij.dap.descriptors.DebugAdapterDescriptor
import com.redhat.devtools.lsp4ij.dap.descriptors.DebugAdapterDescriptorFactory

/**
 * Factory registered via the LSP4IJ `debugAdapterServer` extension point.
 * Mirrors [boo.fox.haskelllsp.HaskellLanguageServerFactory] for the LSP server.
 */
class HaskellDebugAdapterDescriptorFactory : DebugAdapterDescriptorFactory() {

    override fun createDebugAdapterDescriptor(
        options: RunConfigurationOptions,
        environment: ExecutionEnvironment
    ): DebugAdapterDescriptor =
        HaskellDebugAdapterDescriptor(options, environment, serverDefinition)

    override fun getLaunchConfigurations(): MutableList<LaunchConfiguration> =
        mutableListOf(
            LaunchConfiguration(
                LAUNCH_CONFIGURATION_ID,
                "Haskell Debugger (hdb)",
                HaskellDebugLaunchParameters.DEFAULT_LAUNCH_JSON,
                DebugMode.LAUNCH
            )
        )

    override fun getConfigurationEditor(project: Project): SettingsEditor<DAPRunConfiguration> =
        HaskellDebugSettingsEditor(project)

    /**
     * See [HaskellDebugAdapterDescriptor.isDebuggableFile]: code-driven
     * debuggability avoids LSP-registry warnings for DAP-only mappings.
     */
    override fun isDebuggableFile(file: VirtualFile, project: Project): Boolean =
        isHaskellDebuggableFile(file) && isHdbAvailableForProject(project)

    /**
     * The DAP configuration is debug-only: returning false for other
     * executors keeps it out of the gutter's **Run** sub-dropdown
     * (the platform filters context configurations by whether a runner
     * accepts the executor, and LSP4IJ delegates that check here).
     * The top-level **Debug** gutter action is unaffected.
     */
    override fun canRun(executorId: String): Boolean =
        executorId == DefaultDebugExecutor.EXECUTOR_ID

    override fun prepareConfiguration(
        configuration: RunConfiguration,
        file: VirtualFile,
        project: Project
    ): Boolean {
        val prepared = super.prepareConfiguration(configuration, file, project)
        if (prepared && configuration is DAPRunConfiguration && configuration.workingDirectory.isNullOrBlank()) {
            val projectRoot = project.basePath?.takeIf { it.isNotBlank() }
                ?: project.guessProjectDir()?.path
            if (!projectRoot.isNullOrBlank()) {
                configuration.workingDirectory = projectRoot
            }
        }
        return prepared
    }

    companion object {
        const val LAUNCH_CONFIGURATION_ID = "haskellDebuggerLaunch"
    }
}
