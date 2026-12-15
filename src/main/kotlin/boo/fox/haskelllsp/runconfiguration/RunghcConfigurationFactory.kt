package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.configurations.*
import com.intellij.openapi.components.BaseState
import com.intellij.openapi.project.Project

class RunghcConfigurationFactory(type: ConfigurationType?) : ConfigurationFactory(
    type!!
) {
    override fun getId(): String {
        return RunghcRunConfigurationType.ID
    }

    override fun createTemplateConfiguration(
        project: Project
    ): RunConfiguration {
        return RunghcRunConfiguration(project, this, "Runghc")
    }

    override fun getOptionsClass(): Class<out BaseState?> {
        return RunghcRunConfigurationOptions::class.java
    }
}
