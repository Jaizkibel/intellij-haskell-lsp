package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.Executor
import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.actions.ConfigurationFromContext
import com.intellij.execution.actions.RunContextAction
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.openapi.actionSystem.AnAction
import com.redhat.devtools.lsp4ij.dap.configurations.DAPRunConfigurationBase

/**
 * Run-context action for the `main` gutter icon that keeps LSP4IJ Debug
 * Adapter Protocol configurations out of the **Run** sub-dropdown.
 *
 * Platform filtering alone is not enough here: the default run runner
 * claims every configuration for the Run executor (unless it implements
 * `RunConfigurationWithSuppressedDefaultRunAction`, which LSP4IJ's
 * configuration class does not), so the DAP entry would otherwise show
 * up next to the Cabal/runghc entries. The Debug executor action is
 * left untouched, so debugging from the gutter is unaffected.
 */
class HaskellRunContextAction(executor: Executor) : RunContextAction(executor) {

    /**
     * No-arg constructor for the `RunClass` action override in plugin.xml:
     * the platform registers the Run executor's context action under the
     * id `RunClass`, and plugin.xml registration wins over the instance
     * created by the executor registry.
     */
    constructor() : this(DefaultRunExecutor.getRunExecutorInstance())

    override fun createChildActions(
        context: ConfigurationContext,
        configs: List<ConfigurationFromContext>
    ): MutableList<AnAction> {
        val filtered = configs.filterNot { isDebugAdapterConfiguration(it.configuration) }
        return super.createChildActions(context, filtered)
    }

    // Test-only bridges: createChildActions is protected in the platform class.
    internal fun createFilteredChildActionsForTest(
        context: ConfigurationContext,
        configs: List<ConfigurationFromContext>
    ): MutableList<AnAction> = createChildActions(context, configs)

    internal fun createUnfilteredChildActionsForTest(
        context: ConfigurationContext,
        configs: List<ConfigurationFromContext>
    ): MutableList<AnAction> = super.createChildActions(context, configs)

    companion object {
        fun isDebugAdapterConfiguration(configuration: RunConfiguration): Boolean =
            configuration is DAPRunConfigurationBase<*>
    }
}
