package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.configuration.EnvironmentVariablesComponent
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.RawCommandLineEditor
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JPanel

class RunghcSettingsEditor(
    project: Project
) : SettingsEditor<RunghcRunConfiguration>() {
    private val myPanel: JPanel
    private val scriptField = TextFieldWithBrowseButton()
    private val interpreterArgumentsField = RawCommandLineEditor()
    private val programArgumentsField = RawCommandLineEditor()
    private val workingDirectoryField = TextFieldWithBrowseButton()
    private val runghcExecutableField = TextFieldWithBrowseButton()
    private val environmentVariablesComponent = EnvironmentVariablesComponent()

    init {
        scriptField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFileDescriptor()
                .withExtensionFilter("Haskell files", "hs", "lhs")
                .withTitle("Select Haskell Script")
                .withDescription("Select the Haskell file to run with runghc")
        )

        workingDirectoryField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFolderDescriptor()
                .withTitle("Select Working Directory")
                .withDescription("Select the working directory for runghc execution")
        )

        runghcExecutableField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select runghc Executable")
                .withDescription("Select custom runghc executable (leave empty for auto-detect)")
        )

        myPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("Script:", scriptField)
            .addLabeledComponent("Interpreter arguments:", interpreterArgumentsField)
            .addLabeledComponent("Program arguments:", programArgumentsField)
            .addLabeledComponent("Working directory:", workingDirectoryField)
            .addLabeledComponent("runghc executable:", runghcExecutableField)
            .addComponent(environmentVariablesComponent)
            .panel
    }

    override fun resetEditorFrom(configuration: RunghcRunConfiguration) {
        val options = configuration.options
        scriptField.text = options.script ?: ""
        interpreterArgumentsField.text = options.interpreterArguments ?: ""
        programArgumentsField.text = options.programArguments ?: ""
        workingDirectoryField.text = options.workingDirectory ?: ""
        runghcExecutableField.text = options.runghcPath ?: ""
        environmentVariablesComponent.envData = options.envData
    }

    override fun applyEditorTo(configuration: RunghcRunConfiguration) {
        val options = configuration.options
        options.script = scriptField.text.trim()
        options.interpreterArguments = interpreterArgumentsField.text.trim()
        options.programArguments = programArgumentsField.text.trim()
        options.workingDirectory = workingDirectoryField.text.trim()
        options.runghcPath = runghcExecutableField.text.trim()
        options.envData = environmentVariablesComponent.envData
    }

    override fun createEditor(): JComponent {
        return myPanel
    }
}
