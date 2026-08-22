package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.Icons
import com.intellij.execution.configuration.EnvironmentVariablesComponent
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.RawCommandLineEditor
import com.intellij.ui.TextFieldWithAutoCompletion
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel

class CabalSettingsEditor(
    project: Project
) : SettingsEditor<CabalRunConfiguration>() {
    private val myPanel: JPanel
    private val commandCompletion = TextFieldWithAutoCompletion.StringsCompletionProvider(
        listOf("test", "run", "build", "bench", "repl", "clean", "v2-test", "v2-run", "v2-build", "v2-bench", "v2-repl"),
        Icons.Cabal
    )
    private val commandTextField = TextFieldWithAutoCompletion(project, commandCompletion, true, "test")
    private val targetsField = JBTextField()
    private val cabalArgumentsField = RawCommandLineEditor()
    private val testOptionsField = RawCommandLineEditor()
    private val testFrameworkDropdown = ComboBox(TestFramework.values())
    private val testFrameworkLabel = JLabel("Test framework:")
    private val testOptionsLabel = JLabel("Test options:")
    private val workingDirectoryField = TextFieldWithBrowseButton()
    private val cabalExecutableField = TextFieldWithBrowseButton()
    private val environmentVariablesComponent = EnvironmentVariablesComponent()

    private fun isTestCommand(): Boolean {
        val text = commandTextField.text.trim()
        return text == "test" || text == "v2-test"
    }

    private fun updateTestComponentState() {
        val isTest = isTestCommand()
        testFrameworkDropdown.isVisible = isTest
        testFrameworkLabel.isVisible = isTest
        testOptionsField.isVisible = isTest
        testOptionsLabel.isVisible = isTest
    }

    init {
        workingDirectoryField.addBrowseFolderListener(
            "Select Working Directory",
            "Select the working directory for Cabal execution",
            project,
            FileChooserDescriptorFactory.createSingleFolderDescriptor()
        )

        cabalExecutableField.addBrowseFolderListener(
            "Select Cabal Executable",
            "Select custom Cabal executable (leave empty for auto-detect)",
            project,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
        )

        cabalArgumentsField.dialogCaption = "Cabal Arguments"
        testOptionsField.dialogCaption = "Test Options"

        myPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("Command:", commandTextField)
            .addLabeledComponent("Targets:", targetsField)
            .addLabeledComponent("Cabal arguments:", cabalArgumentsField)
            .addLabeledComponent(testOptionsLabel, testOptionsField)
            .addLabeledComponent(testFrameworkLabel, testFrameworkDropdown)
            .addLabeledComponent("Working directory:", workingDirectoryField)
            .addLabeledComponent("Cabal executable:", cabalExecutableField)
            .addComponent(environmentVariablesComponent)
            .panel

        updateTestComponentState()
        commandTextField.addDocumentListener(object : com.intellij.openapi.editor.event.DocumentListener {
            override fun documentChanged(event: com.intellij.openapi.editor.event.DocumentEvent) {
                updateTestComponentState()
            }
        })
    }

    override fun resetEditorFrom(cabalRunConfiguration: CabalRunConfiguration) {
        val options = cabalRunConfiguration.options
        commandTextField.text = options.command ?: "test"
        targetsField.text = options.targets ?: ""
        cabalArgumentsField.text = options.cabalArguments ?: ""
        testOptionsField.text = options.testOptions ?: ""
        testFrameworkDropdown.selectedItem = options.testFramework
        workingDirectoryField.text = options.workingDirectory ?: ""
        cabalExecutableField.text = options.cabalPath ?: ""
        environmentVariablesComponent.envData = options.envData
        updateTestComponentState()
    }

    override fun applyEditorTo(cabalRunConfiguration: CabalRunConfiguration) {
        val options = cabalRunConfiguration.options
        if (commandTextField.text.trim().isEmpty()) {
            commandTextField.text = "test"
        }
        options.command = commandTextField.text.trim()
        options.targets = targetsField.text.trim()
        options.cabalArguments = cabalArgumentsField.text.trim()
        options.testOptions = testOptionsField.text.trim()
        options.testFramework = testFrameworkDropdown.selectedItem as? TestFramework ?: TestFramework.AutoDetect
        options.workingDirectory = workingDirectoryField.text.trim()
        options.cabalPath = cabalExecutableField.text.trim()
        options.envData = environmentVariablesComponent.envData
    }

    override fun createEditor(): JComponent {
        return myPanel
    }
}
