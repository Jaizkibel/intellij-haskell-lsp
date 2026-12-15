package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.RunnerAndConfigurationSettings
import com.intellij.execution.actions.ConfigurationContext
import com.intellij.execution.actions.ConfigurationFromContext
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiElement
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.execution.configurations.ConfigurationType
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@TestApplication
class HaskellRunContextActionTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)
    private val project by projectFixture

    @Test
    fun testIsDebugAdapterConfiguration() {
        val dapConfig = createDebugAdapterConfig()
        val cabalConfig = CabalRunConfigurationType().configurationFactories[0]
            .createTemplateConfiguration(project)
        val runghcConfig = RunghcRunConfigurationType().configurationFactories[0]
            .createTemplateConfiguration(project)

        assertTrue(HaskellRunContextAction.isDebugAdapterConfiguration(dapConfig))
        assertFalse(HaskellRunContextAction.isDebugAdapterConfiguration(cabalConfig))
        assertFalse(HaskellRunContextAction.isDebugAdapterConfiguration(runghcConfig))
    }

    @Test
    fun testCreateChildActionsFiltersOutDebugAdapterConfiguration() {
        val file = myFixture.configureByText("Main.hs", "module Main where\nmain = pure ()\n")
        val mainElement = ReadAction.compute<PsiElement, RuntimeException> {
            file.children.first { it.text.contains("main") }
        }

        val executor = DefaultRunExecutor.getRunExecutorInstance()
        val cabalConfig = CabalRunConfigurationType().configurationFactories[0]
            .createTemplateConfiguration(project)
        val dapConfig = createDebugAdapterConfig()
        val runghcConfig = RunghcRunConfigurationType().configurationFactories[0]
            .createTemplateConfiguration(project)

        val configs: List<ConfigurationFromContext> = listOf(
            FakeConfigurationFromContext(cabalConfig),
            FakeConfigurationFromContext(dapConfig),
            FakeConfigurationFromContext(runghcConfig)
        )

        val result = ReadAction.compute<List<String>, RuntimeException> {
            val context = ConfigurationContext(mainElement)
            val action = HaskellRunContextAction(executor)
            val filtered = action.createFilteredChildActionsForTest(context, configs)
            val unfiltered = action.createUnfilteredChildActionsForTest(context, configs)
            // Sanity check: without filtering all three configurations appear.
            assertEquals(3, unfiltered.size)
            filtered.map { it.templatePresentation.text ?: "" }
        }

        assertEquals(2, result.size, "Debug Adapter Protocol entry should be filtered out, got $result")
        assertFalse(result.contains(dapConfig.name), "Filtered actions should not contain the DAP configuration, got $result")
    }

    private fun createDebugAdapterConfig(): RunConfiguration {
        // DAPConfigurationType is package-private in LSP4IJ; resolve it via the EP.
        val dapType = ConfigurationType.CONFIGURATION_TYPE_EP.extensionList
            .first { it.javaClass.simpleName == "DAPConfigurationType" }
        return dapType.configurationFactories[0].createTemplateConfiguration(project)
    }

    private class FakeConfigurationFromContext(
        private val config: RunConfiguration
    ) : ConfigurationFromContext() {
        override fun getConfiguration(): RunConfiguration = config

        override fun getConfigurationSettings(): RunnerAndConfigurationSettings =
            throw UnsupportedOperationException()

        override fun setConfigurationSettings(settings: RunnerAndConfigurationSettings) = Unit

        override fun getSourceElement(): PsiElement = throw UnsupportedOperationException()
    }
}
