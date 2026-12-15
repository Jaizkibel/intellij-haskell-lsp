package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.Icons
import com.intellij.execution.configurations.ConfigurationTypeBase
import com.intellij.openapi.util.NotNullLazyValue

internal class RunghcRunConfigurationType : ConfigurationTypeBase(
    ID, "Runghc", "Runghc run configuration type",
    NotNullLazyValue.createValue { Icons.Haskell }) {
    init {
        addFactory(RunghcConfigurationFactory(this))
    }

    companion object {
        const val ID: String = "RunghcRunConfiguration"
    }
}
